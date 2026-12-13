package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer.Symbol;
import java.util.IdentityHashMap;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Построитель Mid-IR (MIR) из High-IR (HIR) с построением полного CFG (включая
 * исключительные рёбра try/catch/finally и использовать), вычислением доминаторов
 * Lengauer-Tarjan и расстановкой/переименованием SSA phi-узлов по алгоритму Cytron et al.
 */
public final class MirBuilder {
    /** Identity of a storage binding; display names are never SSA keys. */
    private static final class LocalKey {
        final String name;
        final Mir.DebugLocal debug;
        LocalKey(String name) { this(name, null); }
        LocalKey(String name, Mir.DebugLocal debug) { this.name = name; this.debug = debug; }
        @Override public String toString() { return name; }
    }

    private static final class FuncContext {
        final Map<Symbol, LocalKey> locals = new IdentityHashMap<>();
        final Map<Ast.Member,Mir.Value> memorySnapshots = new IdentityHashMap<>();
        final Set<Mir.DebugLocal> debugScope = new LinkedHashSet<>();
        final boolean debugEnabled;
        int nextDebugId;
        FuncContext(boolean debugEnabled) { this.debugEnabled = debugEnabled; }
        void show(Mir.Block block, LocalKey key, int line) {
            if (key.debug != null && debugScope.add(key.debug))
                block.instructions.add(new Mir.DebugScopeInstr(line, key.debug, true));
        }
        void scopeTo(Mir.Block block, Set<Mir.DebugLocal> scope, int line) {
            if (block.terminator == null) {
                for (Mir.DebugLocal old : debugScope) if (!scope.contains(old))
                    block.instructions.add(new Mir.DebugScopeInstr(line, old, false));
                for (Mir.DebugLocal add : scope) if (!debugScope.contains(add))
                    block.instructions.add(new Mir.DebugScopeInstr(line, add, true));
            }
            debugScope.clear(); debugScope.addAll(scope);
        }
        Set<Mir.DebugLocal> scopeSnapshot() { return new LinkedHashSet<>(debugScope); }
        final LocalKey receiver = new LocalKey("это");
        final Map<String, Mir.Value> hiddenParameters = new LinkedHashMap<>();
        LocalKey local(Symbol symbol) {
            if (symbol == null) throw new IllegalStateException("Missing semantic binding in MIR");
            while (symbol.flowSource != null) symbol = symbol.flowSource;
            if ("это".equals(symbol.name) && symbol.slot == 0) return receiver;
            return locals.computeIfAbsent(symbol, sym -> new LocalKey(sym.name,
                !debugEnabled || sym.name.startsWith("$") || sym.mutableCapture || sym.type == irkut.semantic.SemanticAnalyzer.Type.VOID
                ? null : new Mir.DebugLocal(nextDebugId++, sym.name, IrType.fromSemantic(sym.type, sym.className))));
        }

        final List<Mir.Block> blocks = new ArrayList<>();
        final List<Mir.ExceptionEdge> exceptionEdges = new ArrayList<>();
        int nextValue = 0;
        final Map<LocalKey, IrType> varTypes = new LinkedHashMap<>();
        final Map<LocalKey, Set<Integer>> defBlocks = new LinkedHashMap<>();
        final Map<Integer, Map<LocalKey, Mir.Value>> blockWrites = new LinkedHashMap<>();
        final Map<Integer, List<LocalDefinition>> blockDefinitions = new LinkedHashMap<>();
        final Map<Integer, List<PendingRead>> blockReads = new LinkedHashMap<>();
        final ArrayDeque<LoopTarget> loopStack = new ArrayDeque<>();
        final ArrayDeque<FinallyScope> finallyStack = new ArrayDeque<>();
        final Map<LocalKey, IrType> mutableCaptureVars = new LinkedHashMap<>();
        Mir.Block expressionEnd;
        IrType returnType;

        Mir.Value newValue(IrType type, String debugName) {
            return new Mir.Value(nextValue++, type, debugName);
        }

        Mir.Block newBlock(String label) {
            Mir.Block b = new Mir.Block(blocks.size(), label);
            blocks.add(b);
            b.debugScopeAtEntry.addAll(debugScope);
            blockWrites.put(b.id, new LinkedHashMap<>());
            blockReads.put(b.id, new ArrayList<>());
            blockDefinitions.put(b.id, new ArrayList<>());
            return b;
        }
    }

    private record LocalDefinition(int position, LocalKey key, Mir.Value value) {}
    private record PendingRead(int instrIndex, LocalKey varName, Mir.Value targetValue) {}
    private record LoopTarget(int continueBlockId, int breakBlockId, int loopDepth) {}
    private record FinallyScope(List<Hir.Stmt> body, int entryLoopDepth, boolean resourceCleanup, int line, Set<Mir.DebugLocal> debugScope) {}

    private final JavaInterop interop;
    private final boolean debugEnabled;
    private final boolean switchEnabled;
    private final boolean primitiveLists;
    private final boolean primitiveHashes;
    private final Map<String,List<String>> enumEntries = new LinkedHashMap<>();

    public MirBuilder() {
        this(null);
    }

    public MirBuilder(JavaInterop interop) { this(interop, true); }
    public MirBuilder(JavaInterop interop, boolean debugEnabled) { this(interop,debugEnabled,true); }
    public MirBuilder(JavaInterop interop, boolean debugEnabled, boolean switchEnabled) {
        this(interop, debugEnabled, switchEnabled, false);
    }
    public MirBuilder(JavaInterop interop, boolean debugEnabled, boolean switchEnabled, boolean primitiveLists) {
        this(interop, debugEnabled, switchEnabled, primitiveLists, false);
    }
    public MirBuilder(JavaInterop interop, boolean debugEnabled, boolean switchEnabled, boolean primitiveLists, boolean primitiveHashes) {
        this.interop = interop;
        this.debugEnabled = debugEnabled;
        this.switchEnabled = switchEnabled;
        this.primitiveLists = primitiveLists;
        this.primitiveHashes = primitiveHashes;
    }

    public Mir.Module build(Hir.Module hir) {
        enumEntries.clear();
        for (Hir.ClassDecl cls : hir.classes()) if (cls.isEnum())
            enumEntries.put(cls.name(), cls.symbol().syntax.enumEntries.stream().map(Ast.EnumEntry::name).toList());
        List<Mir.Function> functions = new ArrayList<>();
        if (!hir.library()) {
            Hir.Function entryFn = new Hir.Function(
                "main",
                hir.entryInternalName(),
                true,
                false,
                false,
                List.of(),
                List.of(new Hir.Param("args", IrType.ofObject("[Ljava/lang/String;", false), null)),
                IrType.VOID,
                "jvm",
                "auto",
                hir.topLevelStatements(),
                null,
                1,
                null
            );
            functions.add(buildFunction(entryFn));
        }
        for (Hir.Function fn : hir.topLevelFunctions()) {
            if (!fn.isAbstract()) {
                functions.add(buildFunction(fn));
            }
        }
        for (Hir.ClassDecl cls : hir.classes()) {
            for (Hir.Function ctor : cls.constructors()) {
                if (!ctor.isAbstract()) functions.add(buildFunction(ctor));
            }
            for (Hir.Function method : cls.methods()) {
                if (!method.isAbstract()) functions.add(buildFunction(method, method.isStatic() ? List.of() : cls.symbol().anonymousCaptures));
            }
        }
        return new Mir.Module(hir.moduleName(), hir.sourceFile(), hir.entryInternalName(), List.copyOf(functions));
    }

    public Mir.Function buildFunction(Hir.Function fn) {
        return buildFunction(fn, List.of());
    }

    private Mir.Function buildFunction(Hir.Function fn, List<Symbol> captures) {
        FuncContext ctx = new FuncContext(debugEnabled);
        ctx.returnType = fn.returnType();
        Mir.Block entry = ctx.newBlock("entry");
        List<Mir.Value> paramVals = new ArrayList<>();
        if (!fn.isStatic() && fn.ownerClass() != null) {
            Mir.Value thiz = ctx.newValue(IrType.ofObject(fn.ownerClass(), false), "это");
            paramVals.add(thiz);
            recordDef(ctx, entry.id, ctx.receiver, thiz);
        }
        for (Hir.Param p : fn.parameters()) {
            Mir.Value pv = ctx.newValue(p.type(), p.name());
            paramVals.add(pv);
            if (p.symbol() == null) ctx.hiddenParameters.put(p.name(), pv);
            LocalKey key = p.symbol() != null ? ctx.local(p.symbol()) : new LocalKey(p.name());
            if (p.symbol() != null && p.symbol().mutableCapture) {
                IrType valueType = IrType.fromSemantic(p.symbol().type, p.symbol().className);
                ctx.mutableCaptureVars.put(key, valueType);
                if (p.captureCell()) recordDef(ctx, entry.id, key, pv);
                else {
                    String cellDesc = mutableCellArrayDescriptor(valueType);
                    Mir.Value one = ctx.newValue(IrType.INT, "$one");
                    entry.instructions.add(new Mir.ConstInstr(fn.sourceLine(), one, 1));
                    Mir.Value cell = ctx.newValue(IrType.ofObject(cellDesc, false), p.name() + "$cell");
                    entry.instructions.add(new Mir.NewArrayInstr(fn.sourceLine(), cell, cellDesc, one, null, null));
                    Mir.Value zero = ctx.newValue(IrType.INT, "$zero");
                    entry.instructions.add(new Mir.ConstInstr(fn.sourceLine(), zero, 0));
                    entry.instructions.add(new Mir.ArrayStoreInstr(fn.sourceLine(), cell, zero, pv, null, null));
                    recordDef(ctx, entry.id, key, cell);
                }
            } else recordDef(ctx, entry.id, key, pv);
            ctx.show(entry, key, fn.sourceLine());
        }

        // An anonymous class receives its enclosing bindings as instance fields.
        // Mutable captures hold the shared cell, not a copied scalar value.
        for (int i = 0; i < captures.size(); i++) {
            Symbol capture = captures.get(i);
            IrType valueType = IrType.fromSemantic(capture.type, capture.className);
            IrType storageType = capture.mutableCapture
                ? IrType.ofObject(mutableCellArrayDescriptor(valueType), false) : valueType;
            IrType fieldType = !capture.mutableCapture && storageType.isReference()
                && storageType.kind() != IrType.Kind.STRING && storageType.kind() != IrType.Kind.FUNCTION
                ? IrType.OBJECT.asNullable() : storageType;
            Mir.Value loaded = ctx.newValue(fieldType, capture.name + "$capture");
            entry.instructions.add(new Mir.FieldLoadInstr(fn.sourceLine(), loaded, paramVals.getFirst(),
                fn.ownerClass(), "$cap$" + i, false, null, null));
            Mir.Value storage = emitConvertIfNeeded(ctx, entry, loaded, storageType, fn.sourceLine());
            recordDef(ctx, entry.id, ctx.local(capture), storage);
            ctx.show(entry, ctx.local(capture), fn.sourceLine());
            if (capture.mutableCapture) ctx.mutableCaptureVars.put(ctx.local(capture), valueType);
        }
        Mir.Block current = entry;
        if (fn.symbol()!=null && fn.symbol().syntax.nativeSpec!=null) {
            Mir.Value res=fn.returnType().kind()==IrType.Kind.VOID?null:ctx.newValue(fn.returnType(),"$native");
            current.instructions.add(new Mir.NativeCallInstr(fn.sourceLine(),res,fn.symbol().syntax.nativeSpec,paramVals));
            current.terminator=new Mir.ReturnTerm(fn.sourceLine(),res);
        } else if (fn.expressionBody() != null) {
            Mir.Value res = lowerExpr(ctx, current, fn.expressionBody());
            current = latestOpenBlock(ctx, current);
            if (current.terminator == null) {
                if (fn.returnType().kind() == IrType.Kind.VOID) {
                    current.terminator = new Mir.ReturnTerm(fn.sourceLine(), null);
                } else {
                    Mir.Value conv = emitConvertIfNeeded(ctx, current, res, fn.returnType(), fn.sourceLine());
                    current.terminator = new Mir.ReturnTerm(fn.sourceLine(), conv);
                }
            }
        } else {
            current = lowerStatements(ctx, current, fn.body());
            if (current.terminator == null) {
                Mir.Value defRet = defaultReturnValue(ctx, current, fn.returnType(), fn.sourceLine());
                current.terminator = new Mir.ReturnTerm(fn.sourceLine(), defRet);
            }
        }

        for (Mir.Block b : ctx.blocks) {
            if (b.terminator == null) {
                b.terminator = new Mir.UnreachableTerm(fn.sourceLine());
            }
        }
        splitProtectedBlocks(ctx);
        rebuildPredecessors(ctx.blocks);

        int n = ctx.blocks.size();
        List<List<Integer>> succs = new ArrayList<>(n);
        List<List<Integer>> preds = new ArrayList<>(n);
        for (Mir.Block b : ctx.blocks) {
            succs.add(b.allSuccessorIds());
            preds.add(List.copyOf(b.predecessors));
        }
        DominatorTree domTree = DominatorTree.compute(n, entry.id, succs, preds);
        LoopTree loopTree = LoopTree.analyze(n, domTree, succs, preds);

        runCytronSsa(ctx, entry.id, domTree);

        Mir.Function mirFn = new Mir.Function(
            fn.name(),
            fn.ownerClass(),
            fn.isStatic(),
            fn.isConstructor(),
            paramVals,
            fn.returnType(),
            ctx.blocks,
            entry.id,
            ctx.nextValue,
            ctx.exceptionEdges,
            fn
        );
        mirFn.dominatorTree = domTree;
        mirFn.loopTree = loopTree;
        mirFn.summaryEffects = EffectSummary.summarize(mirFn, "auto");
        return mirFn;
    }

    private Mir.Value emitConvertIfNeeded(FuncContext ctx, Mir.Block block, Mir.Value val, IrType target, int line) {
        if (val == null || target == null || target.kind() == IrType.Kind.VOID || val.type().equals(target)) {
            return val;
        }
        Mir.Value out = ctx.newValue(target, "$conv");
        block.instructions.add(new Mir.ConvertInstr(line, out, val, target, false));
        return out;
    }

    private Mir.Value defaultReturnValue(FuncContext ctx, Mir.Block block, IrType retType, int line) {
        if (retType == null || retType.kind() == IrType.Kind.VOID) return null;
        Mir.Value v = ctx.newValue(retType, "$default_ret");
        block.instructions.add(new Mir.ConstInstr(line, v, defaultLiteralFor(retType)));
        return v;
    }

    private Mir.Block latestOpenBlock(FuncContext ctx, Mir.Block fallback) {
        return ctx.expressionEnd != null ? ctx.expressionEnd : fallback;
    }

    private void recordDef(FuncContext ctx, int blockId, LocalKey varName, Mir.Value value) {
        if (varName.debug != null) {
            Mir.Block block = ctx.blocks.get(blockId);
            int line = block.instructions.isEmpty() ? 0 : block.instructions.getLast().line();
            Mir.Value location = value.type().descriptor().equals(varName.debug.type().descriptor()) ? value : null;
            block.instructions.add(new Mir.DebugBindInstr(line, varName.debug, location));
        }
        ctx.varTypes.putIfAbsent(varName, value.type());
        ctx.defBlocks.computeIfAbsent(varName, k -> new LinkedHashSet<>()).add(blockId);
        ctx.blockWrites.get(blockId).put(varName, value);
        ctx.blockDefinitions.get(blockId).add(new LocalDefinition(ctx.blocks.get(blockId).instructions.size(), varName, value));
    }

    private Mir.Value readVar(FuncContext ctx, Mir.Block block, LocalKey varName, IrType fallbackType, int line) {
        Mir.Value local = ctx.blockWrites.get(block.id).get(varName);
        if (local != null) return local;
        IrType t = ctx.varTypes.getOrDefault(varName, fallbackType != null ? fallbackType : IrType.OBJECT);
        Mir.Value placeholder = ctx.newValue(t, varName.name);
        int idx = block.instructions.size();
        block.instructions.add(new Mir.CopyInstr(line, placeholder, placeholder));
        ctx.blockReads.get(block.id).add(new PendingRead(idx, varName, placeholder));
        return placeholder;
    }

    private void splitProtectedBlocks(FuncContext ctx) {
        List<Mir.ExceptionEdge> originalEdges = List.copyOf(ctx.exceptionEdges);
        Map<Integer, List<Integer>> segments = new LinkedHashMap<>();
        int originalCount = ctx.blocks.size();
        for (int id = 0; id < originalCount; id++) {
            Mir.Block original = ctx.blocks.get(id);
            if (original.exceptionalSuccessors.isEmpty()) continue;
            List<Mir.Instr> instructions = List.copyOf(original.instructions);
            Set<Mir.DebugLocal> lexical = new LinkedHashSet<>(original.debugScopeAtEntry);
            List<LocalDefinition> writes = List.copyOf(ctx.blockDefinitions.get(id));
            List<PendingRead> reads = List.copyOf(ctx.blockReads.get(id));
            Mir.Terminator terminator = original.terminator;
            var boundaries = new java.util.TreeSet<Integer>();
            boundaries.add(0);
            for (LocalDefinition write : writes) boundaries.add(write.position());
            List<Integer> starts = new ArrayList<>(boundaries);
            List<Integer> protectedIds = new ArrayList<>();
            Mir.Block previous = null;
            for (int i = 0; i < starts.size(); i++) {
                int start = starts.get(i);
                int end = i + 1 < starts.size() ? starts.get(i + 1) : instructions.size();
                Mir.Block part = i == 0 ? original : ctx.newBlock(original.label + ".commit" + i);
                part.debugScopeAtEntry.clear(); part.debugScopeAtEntry.addAll(lexical);
                part.instructions.clear();
                part.instructions.addAll(instructions.subList(start, end));
                for (Mir.Instr instr : part.instructions) if (instr instanceof Mir.DebugScopeInstr scope) {
                    if (scope.enter()) lexical.add(scope.local()); else lexical.remove(scope.local());
                }
                part.exceptionalSuccessors.clear();
                ctx.blockWrites.get(part.id).clear();
                ctx.blockReads.get(part.id).clear();
                ctx.blockDefinitions.get(part.id).clear();
                for (LocalDefinition write : writes) {
                    if (write.position() == start) {
                        ctx.blockWrites.get(part.id).put(write.key(), write.value());
                        ctx.blockDefinitions.get(part.id).add(new LocalDefinition(0, write.key(), write.value()));
                    }
                }
                for (PendingRead read : reads) {
                    if (read.instrIndex() >= start && read.instrIndex() < end)
                        ctx.blockReads.get(part.id).add(new PendingRead(read.instrIndex() - start, read.varName(), read.targetValue()));
                }
                if (previous != null) previous.terminator = new Mir.JumpTerm(terminator.line(), part.id);
                previous = part;
                if (!part.instructions.isEmpty() || (i == starts.size() - 1 && terminator instanceof Mir.ThrowTerm))
                    protectedIds.add(part.id);
            }
            previous.terminator = terminator;
            segments.put(id, protectedIds);
        }
        ctx.exceptionEdges.clear();
        for (Mir.ExceptionEdge edge : originalEdges) {
            if (edge.startBlockId() != edge.endBlockId()) throw new IllegalStateException("Expected per-block exception edge");
            for (int id : segments.getOrDefault(edge.startBlockId(), List.of(edge.startBlockId()))) {
                ctx.blocks.get(id).exceptionalSuccessors.add(edge.handlerBlockId());
                ctx.exceptionEdges.add(new Mir.ExceptionEdge(id, id, edge.handlerBlockId(), edge.catchJvmInternal(), edge.catchVarName()));
            }
        }
        ctx.defBlocks.clear();
        for (Mir.Block b : ctx.blocks)
            for (LocalKey key : ctx.blockWrites.get(b.id).keySet())
                ctx.defBlocks.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(b.id);
    }

    /** Pruned SSA: only bindings live at a join need a phi. */
    private Map<Integer, Set<LocalKey>> liveBindings(FuncContext ctx, DominatorTree dom) {
        Map<Integer, Set<LocalKey>> in = new LinkedHashMap<>();
        for (Mir.Block b : ctx.blocks) in.put(b.id, new LinkedHashSet<>());
        boolean changed;
        do {
            changed = false;
            for (int i = ctx.blocks.size() - 1; i >= 0; i--) {
                Mir.Block b = ctx.blocks.get(i);
                if (!dom.isReachable(b.id)) continue;
                Set<LocalKey> next = new LinkedHashSet<>();
                for (int succ : b.allSuccessorIds()) next.addAll(in.get(succ));
                next.removeAll(ctx.blockWrites.get(b.id).keySet());
                for (PendingRead read : ctx.blockReads.get(b.id)) next.add(read.varName());
                if (!next.equals(in.get(b.id))) { in.put(b.id, next); changed = true; }
            }
        } while (changed);
        return in;
    }

    private void rebuildPredecessors(List<Mir.Block> blocks) {
        for (Mir.Block b : blocks) b.predecessors.clear();
        for (Mir.Block b : blocks) {
            for (int target : b.allSuccessorIds()) {
                if (target >= 0 && target < blocks.size()) {
                    blocks.get(target).predecessors.add(b.id);
                }
            }
        }
    }

    private void runCytronSsa(FuncContext ctx, int entryId, DominatorTree domTree) {
        Map<Integer, Map<LocalKey, Mir.Value>> blockPhis = new LinkedHashMap<>();
        for (Mir.Block b : ctx.blocks) {
            blockPhis.put(b.id, new LinkedHashMap<>());
        }

        Map<Integer, Set<LocalKey>> live = liveBindings(ctx, domTree);
        for (Map.Entry<LocalKey, Set<Integer>> entry : ctx.defBlocks.entrySet()) {
            LocalKey varName = entry.getKey();
            IrType type = ctx.varTypes.getOrDefault(varName, IrType.OBJECT);
            Set<Integer> hasAlready = new LinkedHashSet<>();
            ArrayDeque<Integer> worklist = new ArrayDeque<>(entry.getValue());

            while (!worklist.isEmpty()) {
                int x = worklist.removeFirst();
                for (int y : domTree.dominanceFrontier(x)) {
                    if (!domTree.isReachable(y) || ctx.blocks.get(y).predecessors.size() < 2 || !live.get(y).contains(varName)) continue;
                    if (hasAlready.add(y)) {
                        Mir.Value phiVal = ctx.newValue(type, varName + "$phi");
                        blockPhis.get(y).put(varName, phiVal);
                        if (!entry.getValue().contains(y)) {
                            worklist.addLast(y);
                        }
                    }
                }
            }
        }

        Map<LocalKey, ArrayDeque<Mir.Value>> stacks = new LinkedHashMap<>();
        Map<Integer, Map<LocalKey, Map<Integer, Mir.Value>>> phiInputs = new LinkedHashMap<>();
        for (Mir.Block b : ctx.blocks) {
            Map<LocalKey, Map<Integer, Mir.Value>> perVar = new LinkedHashMap<>();
            for (LocalKey varName : blockPhis.get(b.id).keySet()) {
                perVar.put(varName, new LinkedHashMap<>());
            }
            phiInputs.put(b.id, perVar);
        }

        renameBlock(ctx, entryId, domTree, blockPhis, phiInputs, stacks);

        for (Mir.Block b : ctx.blocks) {
            Map<LocalKey, Mir.Value> phisHere = blockPhis.get(b.id);
            for (Map.Entry<LocalKey, Mir.Value> pe : phisHere.entrySet()) {
                LocalKey varName = pe.getKey();
                Mir.Value phiVal = pe.getValue();
                Map<Integer, Mir.Value> incoming = new LinkedHashMap<>();
                for (int pred : b.predecessors) {
                    Mir.Value inVal = phiInputs.get(b.id).get(varName).get(pred);
                    if (inVal == null) {
                        if (domTree.isReachable(pred)) throw new IllegalStateException("No reaching definition for " + varName + " on bb" + pred + " -> bb" + b.id);
                        inVal = defaultUndef(ctx, ctx.blocks.get(pred), phiVal.type());
                    }
                    incoming.put(pred, inVal);
                }
                b.phis.add(new Mir.Phi(phiVal, varName.name, incoming));
            }
        }
    }

    private Mir.Value defaultUndef(FuncContext ctx, Mir.Block block, IrType type) {
        Mir.Value v = ctx.newValue(type, "$undef");
        block.instructions.add(new Mir.ConstInstr(1, v, defaultLiteralFor(type)));
        return v;
    }

    private void renameBlock(FuncContext ctx, int blockId, DominatorTree domTree,
                             Map<Integer, Map<LocalKey, Mir.Value>> blockPhis,
                             Map<Integer, Map<LocalKey, Map<Integer, Mir.Value>>> phiInputs,
                             Map<LocalKey, ArrayDeque<Mir.Value>> stacks) {
        if (!domTree.isReachable(blockId)) return;
        Mir.Block block = ctx.blocks.get(blockId);
        List<LocalKey> pushedVars = new ArrayList<>();

        for (Map.Entry<LocalKey, Mir.Value> pe : blockPhis.get(blockId).entrySet()) {
            stacks.computeIfAbsent(pe.getKey(), k -> new ArrayDeque<>()).push(pe.getValue());
            pushedVars.add(pe.getKey());
        }

        Map<LocalKey, Mir.Value> resolvedForReads = new LinkedHashMap<>();
        for (Map.Entry<LocalKey, ArrayDeque<Mir.Value>> se : stacks.entrySet()) {
            if (!se.getValue().isEmpty()) {
                resolvedForReads.put(se.getKey(), se.getValue().peek());
            }
        }
        for (PendingRead pr : ctx.blockReads.get(blockId)) {
            Mir.Value actual = resolvedForReads.get(pr.varName());
            if (actual != null) {
                block.instructions.set(pr.instrIndex(), new Mir.CopyInstr(
                    block.instructions.get(pr.instrIndex()).line(),
                    pr.targetValue(),
                    actual
                ));
            } else {
                throw new IllegalStateException("No reaching definition for " + pr.varName() + " in bb" + blockId);
            }
        }

        for (Map.Entry<LocalKey, Mir.Value> we : ctx.blockWrites.get(blockId).entrySet()) {
            stacks.computeIfAbsent(we.getKey(), k -> new ArrayDeque<>()).push(we.getValue());
            pushedVars.add(we.getKey());
        }

        for (int succId : block.allSuccessorIds()) {
            if (succId < 0 || succId >= ctx.blocks.size()) continue;
            Map<LocalKey, Map<Integer, Mir.Value>> succPhis = phiInputs.get(succId);
            if (succPhis == null) continue;
            for (LocalKey varName : succPhis.keySet()) {
                ArrayDeque<Mir.Value> st = stacks.get(varName);
                if (st != null && !st.isEmpty()) {
                    succPhis.get(varName).put(blockId, st.peek());
                }
            }
        }

        for (int child : domTree.children(blockId)) {
            renameBlock(ctx, child, domTree, blockPhis, phiInputs, stacks);
        }

        for (int i = pushedVars.size() - 1; i >= 0; i--) {
            stacks.get(pushedVars.get(i)).pop();
        }
    }

    private Object defaultLiteralFor(IrType type) {
        return switch (type.kind()) {
            case BOOL -> Boolean.FALSE;
            case BYTE, SHORT, CHAR, INT -> 0;
            case LONG -> 0L;
            case FLOAT -> 0.0f;
            case DOUBLE -> 0.0d;
            default -> null;
        };
    }

    static String mutableCellArrayDescriptor(IrType t) {
        return switch (t.kind()) {
            case BYTE -> "[B";
            case SHORT -> "[S";
            case CHAR -> "[C";
            case INT -> "[I";
            case BOOL -> "[Z";
            case LONG -> "[J";
            case FLOAT -> "[F";
            case DOUBLE -> "[D";
            default -> "[Ljava/lang/Object;";
        };
    }

    private Mir.Block lowerStatements(FuncContext ctx, Mir.Block current, List<Hir.Stmt> statements) {
        Set<Mir.DebugLocal> enclosing = ctx.scopeSnapshot();
        int line = 0;
        for (Hir.Stmt stmt : statements) {
            if (current.terminator != null) break;
            current = lowerStmt(ctx, current, stmt);
            line = stmt.line();
        }
        ctx.scopeTo(current, enclosing, line);
        return current;
    }

    private Mir.Block emitActiveFinallies(FuncContext ctx, Mir.Block current, int minLoopDepth) {
        if (ctx.finallyStack.isEmpty()) return current;
        List<FinallyScope> snapshot = new ArrayList<>(ctx.finallyStack);
        for (FinallyScope scope : snapshot) {
            if (scope.entryLoopDepth() >= minLoopDepth) {
                ctx.finallyStack.remove(scope);
                Set<Mir.DebugLocal> original = ctx.scopeSnapshot();
                ctx.scopeTo(current, scope.debugScope(), scope.line());
                try {
                    current = lowerStatements(ctx, current, scope.body());
                } finally {
                    ctx.scopeTo(current, original, scope.line());
                    ctx.finallyStack.push(scope);
                }
            }
        }
        return current;
    }

    private Mir.Value compoundValue(FuncContext ctx, Mir.Block current, int line, String name, String operator, IrType target, Mir.Value old, Mir.Value rhs) {
        String op = operator.substring(0, operator.length()-1);
        IrType arithmetic = switch (target.kind()) {
            case BYTE, SHORT, CHAR -> IrType.INT;
            default -> target;
        };
        Mir.Value result = ctx.newValue(arithmetic, name);
        if (target.kind() == IrType.Kind.STRING && op.equals("+"))
            current.instructions.add(new Mir.ConcatInstr(line, result, List.of(old, rhs), true));
        else current.instructions.add(new Mir.BinaryInstr(line, result, op, old, rhs));
        return emitConvertIfNeeded(ctx, current, result, target, line);
    }

    private Mir.Block lowerStmt(FuncContext ctx, Mir.Block current, Hir.Stmt stmt) {
        ctx.expressionEnd = current;
        if (stmt instanceof Hir.VarDecl vd) {
            boolean isMutCap = (vd.symbol() != null && vd.symbol().mutableCapture)
                || ctx.mutableCaptureVars.containsKey(ctx.local(vd.symbol()));
            if (isMutCap) {
                ctx.mutableCaptureVars.put(ctx.local(vd.symbol()), vd.type());
                String cellDesc = mutableCellArrayDescriptor(vd.type());
                IrType cellType = IrType.ofObject(cellDesc, false);
                Mir.Value one = ctx.newValue(IrType.INT, "$one");
                current.instructions.add(new Mir.ConstInstr(vd.line(), one, 1));
                Mir.Value cell = ctx.newValue(cellType, vd.name() + "$cell");
                current.instructions.add(new Mir.NewArrayInstr(vd.line(), cell, cellDesc, one, null, null));
                recordDef(ctx, current.id, ctx.local(vd.symbol()), cell);
                if (vd.init() != null) {
                    Mir.Value val = lowerExpr(ctx, current, vd.init());
                    current = latestOpenBlock(ctx, current);
                    val = emitConvertIfNeeded(ctx, current, val, vd.type(), vd.line());
                    Mir.Value zero = ctx.newValue(IrType.INT, "$zero");
                    current.instructions.add(new Mir.ConstInstr(vd.line(), zero, 0));
                    current.instructions.add(new Mir.ArrayStoreInstr(vd.line(), cell, zero, val, null, null));
                }
                ctx.expressionEnd = current;
                return current;
            }
            Mir.Value val;
            if (vd.init() != null) {
                val = lowerExpr(ctx, current, vd.init());
                current = latestOpenBlock(ctx, current);
                val = emitConvertIfNeeded(ctx, current, val, vd.type(), vd.line());
            } else {
                val = ctx.newValue(vd.type(), vd.name());
                current.instructions.add(new Mir.ConstInstr(vd.line(), val, defaultLiteralFor(vd.type())));
            }
            recordDef(ctx, current.id, ctx.local(vd.symbol()), val);
            ctx.show(current, ctx.local(vd.symbol()), vd.line());
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.AssignStmt as) {
            boolean compound = !"=".equals(as.operator());
            if (as.field() != null) {
                Mir.Value recv = as.field().staticMember ? null : readVar(ctx, current, ctx.receiver, IrType.ofObject(as.field().ownerClass, false), as.line());
                IrType fieldType = IrType.fromSemantic(as.field().type, as.field().className);
                Mir.Value old = null;
                if (compound) {
                    old = ctx.newValue(fieldType, as.name());
                    current.instructions.add(new Mir.FieldLoadInstr(as.line(), old, recv, as.field().ownerClass, as.name(), as.field().staticMember, as.field(), null));
                }
                Mir.Value rhs = lowerExpr(ctx, current, as.value());
                current = latestOpenBlock(ctx, current);
                Mir.Value finalVal = compound ? compoundValue(ctx, current, as.line(), as.name(), as.operator(), fieldType, old, rhs) : rhs;
                current.instructions.add(new Mir.FieldStoreInstr(as.line(), recv, as.field().ownerClass, as.name(), finalVal, as.field().staticMember, as.field(), null));
                ctx.expressionEnd = current;
                return current;
            }
            boolean isMutCap = (as.symbol() != null && as.symbol().mutableCapture)
                || ctx.mutableCaptureVars.containsKey(ctx.local(as.symbol()));
            IrType targetType = ctx.varTypes.get(ctx.local(as.symbol()));
            if (targetType == null && as.symbol() != null) targetType = IrType.fromSemantic(as.symbol().type, as.symbol().className);
            if (isMutCap) {
                IrType elemType = ctx.mutableCaptureVars.getOrDefault(ctx.local(as.symbol()), targetType);
                String cellDesc = mutableCellArrayDescriptor(elemType);
                Mir.Value cell = readVar(ctx, current, ctx.local(as.symbol()), IrType.ofObject(cellDesc, false), as.line());
                Mir.Value zero = ctx.newValue(IrType.INT, "$zero");
                current.instructions.add(new Mir.ConstInstr(as.line(), zero, 0));
                Mir.Value old = null;
                if (compound) {
                    old = ctx.newValue(elemType, as.name());
                    current.instructions.add(new Mir.ArrayLoadInstr(as.line(), old, cell, zero, null, null));
                }
                Mir.Value rhs = lowerExpr(ctx, current, as.value());
                current = latestOpenBlock(ctx, current);
                Mir.Value finalVal = compound ? compoundValue(ctx, current, as.line(), as.name(), as.operator(), elemType, old, rhs) : rhs;
                finalVal = emitConvertIfNeeded(ctx, current, finalVal, elemType, as.line());
                current.instructions.add(new Mir.ArrayStoreInstr(as.line(), cell, zero, finalVal, null, null));
                ctx.expressionEnd = current;
                return current;
            }
            Mir.Value lhs = compound ? readVar(ctx, current, ctx.local(as.symbol()), targetType, as.line()) : null;
            Mir.Value rhs = lowerExpr(ctx, current, as.value());
            current = latestOpenBlock(ctx, current);
            Mir.Value finalVal = compound ? compoundValue(ctx, current, as.line(), as.name(), as.operator(), lhs.type(), lhs, rhs) : rhs;
            finalVal = emitConvertIfNeeded(ctx, current, finalVal, targetType, as.line());
            recordDef(ctx, current.id, ctx.local(as.symbol()), finalVal);
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.MemberAssignStmt ma) {
            Ast.MemberAssign syn = ma.syntax();
            if(syn.member.binaryProperty!=null) {
                var getter=syn.member.binaryProperty.getter(); var setter=syn.member.binaryProperty.setter();
                Mir.Value recv=getter.isStatic()?null:lowerExpr(ctx,current,ma.object());
                current=latestOpenBlock(ctx,current);
                IrType propertyType=IrType.fromSemantic(syn.member.type,syn.member.className);
                Mir.Value old=null;
                if(!"=".equals(ma.operator())) {
                    old=ctx.newValue(propertyType,ma.memberName());
                    current.instructions.add(new Mir.CallInstr(ma.line(),old,getter.owner(),getter.name(),recv,List.of(),!getter.isStatic(),null,null,getter,null));
                }
                Mir.Value val=lowerExpr(ctx,current,ma.value()); current=latestOpenBlock(ctx,current);
                if(old!=null) val=compoundValue(ctx,current,ma.line(),ma.memberName(),ma.operator(),propertyType,old,val);
                val=emitConvertIfNeeded(ctx,current,val,propertyType,ma.line());
                current.instructions.add(new Mir.CallInstr(ma.line(),null,setter.owner(),setter.name(),recv,List.of(val),!setter.isStatic(),null,null,setter,null));
                ctx.expressionEnd=current; return current;
            }
            boolean isStatic = (syn.member.field != null && syn.member.field.staticMember)
                || (syn.member.javaField != null && syn.member.javaField.isStatic());
            Mir.Value recv = isStatic ? null : lowerExpr(ctx, current, ma.object());
            current = latestOpenBlock(ctx, current);
            String owner = syn.member.javaField != null ? syn.member.javaField.owner()
                : (syn.member.field != null ? syn.member.field.ownerClass : (recv != null ? recv.type().className() : ""));
            IrType fieldType = IrType.fromSemantic(syn.member.type,syn.member.className);
            Mir.Value oldVal = null;
            if (!"=".equals(ma.operator())) {
                oldVal = ctx.newValue(fieldType, ma.memberName());
                current.instructions.add(new Mir.FieldLoadInstr(ma.line(), oldVal, recv, owner, ma.memberName(), isStatic, syn.member.field, syn.member.javaField));
            }
            Mir.Value val = lowerExpr(ctx, current, ma.value());
            current = latestOpenBlock(ctx, current);
            Mir.Value finalVal = oldVal == null ? val : compoundValue(ctx,current,ma.line(),ma.memberName(),ma.operator(),fieldType,oldVal,val);
            current.instructions.add(new Mir.FieldStoreInstr(ma.line(), recv, owner, ma.memberName(), finalVal, isStatic, syn.member.field, syn.member.javaField));
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.IndexAssignStmt ia) {
            Ast.IndexAssign syn = ia.syntax();
            if (syn != null && syn.lowered != null && syn.javaArrayComponent == null) {
                if (syn.receiverTemp != null) {
                    Mir.Value rVal = lowerExpr(ctx, current, ia.receiver());
                    current = latestOpenBlock(ctx, current);
                    recordDef(ctx, current.id, ctx.local(syn.receiverTemp), rVal);
                    Mir.Value iVal = lowerExpr(ctx, current, ia.index());
                    current = latestOpenBlock(ctx, current);
                    recordDef(ctx, current.id, ctx.local(syn.indexTemp), iVal);
                }
                Hir.Expr loweredCall = new HirBuilder().lowerExpr(syn.lowered);
                lowerExpr(ctx, current, loweredCall);
                current = latestOpenBlock(ctx, current);
                ctx.expressionEnd = current;
                return current;
            }
            Mir.Value arr = lowerExpr(ctx, current, ia.receiver());
            current = latestOpenBlock(ctx, current);
            Mir.Value idx = lowerExpr(ctx, current, ia.index());
            current = latestOpenBlock(ctx, current);
            Mir.Value oldElem = null;
            IrType elemType = null;
            if (!"=".equals(ia.operator())) {
                elemType = syn != null && syn.javaArrayComponent != null ? IrType.fromJavaType(syn.javaArrayComponent) : ia.value().type();
                oldElem = ctx.newValue(elemType, "$elem");
                current.instructions.add(new Mir.ArrayLoadInstr(ia.line(), oldElem, arr, idx, syn != null ? syn.javaArrayComponent : null, syn != null ? syn.receiver.genericType : null));
            }
            Mir.Value val = lowerExpr(ctx, current, ia.value());
            current = latestOpenBlock(ctx, current);
            Mir.Value finalVal = oldElem == null ? val : compoundValue(ctx, current, ia.line(), "$elem", ia.operator(), elemType, oldElem, val);
            current.instructions.add(new Mir.ArrayStoreInstr(ia.line(), arr, idx, finalVal, syn != null ? syn.javaArrayComponent : null, syn != null ? syn.receiver.genericType : null));
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.IfStmt cond) {
            Mir.Value test = lowerExpr(ctx, current, cond.condition());
            current = latestOpenBlock(ctx, current);
            Mir.Block thenBlock = ctx.newBlock("if.then");
            Mir.Block elseBlock = cond.elseBranch().isEmpty() ? null : ctx.newBlock("if.else");
            Mir.Block mergeBlock = ctx.newBlock("if.merge");

            current.terminator = new Mir.BranchTerm(cond.line(), test, thenBlock.id, elseBlock != null ? elseBlock.id : mergeBlock.id);

            Mir.Block thenEnd = lowerStatements(ctx, thenBlock, cond.thenBranch());
            if (thenEnd.terminator == null) {
                thenEnd.terminator = new Mir.JumpTerm(cond.line(), mergeBlock.id);
            }
            if (elseBlock != null) {
                Mir.Block elseEnd = lowerStatements(ctx, elseBlock, cond.elseBranch());
                if (elseEnd.terminator == null) {
                    elseEnd.terminator = new Mir.JumpTerm(cond.line(), mergeBlock.id);
                }
            }
            ctx.expressionEnd = mergeBlock;
            return mergeBlock;
        }
        if (stmt instanceof Hir.WhenStmt w) {
            Mir.Value subj = w.subject() != null ? lowerExpr(ctx, current, w.subject()) : null;
            current = latestOpenBlock(ctx, current);
            Mir.Block endBlock = ctx.newBlock("when.end");

            if (canBuildSwitch(subj, w.arms())) {
                int defaultTarget = endBlock.id;
                List<Mir.Block> armBlocks = new ArrayList<>();
                for (Hir.WhenArm arm : w.arms()) {
                    Mir.Block armBlock = ctx.newBlock(arm.isElse() ? "when.else" : "when.case");
                    armBlocks.add(armBlock);
                    if (arm.isElse()) { defaultTarget = armBlock.id;  }
                }
                buildSwitch(ctx, current, subj, w.arms(), armBlocks, defaultTarget, w.line());

                for (int i = 0; i < w.arms().size(); i++) {
                    Hir.WhenArm arm = w.arms().get(i);
                    Mir.Block armEnd = lowerStatements(ctx, armBlocks.get(i), arm.body());
                    if (arm.resultExpr() != null && armEnd.terminator == null) {
                        lowerExpr(ctx, armEnd, arm.resultExpr());
                        armEnd = latestOpenBlock(ctx, armEnd);
                    }
                    if (armEnd.terminator == null) {
                        armEnd.terminator = new Mir.JumpTerm(w.line(), endBlock.id);
                    }
                }
                ctx.expressionEnd = endBlock;
                return endBlock;
            }

            Mir.Block checkBlock = current;
            for (Hir.WhenArm arm : w.arms()) {
                Mir.Block armBody = ctx.newBlock(arm.isElse() ? "when.else" : "when.arm");
                if (arm.isElse()) {
                    checkBlock.terminator = new Mir.JumpTerm(arm.line(), armBody.id);
                    Mir.Block armEnd = lowerStatements(ctx, armBody, arm.body());
                    if (arm.resultExpr() != null && armEnd.terminator == null) {
                        lowerExpr(ctx, armEnd, arm.resultExpr());
                        armEnd = latestOpenBlock(ctx, armEnd);
                    }
                    if (armEnd.terminator == null) armEnd.terminator = new Mir.JumpTerm(arm.line(), endBlock.id);
                    checkBlock = null;
                    break;
                }
                Mir.Block nextCheck = ctx.newBlock("when.next");
                lowerWhenTests(ctx, checkBlock, subj, arm, armBody, nextCheck);
                Mir.Block armEnd = lowerStatements(ctx, armBody, arm.body());
                if (arm.resultExpr() != null && armEnd.terminator == null) {
                    lowerExpr(ctx, armEnd, arm.resultExpr());
                    armEnd = latestOpenBlock(ctx, armEnd);
                }
                if (armEnd.terminator == null) armEnd.terminator = new Mir.JumpTerm(arm.line(), endBlock.id);
                checkBlock = nextCheck;
            }
            if (checkBlock != null && checkBlock.terminator == null) {
                checkBlock.terminator = new Mir.JumpTerm(w.line(), endBlock.id);
            }
            ctx.expressionEnd = endBlock;
            return endBlock;
        }
        if (stmt instanceof Hir.WhileStmt loop) {
            Mir.Block header = ctx.newBlock("while.hdr");
            Mir.Block bodyBlock = ctx.newBlock("while.body");
            Mir.Block exitBlock = ctx.newBlock("while.exit");
            current.terminator = new Mir.JumpTerm(loop.line(), header.id);

            Mir.Value test = lowerExpr(ctx, header, loop.condition());
            Mir.Block headerEnd = latestOpenBlock(ctx, header);
            headerEnd.terminator = new Mir.BranchTerm(loop.line(), test, bodyBlock.id, exitBlock.id);

            ctx.loopStack.push(new LoopTarget(header.id, exitBlock.id, ctx.loopStack.size() + 1));
            try {
                Mir.Block bodyEnd = lowerStatements(ctx, bodyBlock, loop.body());
                if (bodyEnd.terminator == null) {
                    bodyEnd.terminator = new Mir.JumpTerm(loop.line(), header.id);
                }
            } finally {
                ctx.loopStack.pop();
            }
            ctx.expressionEnd = exitBlock;
            return exitBlock;
        }
        if (stmt instanceof Hir.ForRangeStmt fr) {
            Mir.Value startVal = lowerExpr(ctx, current, fr.start());
            current = latestOpenBlock(ctx, current);
            Mir.Value endVal = lowerExpr(ctx, current, fr.end());
            current = latestOpenBlock(ctx, current);
            recordDef(ctx, current.id, ctx.local(fr.varSymbol()), startVal);

            Mir.Block header = ctx.newBlock("for.hdr");
            Mir.Block bodyBlock = ctx.newBlock("for.body");
            Mir.Block latchBlock = ctx.newBlock("for.step");
            Mir.Block exitBlock = ctx.newBlock("for.exit");
            current.terminator = new Mir.JumpTerm(fr.line(), header.id);

            Mir.Value iv = readVar(ctx, header, ctx.local(fr.varSymbol()), IrType.INT, fr.line());
            Mir.Value cond = ctx.newValue(IrType.BOOL, "$for_cmp");
            header.instructions.add(new Mir.BinaryInstr(fr.line(), cond, "<=", iv, endVal));
            header.terminator = new Mir.BranchTerm(fr.line(), cond, bodyBlock.id, exitBlock.id);

            ctx.loopStack.push(new LoopTarget(latchBlock.id, exitBlock.id, ctx.loopStack.size() + 1));
            try {
                Set<Mir.DebugLocal> outerScope = ctx.scopeSnapshot();
                ctx.show(bodyBlock, ctx.local(fr.varSymbol()), fr.line());
                Mir.Block bodyEnd = lowerStatements(ctx, bodyBlock, fr.body());
                ctx.scopeTo(bodyEnd, outerScope, fr.line());
                if (bodyEnd.terminator == null) {
                    bodyEnd.terminator = new Mir.JumpTerm(fr.line(), latchBlock.id);
                }
            } finally {
                ctx.loopStack.pop();
            }

            Mir.Value ivStep = readVar(ctx, latchBlock, ctx.local(fr.varSymbol()), IrType.INT, fr.line());
            Mir.Value one = ctx.newValue(IrType.INT, "$one");
            latchBlock.instructions.add(new Mir.ConstInstr(fr.line(), one, 1));
            Mir.Value nextIv = ctx.newValue(IrType.INT, fr.varName());
            latchBlock.instructions.add(new Mir.BinaryInstr(fr.line(), nextIv, "+", ivStep, one));
            recordDef(ctx, latchBlock.id, ctx.local(fr.varSymbol()), nextIv);
            latchBlock.terminator = new Mir.JumpTerm(fr.line(), header.id);
            ctx.expressionEnd = exitBlock;
            return exitBlock;
        }
        if (stmt instanceof Hir.ForEachStmt fe) {
            Ast.ForEach syn = fe.syntax();
            Mir.Value coll = lowerExpr(ctx, current, fe.collection());
            current = latestOpenBlock(ctx, current);
            if(interop!=null && fe.varSymbol()!=null && ("иркут.память.Буфер".equals(coll.type().className()) || "иркут.память.Срез".equals(coll.type().className()))) {
                IrType item=IrType.fromSemantic(fe.varSymbol().type,fe.varSymbol().className);
                String suffix=MemoryIterationPlan.suffix(item);
                var snapshots= suffix==null ? MemoryIterationPlan.analyze(fe,interop) : Map.<Ast.Member,MemoryIterationPlan.Access>of();
                if(suffix!=null || !snapshots.isEmpty())return lowerMemoryLoop(ctx,current,fe,coll,item,suffix,snapshots);
            }
            if (syn != null && (syn.javaArrayComponent != null || syn.irkutArrayElementClass != null)) {
                Mir.Value zero = ctx.newValue(IrType.INT, "$idx0");
                current.instructions.add(new Mir.ConstInstr(fe.line(), zero, 0));
                LocalKey idxVar = new LocalKey("$arr_idx_" + current.id);
                recordDef(ctx, current.id, idxVar, zero);

                Mir.Value len = ctx.newValue(IrType.INT, "$arr_len");
                current.instructions.add(new Mir.FieldLoadInstr(fe.line(), len, coll, coll.type().className(), "length", false, null, null));

                Mir.Block header = ctx.newBlock("foreach.arr.hdr");
                Mir.Block bodyBlock = ctx.newBlock("foreach.arr.body");
                Mir.Block latchBlock = ctx.newBlock("foreach.arr.step");
                Mir.Block exitBlock = ctx.newBlock("foreach.arr.exit");
                current.terminator = new Mir.JumpTerm(fe.line(), header.id);

                Mir.Value curIdx = readVar(ctx, header, idxVar, IrType.INT, fe.line());
                Mir.Value cmp = ctx.newValue(IrType.BOOL, "$arr_cmp");
                header.instructions.add(new Mir.BinaryInstr(fe.line(), cmp, "<", curIdx, len));
                header.terminator = new Mir.BranchTerm(fe.line(), cmp, bodyBlock.id, exitBlock.id);

                IrType itemType = fe.varSymbol() != null
                    ? IrType.fromSemantic(fe.varSymbol().type, fe.varSymbol().className)
                    : (syn.javaArrayComponent != null ? IrType.fromJavaType(syn.javaArrayComponent) : IrType.ofObject(syn.irkutArrayElementClass, false));
                Mir.Value elem = ctx.newValue(itemType, fe.varName());
                bodyBlock.instructions.add(new Mir.ArrayLoadInstr(fe.line(), elem, coll, curIdx, syn.javaArrayComponent, null));
                recordDef(ctx, bodyBlock.id, ctx.local(fe.varSymbol()), elem);

                ctx.loopStack.push(new LoopTarget(latchBlock.id, exitBlock.id, ctx.loopStack.size() + 1));
                try {
                    Set<Mir.DebugLocal> outerScope = ctx.scopeSnapshot();
                    ctx.show(bodyBlock, ctx.local(fe.varSymbol()), fe.line());
                    Mir.Block bodyEnd = lowerStatements(ctx, bodyBlock, fe.body());
                    ctx.scopeTo(bodyEnd, outerScope, fe.line());
                    if (bodyEnd.terminator == null) {
                        bodyEnd.terminator = new Mir.JumpTerm(fe.line(), latchBlock.id);
                    }
                } finally {
                    ctx.loopStack.pop();
                }

                Mir.Value stepIdx = readVar(ctx, latchBlock, idxVar, IrType.INT, fe.line());
                Mir.Value one = ctx.newValue(IrType.INT, "$one");
                latchBlock.instructions.add(new Mir.ConstInstr(fe.line(), one, 1));
                Mir.Value nextIdx = ctx.newValue(IrType.INT, idxVar.name);
                latchBlock.instructions.add(new Mir.BinaryInstr(fe.line(), nextIdx, "+", stepIdx, one));
                recordDef(ctx, latchBlock.id, idxVar, nextIdx);
                latchBlock.terminator = new Mir.JumpTerm(fe.line(), header.id);
                ctx.expressionEnd = exitBlock;
                return exitBlock;
            }

            IrType itemType = fe.varSymbol() != null ? IrType.fromSemantic(fe.varSymbol().type, fe.varSymbol().className) : IrType.OBJECT;
            boolean listCursor = primitiveLists && "иркут.коллекции.Список".equals(coll.type().className())
                && syn != null && PrimitiveCollectionTypes.kind(syn.collection.genericType, "Список") != 0 && itemType.isPrimitive();
            boolean setCursor = primitiveHashes && "иркут.коллекции.Множество".equals(coll.type().className())
                && syn != null && PrimitiveCollectionTypes.kind(syn.collection.genericType, "Множество") != 0 && itemType.isPrimitive();
            boolean primitiveCursor = listCursor || setCursor;
            String iterOwner = listCursor ? "иркут/коллекции/Список$Cursor" : setCursor ? "иркут/коллекции/Множество$Cursor" : "java/util/Iterator";
            Mir.Value iter = ctx.newValue(IrType.ofObject(iterOwner.replace('/', '.'), false), "$iter");
            current.instructions.add(new Mir.CallInstr(fe.line(), iter, listCursor ? "иркут/коллекции/Список" : setCursor ? "иркут/коллекции/Множество" : "java/lang/Iterable",
                primitiveCursor ? "итератор_примитивов" : "iterator", coll, List.of(), true, null, null, null, null));

            Mir.Block header = ctx.newBlock("foreach.hdr");
            Mir.Block bodyBlock = ctx.newBlock("foreach.body");
            Mir.Block exitBlock = ctx.newBlock("foreach.exit");
            current.terminator = new Mir.JumpTerm(fe.line(), header.id);

            Mir.Value hasNext = ctx.newValue(IrType.BOOL, "$hasNext");
            header.instructions.add(new Mir.CallInstr(fe.line(), hasNext, iterOwner, "hasNext", iter, List.of(), true, null, null, null, null));
            header.terminator = new Mir.BranchTerm(fe.line(), hasNext, bodyBlock.id, exitBlock.id);

            Mir.Value rawItem = ctx.newValue(primitiveCursor ? itemType : IrType.OBJECT, "$rawItem");
            bodyBlock.instructions.add(new Mir.CallInstr(fe.line(), rawItem, iterOwner,
                primitiveCursor ? "следующий_"+MemoryIterationPlan.suffix(itemType) : "next", iter, List.of(), true, null, null, null, null));
            Mir.Value typedItem = emitConvertIfNeeded(ctx, bodyBlock, rawItem, itemType, fe.line());
            recordDef(ctx, bodyBlock.id, ctx.local(fe.varSymbol()), typedItem);

            ctx.loopStack.push(new LoopTarget(header.id, exitBlock.id, ctx.loopStack.size() + 1));
            try {
                Set<Mir.DebugLocal> outerScope = ctx.scopeSnapshot();
                ctx.show(bodyBlock, ctx.local(fe.varSymbol()), fe.line());
                Mir.Block bodyEnd = lowerStatements(ctx, bodyBlock, fe.body());
                ctx.scopeTo(bodyEnd, outerScope, fe.line());
                if (bodyEnd.terminator == null) {
                    bodyEnd.terminator = new Mir.JumpTerm(fe.line(), header.id);
                }
            } finally {
                ctx.loopStack.pop();
            }
            ctx.expressionEnd = exitBlock;
            return exitBlock;
        }
        if (stmt instanceof Hir.TryCatchStmt tc) {
            boolean hasFinally = !tc.finallyBody().isEmpty();
            boolean resourceCleanup = tc.syntax() != null && tc.syntax().resourceCleanup;
            FinallyScope scope = hasFinally ? new FinallyScope(tc.finallyBody(), ctx.loopStack.size(), resourceCleanup, tc.line(), ctx.scopeSnapshot()) : null;

            Mir.Block tryPre = ctx.newBlock("try.pre");
            Mir.Block tryBlock = ctx.newBlock("try.body");
            Mir.Block joinBlock = ctx.newBlock("try.join");
            current.terminator = new Mir.JumpTerm(tc.line(), tryPre.id);
            tryPre.terminator = new Mir.JumpTerm(tc.line(), tryBlock.id);

            int tryStartId = tryBlock.id;
            if (hasFinally) ctx.finallyStack.push(scope);
            Mir.Block tryEnd;
            int tryEndId;
            try {
                tryEnd = lowerStatements(ctx, tryBlock, tc.tryBody());
                tryEndId = ctx.blocks.size() - 1;
            } finally {
                if (hasFinally) ctx.finallyStack.pop();
            }

            if (tryEnd.terminator == null) {
                Mir.Block afterTry = tryEnd;
                if (hasFinally) {
                    Mir.Block cleanup = ctx.newBlock("finally.normal");
                    afterTry.terminator = new Mir.JumpTerm(tc.line(), cleanup.id);
                    afterTry = lowerStatements(ctx, cleanup, tc.finallyBody());
                }
                if (afterTry.terminator == null) {
                    afterTry.terminator = new Mir.JumpTerm(tc.line(), joinBlock.id);
                }
            }

            List<Integer> catchStartIds = new ArrayList<>();
            List<Integer> catchEndIds = new ArrayList<>();
            for (Hir.CatchArm c : tc.catches()) {
                Mir.Block catchBlock = ctx.newBlock("catch." + c.varName());
                int cStart = catchBlock.id;
                Mir.Value excVal = ctx.newValue(IrType.ofObject(c.exceptionInternalName(), false), c.varName());
                catchBlock.instructions.add(new Mir.CatchEntryInstr(c.line(), excVal, c.exceptionInternalName()));
                recordDef(ctx, catchBlock.id, ctx.local(c.syntax().symbol), excVal);

                for (int bId = tryStartId; bId <= tryEndId; bId++) {
                    if (bId == joinBlock.id) continue;
                    ctx.blocks.get(bId).exceptionalSuccessors.add(catchBlock.id);
                    ctx.exceptionEdges.add(new Mir.ExceptionEdge(bId, bId, catchBlock.id, c.exceptionInternalName(), c.varName()));
                }

                if (hasFinally) ctx.finallyStack.push(scope);
                Mir.Block catchEnd;
                int cEnd;
                try {
                    Set<Mir.DebugLocal> outerScope = ctx.scopeSnapshot();
                    ctx.show(catchBlock, ctx.local(c.syntax().symbol), c.line());
                    catchEnd = lowerStatements(ctx, catchBlock, c.body());
                    ctx.scopeTo(catchEnd, outerScope, c.line());
                    cEnd = ctx.blocks.size() - 1;
                } finally {
                    if (hasFinally) ctx.finallyStack.pop();
                }
                catchStartIds.add(cStart);
                catchEndIds.add(cEnd);

                if (catchEnd.terminator == null) {
                    Mir.Block afterCatch = catchEnd;
                    if (hasFinally) {
                        Mir.Block cleanup = ctx.newBlock("finally.catch.normal");
                        afterCatch.terminator = new Mir.JumpTerm(c.line(), cleanup.id);
                        afterCatch = lowerStatements(ctx, cleanup, tc.finallyBody());
                    }
                    if (afterCatch.terminator == null) {
                        afterCatch.terminator = new Mir.JumpTerm(c.line(), joinBlock.id);
                    }
                }
            }

            if (hasFinally) {
                Mir.Block uncaughtBlock = ctx.newBlock("finally.uncaught");
                Mir.Value uncaughtExc = ctx.newValue(IrType.ofObject("java.lang.Throwable", false), "$uncaught_exc");
                uncaughtBlock.instructions.add(new Mir.CatchEntryInstr(tc.line(), uncaughtExc, null));

                for (int bId = tryStartId; bId <= tryEndId; bId++) {
                    if (bId == joinBlock.id) continue;
                    ctx.blocks.get(bId).exceptionalSuccessors.add(uncaughtBlock.id);
                    ctx.exceptionEdges.add(new Mir.ExceptionEdge(bId, bId, uncaughtBlock.id, null, "$uncaught_exc"));
                }
                for (int ci = 0; ci < catchStartIds.size(); ci++) {
                    for (int bId = catchStartIds.get(ci); bId <= catchEndIds.get(ci); bId++) {
                        ctx.blocks.get(bId).exceptionalSuccessors.add(uncaughtBlock.id);
                        ctx.exceptionEdges.add(new Mir.ExceptionEdge(bId, bId, uncaughtBlock.id, null, "$uncaught_exc"));
                    }
                }

                if (resourceCleanup) {
                    Mir.Block closeTry = ctx.newBlock("using.close.try");
                    Mir.Block closeCatch = ctx.newBlock("using.close.catch");
                    Mir.Block rethrowBlock = ctx.newBlock("using.rethrow");
                    uncaughtBlock.terminator = new Mir.JumpTerm(tc.line(), closeTry.id);

                    int closeStart = closeTry.id;
                    int additionalCloseStart = ctx.blocks.size();
                    Mir.Block closeEnd = lowerStatements(ctx, closeTry, tc.finallyBody());
                    int closeEndId = ctx.blocks.size() - 1;
                    if (closeEnd.terminator == null) {
                        closeEnd.terminator = new Mir.JumpTerm(tc.line(), rethrowBlock.id);
                    }

                    Mir.Value closeExc = ctx.newValue(IrType.ofObject("java.lang.Throwable", false), "$close_exc");
                    closeCatch.instructions.add(new Mir.CatchEntryInstr(tc.line(), closeExc, "java/lang/Throwable"));
                    closeCatch.instructions.add(new Mir.CallInstr(tc.line(), null, "java/lang/Throwable", "addSuppressed",
                        uncaughtExc, List.of(closeExc), true, null, null, null, null));
                    closeCatch.terminator = new Mir.JumpTerm(tc.line(), rethrowBlock.id);

                    for (int bId = closeStart; bId <= closeEndId; bId++) {
                        if (bId != closeStart && bId < additionalCloseStart) continue;
                        ctx.blocks.get(bId).exceptionalSuccessors.add(closeCatch.id);
                        ctx.exceptionEdges.add(new Mir.ExceptionEdge(bId, bId, closeCatch.id, "java/lang/Throwable", "$close_exc"));
                    }
                    rethrowBlock.terminator = new Mir.ThrowTerm(tc.line(), uncaughtExc);
                } else {
                    Mir.Block finEnd = lowerStatements(ctx, uncaughtBlock, tc.finallyBody());
                    if (finEnd.terminator == null) {
                        finEnd.terminator = new Mir.ThrowTerm(tc.line(), uncaughtExc);
                    }
                }
            }

            ctx.expressionEnd = joinBlock;
            return joinBlock;
        }
        if (stmt instanceof Hir.RegionScopeStmt rs) {
            if (!rs.loweredBody().isEmpty()) {
                return lowerStatements(ctx, current, rs.loweredBody());
            }
            Set<Mir.DebugLocal> enclosing = ctx.scopeSnapshot();
            for (Hir.VarDecl res : rs.resources()) current = lowerStmt(ctx, current, res);
            current = lowerStatements(ctx, current, rs.body());
            ctx.scopeTo(current, enclosing, rs.line());
            return current;
        }
        if (stmt instanceof Hir.ReturnStmt ret) {
            Mir.Value val = ret.value() != null ? lowerExpr(ctx, current, ret.value()) : null;
            current = latestOpenBlock(ctx, current);
            val = emitConvertIfNeeded(ctx, current, val, ctx.returnType, ret.line());
            if (!ctx.finallyStack.isEmpty()) {
                LocalKey retVar = new LocalKey("$ret_val_" + current.id);
                if (val != null) {
                    recordDef(ctx, current.id, retVar, val);
                }
                current = emitActiveFinallies(ctx, current, 0);
                if (val != null && current.terminator == null) {
                    val = readVar(ctx, current, retVar, val.type(), ret.line());
                }
            }
            if (current.terminator == null) {
                current.terminator = new Mir.ReturnTerm(ret.line(), val);
            }
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.ThrowStmt thr) {
            Mir.Value exc = lowerExpr(ctx, current, thr.value());
            current = latestOpenBlock(ctx, current);
            current.terminator = new Mir.ThrowTerm(thr.line(), exc);
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.BreakStmt br) {
            if (!ctx.loopStack.isEmpty()) {
                LoopTarget lt = ctx.loopStack.peek();
                current = emitActiveFinallies(ctx, current, lt.loopDepth());
                if (current.terminator == null) {
                    current.terminator = new Mir.JumpTerm(br.line(), lt.breakBlockId());
                }
            } else {
                current.terminator = new Mir.UnreachableTerm(br.line());
            }
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.ContinueStmt cont) {
            if (!ctx.loopStack.isEmpty()) {
                LoopTarget lt = ctx.loopStack.peek();
                current = emitActiveFinallies(ctx, current, lt.loopDepth());
                if (current.terminator == null) {
                    current.terminator = new Mir.JumpTerm(cont.line(), lt.continueBlockId());
                }
            } else {
                current.terminator = new Mir.UnreachableTerm(cont.line());
            }
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.PrintStmt pr) {
            Mir.Value val = pr.value() != null ? lowerExpr(ctx, current, pr.value()) : null;
            current = latestOpenBlock(ctx, current);
            Mir.Value end = pr.end() != null ? lowerExpr(ctx, current, pr.end()) : null;
            current = latestOpenBlock(ctx, current);
            current.instructions.add(new Mir.PrintInstr(pr.line(), val, end));
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.ExprStmt es) {
            lowerExpr(ctx, current, es.expr());
            current = latestOpenBlock(ctx, current);
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.BlockStmt bs) {
            return lowerStatements(ctx, current, bs.statements());
        }
        if (stmt instanceof Hir.ForwardCallStmt fc) {
            var target = fc.target();
            Mir.Value recv = target.ownerClass == null || target.staticMember ? null : readVar(ctx, current, ctx.receiver, ctx.varTypes.get(ctx.receiver), fc.line());
            List<Mir.Value> args = new ArrayList<>();
            for (Hir.Expr arg : fc.args()) { args.add(lowerExpr(ctx, current, arg)); current = latestOpenBlock(ctx, current); }
            Mir.Value result = ctx.returnType.kind() == IrType.Kind.VOID ? null : ctx.newValue(ctx.returnType, "$forward");
            current.instructions.add(new Mir.CallInstr(fc.line(), result, target.ownerClass, target.syntax.name, recv,
                List.copyOf(args), recv != null, target, null, null, null, null));
            current.terminator = new Mir.ReturnTerm(fc.line(), result);
            ctx.expressionEnd = current; return current;
        }
        if (stmt instanceof Hir.ForwardCtorStmt ci) {
            Mir.Value recv = readVar(ctx, current, ctx.receiver, ctx.varTypes.get(ctx.receiver), ci.line());
            List<Mir.Value> args = new ArrayList<>();
            for (Hir.Expr arg : ci.args()) { args.add(lowerExpr(ctx, current, arg)); current = latestOpenBlock(ctx, current); }
            current.instructions.add(new Mir.ForwardCtorInstr(ci.line(), recv, ci.owner(), List.copyOf(args), ci.target(),
                ci.javaConstructor(), ci.useDefaults(), ci.enumPrefix()));
            ctx.expressionEnd = current; return current;
        }
        if (stmt instanceof Hir.RawStoreStmt rs) {
            Mir.Value val = lowerExpr(ctx, current, rs.value()); current = latestOpenBlock(ctx, current);
            Mir.Value recv = rs.isStatic() ? null : readVar(ctx, current, ctx.receiver, ctx.varTypes.get(ctx.receiver), rs.line());
            current.instructions.add(new Mir.RawStoreInstr(rs.line(), recv, rs.owner(), rs.name(), rs.storageType(), val, rs.isStatic()));
            ctx.expressionEnd = current; return current;
        }
        if (stmt instanceof Hir.EnumEntryStmt ee) {
            List<Mir.Value> args = new ArrayList<>();
            for (Hir.Expr arg : ee.args()) { args.add(lowerExpr(ctx, current, arg)); current = latestOpenBlock(ctx, current); }
            current.instructions.add(new Mir.EnumEntryInstr(ee.line(), ee.owner(), ee.name(), ee.ordinal(), List.copyOf(args), ee.target(), ee.plan()));
            ctx.expressionEnd = current; return current;
        }
        if (stmt instanceof Hir.EnumValuesStmt ev) {
            current.instructions.add(new Mir.EnumValuesInstr(ev.line(), ev.owner(), ev.entries()));
            ctx.expressionEnd = current; return current;
        }
        if (stmt instanceof Hir.ConstructorInitStmt ci) {
            Mir.Value recv = readVar(ctx, current, ctx.receiver, ctx.varTypes.get(ctx.receiver), ci.line());
            List<Mir.Value> args = new ArrayList<>();
            if (ci.enumPrefix()) {
                args.add(ctx.hiddenParameters.get("$enum$name"));
                args.add(ctx.hiddenParameters.get("$enum$ordinal"));
            }
            for (Hir.Expr arg : ci.arguments()) {
                args.add(lowerExpr(ctx, current, arg));
                current = latestOpenBlock(ctx, current);
            }
            current.instructions.add(new Mir.ConstructorInitInstr(ci.line(), recv, ci.owner(), List.copyOf(args),
                ci.target(), ci.plan(), ci.javaConstructor(), ci.enumPrefix(), ci.enumSuper()));
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.SuperCallStmt sc) {
            List<Mir.Value> args = new ArrayList<>();
            for (Hir.Expr a : sc.arguments()) {
                args.add(lowerExpr(ctx, current, a));
                current = latestOpenBlock(ctx, current);
            }
            current.instructions.add(new Mir.CallInstr(sc.line(), null, "<super>", "<init>", null, args, false,
                sc.syntax().target, sc.syntax().invocation, null, null));
            ctx.expressionEnd = current;
            return current;
        }
        if (stmt instanceof Hir.ThisCallStmt tc) {
            List<Mir.Value> args = new ArrayList<>();
            for (Hir.Expr a : tc.arguments()) {
                args.add(lowerExpr(ctx, current, a));
                current = latestOpenBlock(ctx, current);
            }
            current.instructions.add(new Mir.CallInstr(tc.line(), null, "<this>", "<init>", null, args, false,
                tc.syntax().target, tc.syntax().invocation, null, null));
            ctx.expressionEnd = current;
            return current;
        }
        throw new IllegalStateException("Неподдерживаемая инструкция HIR при понижении в MIR: " + stmt.getClass().getName());
    }

    /** Evaluate alternatives in order, branching immediately on the first match. */
    private void lowerWhenTests(FuncContext ctx, Mir.Block check, Mir.Value subject,
                                Hir.WhenArm arm, Mir.Block matched, Mir.Block unmatched) {
        int remaining = arm.patterns().size() + arm.typeChecks().size();
        if (remaining == 0) throw new IllegalStateException("Пустая ветка выбор на строке " + arm.line());
        for (Hir.Expr pattern : arm.patterns()) {
            Mir.Value value = lowerExpr(ctx, check, pattern);
            check = latestOpenBlock(ctx, check);
            Mir.Value condition = value;
            if (subject != null) {
                condition = ctx.newValue(IrType.BOOL, "$when_cmp");
                check.instructions.add(new Mir.BinaryInstr(arm.line(), condition, "==", subject, value));
            }
            Mir.Block next = --remaining == 0 ? unmatched : ctx.newBlock("when.test");
            check.terminator = new Mir.BranchTerm(arm.line(), condition, matched.id, next.id);
            check = next;
        }
        for (int i = 0; i < arm.typeChecks().size(); i++) {
            String type = arm.typeChecks().get(i);
            Ast.WhenPattern pattern = arm.syntax() != null && i < arm.syntax().patterns.size() ? arm.syntax().patterns.get(i) : null;
            String internal = pattern != null ? pattern.jvmInternal : type.replace('.', '/');
            Mir.Value condition = ctx.newValue(IrType.BOOL, "$when_is");
            check.instructions.add(new Mir.InstanceOfInstr(arm.line(), condition, subject, type, internal));
            Mir.Block next = --remaining == 0 ? unmatched : ctx.newBlock("when.test");
            check.terminator = new Mir.BranchTerm(arm.line(), condition, matched.id, next.id);
            check = next;
        }
    }

    private Integer enumKey(Mir.Value subject, Hir.Expr pattern) {
        String className = subject.type().className();
        if (className == null) return null;
        List<String> entries = enumEntries.get(className);
        if (entries != null) {
            if (pattern instanceof Hir.FieldRefExpr field && field.syntax() != null && field.syntax().field != null) {
                var symbol = field.syntax().field;
                if (symbol.staticMember && className.equals(symbol.ownerClass)) {
                    int ordinal = entries.indexOf(symbol.name);
                    return ordinal < 0 ? null : ordinal;
                }
            }
            return null;
        }
        if (interop != null && pattern instanceof Hir.FieldRefExpr field && field.syntax() != null && field.syntax().javaField != null) {
            var jf = field.syntax().javaField;
            JavaInterop.JavaType javaEnum = interop.load(className);
            if (javaEnum != null && javaEnum.isEnum() && jf.isStatic() && javaEnum.internalName().equals(jf.owner())) {
                List<String> constants = interop.enumConstants(javaEnum);
                int ordinal = constants.indexOf(jf.name());
                return ordinal < 0 ? null : ordinal;
            }
        }
        return null;
    }

    private Object switchKey(Mir.Value subject, Hir.Expr pattern) {
        return switch (subject.type().kind()) {
            case INT, CHAR -> tryExtractSwitchKey(pattern);
            case STRING -> pattern instanceof Hir.ConstExpr c && c.value() instanceof String str ? str : null;
            case OBJECT -> enumKey(subject, pattern);
            default -> null;
        };
    }

    private boolean canBuildSwitch(Mir.Value subject, List<Hir.WhenArm> arms) {
        // Nullable subjects and effectful/non-constant patterns retain ordered comparison semantics.
        if (!switchEnabled || subject == null || subject.type().nullable()) return false;
        Set<Object> seen = new LinkedHashSet<>();
        for (Hir.WhenArm arm : arms) {
            if (!arm.typeChecks().isEmpty()) return false;
            if (arm.isElse()) continue;
            for (Hir.Expr pat : arm.patterns()) {
                Object key = switchKey(subject, pat);
                if (key == null || !seen.add(key)) return false;
            }
        }
        return seen.size() >= 2;
    }

    private record StringCase(String text, int target) {}
    private void buildSwitch(FuncContext ctx, Mir.Block dispatch, Mir.Value subject, List<Hir.WhenArm> arms,
                             List<Mir.Block> armBlocks, int defaultTarget, int line) {
        List<Mir.SwitchCase> cases = new ArrayList<>();
        Mir.Value selector = subject;
        if (subject.type().kind() == IrType.Kind.STRING) {
            selector = ctx.newValue(IrType.INT, "$hash");
            dispatch.instructions.add(new Mir.CallInstr(line, selector, "java/lang/String", "hashCode", subject, List.of(), true, null, null, null, null));
            Map<Integer,List<StringCase>> buckets = new LinkedHashMap<>();
            for (int i=0;i<arms.size();i++) if (!arms.get(i).isElse()) {
                for (Hir.Expr pattern : arms.get(i).patterns()) {
                    String key = (String)switchKey(subject, pattern);
                    buckets.computeIfAbsent(key.hashCode(), ignored -> new ArrayList<>()).add(new StringCase(key, armBlocks.get(i).id));
                }
            }
            for (var bucket : buckets.entrySet()) {
                Mir.Block check = ctx.newBlock("when.hash");
                cases.add(new Mir.SwitchCase(bucket.getKey(),check.id));
                for (int i=0;i<bucket.getValue().size();i++) {
                    StringCase match = bucket.getValue().get(i);
                    Mir.Value literal = ctx.newValue(IrType.STRING,"$string_key");
                    check.instructions.add(new Mir.ConstInstr(line,literal,match.text()));
                    Mir.Value same = ctx.newValue(IrType.BOOL,"$string_equals");
                    check.instructions.add(new Mir.BinaryInstr(line,same,"==",subject,literal));
                    Mir.Block next = i+1==bucket.getValue().size() ? null : ctx.newBlock("when.collision");
                    check.terminator = new Mir.BranchTerm(line,same,match.target(),next==null?defaultTarget:next.id);
                    check = next;
                }
            }
        } else {
            if (subject.type().kind() == IrType.Kind.OBJECT) {
                selector = ctx.newValue(IrType.INT,"$ordinal");
                if (enumEntries.containsKey(subject.type().className())) {
                    dispatch.instructions.add(new Mir.CallInstr(line,selector,"java/lang/Enum","ordinal",subject,List.of(),true,null,null,null,null));
                } else {
                    // A separately compiled enum may be reordered. Translate
                    // its runtime ordinal through a name-based mapping first.
                    List<String> names=interop.enumConstants(interop.load(subject.type().className()));
                    Mir.Value schema=ctx.newValue(IrType.STRING,"$enum_schema");
                    dispatch.instructions.add(new Mir.ConstInstr(line,schema,String.join("\u0000",names)));
                    Mir.Value enumValue=emitConvertIfNeeded(ctx,dispatch,subject,IrType.ofObject("java.lang.Enum",false),line);
                    dispatch.instructions.add(new Mir.CallInstr(line,selector,"иркут/рантайм/EnumSwitch","key",null,List.of(enumValue,schema),false,null,null,null,null));
                }
            }
            for (int i=0;i<arms.size();i++) if (!arms.get(i).isElse())
                for (Hir.Expr pattern:arms.get(i).patterns()) cases.add(new Mir.SwitchCase((Integer)switchKey(subject,pattern),armBlocks.get(i).id));
        }
        int min = cases.stream().mapToInt(Mir.SwitchCase::key).min().orElse(0);
        int max = cases.stream().mapToInt(Mir.SwitchCase::key).max().orElse(0);
        long span = (long)max-min+1;
        dispatch.terminator = new Mir.SwitchTerm(line,selector,defaultTarget,List.copyOf(cases),span<=Math.max(8,cases.size()*2L));
    }

    private Integer tryExtractSwitchKey(Hir.Expr pat) {
        if (pat instanceof Hir.ConstExpr ce) {
            if (ce.value() instanceof BigInteger bi) {
                try { return bi.intValueExact(); } catch (ArithmeticException ex) { return null; }
            }
            if (ce.value() instanceof Number num) return num.intValue();
            if (ce.value() instanceof Character ch) return (int) ch;
        }
        if (pat instanceof Hir.UnaryExpr ue && "-".equals(ue.operator()) && ue.operand() instanceof Hir.ConstExpr ce) {
            if (ce.value() instanceof BigInteger bi) {
                try { return bi.negate().intValueExact(); } catch (ArithmeticException ex) { return null; }
            }
            if (ce.value() instanceof Number num) return -num.intValue();
        }
        return null;
    }


    private JavaInterop.ResolvedMethod memoryMethod(String name,List<irkut.semantic.SemanticAnalyzer.Type> types) {
        var method=interop.method(interop.load("иркут.память.Срез"),name,false,types,java.util.Collections.nCopies(types.size(),null));
        if(method==null)throw new IllegalStateException("Не найден метод памяти: "+name);
        return method;
    }

    private Mir.Value memoryCall(FuncContext ctx,Mir.Block block,int line,Mir.Value receiver,String name,IrType result,List<Mir.Value> args) {
        var java=memoryMethod(name,args.stream().map(v->v.type().semanticType()).toList());
        var value=ctx.newValue(result,"$memory");
        block.instructions.add(new Mir.CallInstr(line,value,java.owner(),java.name(),receiver,args,true,null,null,java,null));
        return value;
    }

    private Mir.Block lowerMemoryLoop(FuncContext ctx,Mir.Block current,Hir.ForEachStmt fe,Mir.Value coll,IrType item,String primitive,Map<Ast.Member,MemoryIterationPlan.Access> snapshots) {
        int line=fe.line();
        Mir.Value zero=ctx.newValue(IrType.LONG,"$idx0"); current.instructions.add(new Mir.ConstInstr(line,zero,0L));
        LocalKey index=new LocalKey("$memory_index_"+current.id); recordDef(ctx,current.id,index,zero);
        Mir.Value len=memoryCall(ctx,current,line,coll,"размер",IrType.LONG,List.of());
        Mir.Block header=ctx.newBlock("foreach.memory.hdr"), body=ctx.newBlock("foreach.memory.body"), latch=ctx.newBlock("foreach.memory.step"), exit=ctx.newBlock("foreach.memory.exit");
        current.terminator=new Mir.JumpTerm(line,header.id);
        Mir.Value i=readVar(ctx,header,index,IrType.LONG,line), cmp=ctx.newValue(IrType.BOOL,"$memory_cmp");
        header.instructions.add(new Mir.BinaryInstr(line,cmp,"<",i,len)); header.terminator=new Mir.BranchTerm(line,cmp,body.id,exit.id);
        if(primitive!=null)recordDef(ctx,body.id,ctx.local(fe.varSymbol()),memoryCall(ctx,body,line,coll,"получить_"+primitive,item,List.of(i)));
        else {
            var byPath=new java.util.TreeMap<String,MemoryIterationPlan.Access>();
            for(var a:snapshots.values())byPath.put(a.path(),a);
            var values=new LinkedHashMap<String,Mir.Value>();
            for(var a:byPath.values()) {
                Mir.Value path=ctx.newValue(IrType.STRING,"$field");body.instructions.add(new Mir.ConstInstr(line,path,a.path()));
                values.put(a.path(),memoryCall(ctx,body,line,coll,"получить_"+MemoryIterationPlan.suffix(a.type()),a.type(),List.of(i,path)));
            }
            for(var e:snapshots.entrySet())ctx.memorySnapshots.put(e.getKey(),values.get(e.getValue().path()));
        }
        ctx.loopStack.push(new LoopTarget(latch.id,exit.id,ctx.loopStack.size()+1));
        try {
            Set<Mir.DebugLocal> outer=ctx.scopeSnapshot();
            if(primitive!=null)ctx.show(body,ctx.local(fe.varSymbol()),line);
            Mir.Block end=lowerStatements(ctx,body,fe.body()); ctx.scopeTo(end,outer,line);
            if(end.terminator==null)end.terminator=new Mir.JumpTerm(line,latch.id);
        } finally {ctx.loopStack.pop();for(var key:snapshots.keySet())ctx.memorySnapshots.remove(key);}
        Mir.Value previous=readVar(ctx,latch,index,IrType.LONG,line), one=ctx.newValue(IrType.LONG,"$one"), next=ctx.newValue(IrType.LONG,index.name);
        latch.instructions.add(new Mir.ConstInstr(line,one,1L));latch.instructions.add(new Mir.BinaryInstr(line,next,"+",previous,one));recordDef(ctx,latch.id,index,next);
        latch.terminator=new Mir.JumpTerm(line,header.id);ctx.expressionEnd=exit;return exit;
    }

    private Mir.Value lowerExpr(FuncContext ctx, Mir.Block current, Hir.Expr expr) {
        Mir.Value raw = lowerExprUnchecked(ctx, current, expr);
        if (expr.syntax() == null || !expr.syntax().implicitPlatformCheck || raw == null || !raw.type().isReference()) return raw;
        current = latestOpenBlock(ctx, current);
        Mir.Value checked = ctx.newValue(raw.type(), "$platform_nonnull");
        current.instructions.add(new Mir.CheckNotNullInstr(expr.line(), checked, raw));
        return checked;
    }

    private Mir.Value lowerExprUnchecked(FuncContext ctx, Mir.Block current, Hir.Expr expr) {
        ctx.expressionEnd = current;
        if (expr == null) {
            throw new IllegalArgumentException("Ожидалось непустое выражение HIR при понижении в MIR");
        }
        if (expr instanceof Hir.RawLoadExpr raw) {
            Mir.Value recv=raw.isStatic()?null:readVar(ctx,current,ctx.receiver,ctx.varTypes.get(ctx.receiver),raw.line());
            Mir.Value result=ctx.newValue(raw.type(),"$raw_field");
            current.instructions.add(new Mir.FieldLoadInstr(raw.line(),result,recv,raw.owner(),raw.name(),raw.isStatic(),null,null));
            return result;
        }
        if (expr instanceof Hir.EnumHelperExpr helper) {
            int line=helper.line(); Mir.Value raw;
            if(helper.name()==null) {
                Mir.Value array=ctx.newValue(helper.type(),"$enum_values");
                current.instructions.add(new Mir.FieldLoadInstr(line,array,null,helper.owner(),"$VALUES",true,null,null));
                raw=ctx.newValue(IrType.OBJECT,"$clone");
                current.instructions.add(new Mir.CallInstr(line,raw,helper.type().descriptor(),"clone",array,List.of(),true,null,null,null,null));
            } else {
                Mir.Value clazz=ctx.newValue(IrType.ofObject("java.lang.Class",false),"$enum_class");
                current.instructions.add(new Mir.ConstInstr(line,clazz,new Mir.ClassConstant(helper.owner(),false)));
                Mir.Value name=lowerExpr(ctx,current,helper.name()); current=latestOpenBlock(ctx,current);
                raw=ctx.newValue(IrType.ofObject("java.lang.Enum",false),"$enum_value");
                current.instructions.add(new Mir.CallInstr(line,raw,"java/lang/Enum","valueOf",null,List.of(clazz,name),false,null,null,null,null));
            }
            Mir.Value result=ctx.newValue(helper.type(),"$enum_result");
            String target=helper.name()==null?helper.type().descriptor():helper.owner();
            current.instructions.add(new Mir.CastInstr(line,result,raw,target,target,false));
            return result;
        }
        if (expr instanceof Hir.ConstExpr ce) {
            Mir.Value v = ctx.newValue(ce.type(), "$const");
            current.instructions.add(new Mir.ConstInstr(ce.line(), v, ce.value()));
            return v;
        }
        if (expr instanceof Hir.LocalRefExpr lr) {
            Ast.Name syn = lr.syntax();
            if (syn != null && syn.field != null) {
                Mir.Value recv = syn.field.staticMember ? null
                    : readVar(ctx, current, ctx.receiver, IrType.ofObject(syn.field.ownerClass, false), lr.line());
                Mir.Value res = ctx.newValue(lr.type(), lr.name());
                current.instructions.add(new Mir.FieldLoadInstr(lr.line(), res, recv, syn.field.ownerClass, lr.name(), syn.field.staticMember, syn.field, null));
                return res;
            }
            if ("родитель".equals(lr.name()) || "это".equals(lr.name())) {
                return readVar(ctx, current, ctx.receiver, lr.type(), lr.line());
            }
            boolean isMutCap = (lr.symbol() != null && lr.symbol().mutableCapture)
                || ctx.mutableCaptureVars.containsKey(ctx.local(lr.symbol()));
            if (isMutCap) {
                IrType elemType = ctx.mutableCaptureVars.getOrDefault(ctx.local(lr.symbol()), lr.type());
                String cellDesc = mutableCellArrayDescriptor(elemType);
                Mir.Value cell = readVar(ctx, current, ctx.local(lr.symbol()), IrType.ofObject(cellDesc, false), lr.line());
                Mir.Value zero = ctx.newValue(IrType.INT, "$zero");
                current.instructions.add(new Mir.ConstInstr(lr.line(), zero, 0));
                Mir.Value val = ctx.newValue(lr.type(), lr.name());
                current.instructions.add(new Mir.ArrayLoadInstr(lr.line(), val, cell, zero, null, null));
                return val;
            }
            Mir.Value value = readVar(ctx, current, ctx.local(lr.symbol()), lr.type(), lr.line());
            return emitConvertIfNeeded(ctx, current, value, lr.type(), lr.line());
        }
        if (expr instanceof Hir.FieldRefExpr fr) {
            Ast.Member syn = fr.syntax();
            Mir.Value snapshot=ctx.memorySnapshots.get(syn);
            if(snapshot!=null)return snapshot;
            if (syn != null && (syn.primitiveClassOwner != null || syn.classLiteralJvm != null)) {
                Mir.Value res = ctx.newValue(fr.type(), "$class");
                String target = syn.primitiveClassOwner != null ? syn.primitiveClassOwner : syn.classLiteralJvm;
                current.instructions.add(new Mir.ConstInstr(fr.line(), res, new Mir.ClassConstant(target,syn.primitiveClassOwner!=null)));
                return res;
            }
            if (syn != null && (syn.javaArrayLength || syn.collectionSizeProperty)) {
                Mir.Value recv = lowerExpr(ctx, current, fr.object());
                current = latestOpenBlock(ctx, current);
                Mir.Value res = ctx.newValue(IrType.INT, "$size");
                if (syn.javaArrayLength) {
                    current.instructions.add(new Mir.FieldLoadInstr(fr.line(), res, recv, recv.type().className(), "length", false, null, null));
                } else {
                    current.instructions.add(new Mir.CallInstr(fr.line(), res, recv.type().className(), "размер", recv, List.of(), true, null, null, null, null));
                }
                return res;
            }
            if(syn!=null && syn.binaryProperty!=null) {
                var getter=syn.binaryProperty.getter();
                Mir.Value recv=getter.isStatic()?null:lowerExpr(ctx,current,fr.object()); current=latestOpenBlock(ctx,current);
                if(fr.safe() && recv!=null) {
                    Mir.Block yes=ctx.newBlock("safe.property.ok"), no=ctx.newBlock("safe.property.null"), merge=ctx.newBlock("safe.property.merge");
                    LocalKey result=new LocalKey("$safe_property_"+merge.id);
                    Mir.Value absent=ctx.newValue(IrType.NULL,"$null"), cond=ctx.newValue(IrType.BOOL,"$nonnull");
                    current.instructions.add(new Mir.ConstInstr(fr.line(),absent,null));
                    current.instructions.add(new Mir.BinaryInstr(fr.line(),cond,"!==",recv,absent));
                    current.terminator=new Mir.BranchTerm(fr.line(),cond,yes.id,no.id);
                    IrType rawType=getter.result().isPrimitive()?IrType.fromJavaType(getter.result()):fr.type();
                    Mir.Value loaded=ctx.newValue(rawType,fr.fieldName());
                    yes.instructions.add(new Mir.CallInstr(fr.line(),loaded,getter.owner(),getter.name(),recv,List.of(),true,null,null,getter,null));
                    recordDef(ctx,yes.id,result,emitConvertIfNeeded(ctx,yes,loaded,fr.type(),fr.line()));
                    yes.terminator=new Mir.JumpTerm(fr.line(),merge.id);
                    Mir.Value missing=ctx.newValue(fr.type(),"$absent"); no.instructions.add(new Mir.ConstInstr(fr.line(),missing,null)); recordDef(ctx,no.id,result,missing);
                    no.terminator=new Mir.JumpTerm(fr.line(),merge.id);
                    ctx.expressionEnd=merge;return readVar(ctx,merge,result,fr.type(),fr.line());
                }
                Mir.Value result=ctx.newValue(fr.type(),fr.fieldName());
                current.instructions.add(new Mir.CallInstr(fr.line(),result,getter.owner(),getter.name(),recv,List.of(),!getter.isStatic(),null,null,getter,null));
                return result;
            }
            Mir.Value recv = fr.isStatic() ? null : lowerExpr(ctx, current, fr.object());
            current = latestOpenBlock(ctx, current);
            String owner = syn != null && syn.javaField != null ? syn.javaField.owner()
                : (syn != null && syn.field != null ? syn.field.ownerClass : (recv != null ? recv.type().className() : ""));
            if (fr.safe() && recv != null) {
                Mir.Block nonNullBlock = ctx.newBlock("safe.field.ok");
                Mir.Block nullBlock = ctx.newBlock("safe.field.null");
                Mir.Block mergeBlock = ctx.newBlock("safe.field.merge");
                LocalKey resVar = new LocalKey("$safe_fld_" + mergeBlock.id);

                Mir.Value nullVal = ctx.newValue(IrType.NULL, "$null");
                current.instructions.add(new Mir.ConstInstr(fr.line(), nullVal, null));
                Mir.Value cond = ctx.newValue(IrType.BOOL, "$nonnull");
                current.instructions.add(new Mir.BinaryInstr(fr.line(), cond, "!==", recv, nullVal));
                current.terminator = new Mir.BranchTerm(fr.line(), cond, nonNullBlock.id, nullBlock.id);

                IrType rawType = syn != null && syn.javaField != null
                    ? (syn.javaField.result().isPrimitive() ? IrType.fromJavaType(syn.javaField.result()) : fr.type())
                    : (syn != null && syn.field != null ? IrType.fromSemantic(syn.field.type, syn.field.className) : fr.type());
                Mir.Value loaded = ctx.newValue(rawType, fr.fieldName());
                nonNullBlock.instructions.add(new Mir.FieldLoadInstr(fr.line(), loaded, recv, owner, fr.fieldName(), false,
                    syn != null ? syn.field : null, syn != null ? syn.javaField : null));
                Mir.Value boxed = emitConvertIfNeeded(ctx, nonNullBlock, loaded, fr.type(), fr.line());
                recordDef(ctx, nonNullBlock.id, resVar, boxed);
                nonNullBlock.terminator = new Mir.JumpTerm(fr.line(), mergeBlock.id);

                Mir.Value absent = ctx.newValue(fr.type(), "$absent");
                nullBlock.instructions.add(new Mir.ConstInstr(fr.line(), absent, null));
                recordDef(ctx, nullBlock.id, resVar, absent);
                nullBlock.terminator = new Mir.JumpTerm(fr.line(), mergeBlock.id);

                ctx.expressionEnd = mergeBlock;
                return readVar(ctx, mergeBlock, resVar, fr.type(), fr.line());
            }
            Mir.Value res = ctx.newValue(fr.type(), fr.fieldName());
            current.instructions.add(new Mir.FieldLoadInstr(fr.line(), res, recv, owner, fr.fieldName(), fr.isStatic(),
                syn != null ? syn.field : null, syn != null ? syn.javaField : null));
            return res;
        }
        if (expr instanceof Hir.UnaryExpr ue) {
            Mir.Value op = lowerExpr(ctx, current, ue.operand());
            current = latestOpenBlock(ctx, current);
            Mir.Value res = ctx.newValue(ue.type(), "$un");
            current.instructions.add(new Mir.UnaryInstr(ue.line(), res, ue.operator(), op));
            return res;
        }
        if (expr instanceof Hir.BinaryExpr be) {
            String op = be.operator();
            if ("??".equals(op)) {
                Mir.Value left = lowerExpr(ctx, current, be.left());
                current = latestOpenBlock(ctx, current);
                Mir.Block nonNullBlock = ctx.newBlock("coalesce.nonnull");
                Mir.Block nullBlock = ctx.newBlock("coalesce.null");
                Mir.Block mergeBlock = ctx.newBlock("coalesce.merge");

                Mir.Value nullVal = ctx.newValue(IrType.NULL, "$null");
                current.instructions.add(new Mir.ConstInstr(be.line(), nullVal, null));
                Mir.Value isNotNull = ctx.newValue(IrType.BOOL, "$not_null");
                current.instructions.add(new Mir.BinaryInstr(be.line(), isNotNull, "!==", left, nullVal));
                current.terminator = new Mir.BranchTerm(be.line(), isNotNull, nonNullBlock.id, nullBlock.id);

                LocalKey resVar = new LocalKey("$coalesce_" + mergeBlock.id);
                Mir.Value unboxedLeft = emitConvertIfNeeded(ctx, nonNullBlock, left, be.type(), be.line());
                recordDef(ctx, nonNullBlock.id, resVar, unboxedLeft);
                nonNullBlock.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                Mir.Value right = lowerExpr(ctx, nullBlock, be.right());
                Mir.Block nullEnd = latestOpenBlock(ctx, nullBlock);
                Mir.Value convRight = emitConvertIfNeeded(ctx, nullEnd, right, be.type(), be.line());
                recordDef(ctx, nullEnd.id, resVar, convRight);
                nullEnd.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                ctx.expressionEnd = mergeBlock;
                return readVar(ctx, mergeBlock, resVar, be.type(), be.line());
            }
            if ("&&".equals(op) || "и".equals(op)) {
                Mir.Value left = lowerExpr(ctx, current, be.left());
                current = latestOpenBlock(ctx, current);
                Mir.Block rhsBlock = ctx.newBlock("and.rhs");
                Mir.Block falseBlock = ctx.newBlock("and.false");
                Mir.Block mergeBlock = ctx.newBlock("and.merge");
                current.terminator = new Mir.BranchTerm(be.line(), left, rhsBlock.id, falseBlock.id);

                LocalKey resVar = new LocalKey("$and_" + mergeBlock.id);
                Mir.Value right = lowerExpr(ctx, rhsBlock, be.right());
                Mir.Block rhsEnd = latestOpenBlock(ctx, rhsBlock);
                recordDef(ctx, rhsEnd.id, resVar, right);
                rhsEnd.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                Mir.Value fVal = ctx.newValue(IrType.BOOL, "$false");
                falseBlock.instructions.add(new Mir.ConstInstr(be.line(), fVal, Boolean.FALSE));
                recordDef(ctx, falseBlock.id, resVar, fVal);
                falseBlock.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                ctx.expressionEnd = mergeBlock;
                return readVar(ctx, mergeBlock, resVar, IrType.BOOL, be.line());
            }
            if ("||".equals(op) || "или".equals(op)) {
                Mir.Value left = lowerExpr(ctx, current, be.left());
                current = latestOpenBlock(ctx, current);
                Mir.Block trueBlock = ctx.newBlock("or.true");
                Mir.Block rhsBlock = ctx.newBlock("or.rhs");
                Mir.Block mergeBlock = ctx.newBlock("or.merge");
                current.terminator = new Mir.BranchTerm(be.line(), left, trueBlock.id, rhsBlock.id);

                LocalKey resVar = new LocalKey("$or_" + mergeBlock.id);
                Mir.Value tVal = ctx.newValue(IrType.BOOL, "$true");
                trueBlock.instructions.add(new Mir.ConstInstr(be.line(), tVal, Boolean.TRUE));
                recordDef(ctx, trueBlock.id, resVar, tVal);
                trueBlock.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                Mir.Value right = lowerExpr(ctx, rhsBlock, be.right());
                Mir.Block rhsEnd = latestOpenBlock(ctx, rhsBlock);
                recordDef(ctx, rhsEnd.id, resVar, right);
                rhsEnd.terminator = new Mir.JumpTerm(be.line(), mergeBlock.id);

                ctx.expressionEnd = mergeBlock;
                return readVar(ctx, mergeBlock, resVar, IrType.BOOL, be.line());
            }

            Mir.Value l = lowerExpr(ctx, current, be.left());
            current = latestOpenBlock(ctx, current);
            Mir.Value r = lowerExpr(ctx, current, be.right());
            current = latestOpenBlock(ctx, current);
            if (be.type().kind() == IrType.Kind.STRING && "+".equals(op)) {
                Mir.Value res = ctx.newValue(IrType.STRING, "$str_cat");
                current.instructions.add(new Mir.ConcatInstr(be.line(), res, List.of(l, r), true));
                return res;
            }
            Mir.Value res = ctx.newValue(be.type(), "$bin");
            current.instructions.add(new Mir.BinaryInstr(be.line(), res, op, l, r));
            return res;
        }
        if (expr instanceof Hir.CallExpr ce) {
            Ast.Call syn = ce.syntax();
            if (syn != null && syn.builtinReadLine) {
                Mir.Value res = ctx.newValue(ce.type(), "$readline");
                current.instructions.add(new Mir.CallInstr(ce.line(), res, "иркут/консоль/Консоль", "прочитать_строку", null, List.of(), false, null, null, null, syn));
                return res;
            }
            if (syn != null && syn.builtinNumericCast != null) {
                Mir.Value arg = lowerExpr(ctx, current, ce.arguments().getFirst());
                current = latestOpenBlock(ctx, current);
                Mir.Value res = ctx.newValue(ce.type(), "$num_cast");
                current.instructions.add(new Mir.ConvertInstr(ce.line(), res, arg, ce.type(), true));
                return res;
            }
            if (syn != null && syn.builtinCheckNotNull) {
                Mir.Value arg = lowerExpr(ctx, current, ce.arguments().getFirst());
                current = latestOpenBlock(ctx, current);
                Mir.Value res = ctx.newValue(ce.type(), "$nonnull");
                current.instructions.add(new Mir.CheckNotNullInstr(ce.line(), res, arg));
                return res;
            }
            List<Mir.Value> args = new ArrayList<>(ce.arguments().size());
            if (ce.plan() != null && ce.target() != null && ce.plan().supplied().size() == ce.arguments().size()) {
                for (int i = 0; i < ce.arguments().size(); i++) {
                    Mir.Value av = lowerExpr(ctx, current, ce.arguments().get(i));
                    current = latestOpenBlock(ctx, current);
                    int paramIdx = ce.plan().supplied().get(i).parameterIndex();
                    IrType pType = IrType.fromSemantic(ce.target().parameters.get(paramIdx), null);
                    av = emitConvertIfNeeded(ctx, current, av, pType, ce.line());
                    args.add(av);
                }
            } else {
                for (Hir.Expr a : ce.arguments()) {
                    args.add(lowerExpr(ctx, current, a));
                    current = latestOpenBlock(ctx, current);
                }
            }
            Mir.Value calleeVal = null;
            if (syn != null && syn.callee != null) {
                IrType cType = IrType.fromSemantic(syn.callee.type, syn.callee.className);
                boolean isMutCap = syn.callee.mutableCapture || ctx.mutableCaptureVars.containsKey(ctx.local(syn.callee));
                if (isMutCap) {
                    String cellDesc = mutableCellArrayDescriptor(cType);
                    Mir.Value cell = readVar(ctx, current, ctx.local(syn.callee), IrType.ofObject(cellDesc, false), ce.line());
                    Mir.Value zero = ctx.newValue(IrType.INT, "$zero");
                    current.instructions.add(new Mir.ConstInstr(ce.line(), zero, 0));
                    calleeVal = ctx.newValue(cType, syn.callee.name);
                    current.instructions.add(new Mir.ArrayLoadInstr(ce.line(), calleeVal, cell, zero, null, null));
                } else {
                    calleeVal = readVar(ctx, current, ctx.local(syn.callee), cType, ce.line());
                }
            }
            Mir.Value res = ce.type().kind() == IrType.Kind.VOID ? null : ctx.newValue(ce.type(), "$call");
            current.instructions.add(new Mir.CallInstr(ce.line(), res, "<module>", ce.calleeName(), calleeVal, args, calleeVal != null, ce.target(), ce.plan(), null, syn));
            return res;
        }
        if (expr instanceof Hir.MethodCallExpr mc) {
            Ast.MethodCall syn = mc.syntax();
            boolean isStatic = (mc.target() != null && mc.target().staticMember) || (mc.javaMethod() != null && mc.javaMethod().isStatic());
            Mir.Value recv = isStatic ? null : lowerExpr(ctx, current, mc.receiver());
            current = latestOpenBlock(ctx, current);
            if (mc.indexSyntax() && mc.arguments().size() == 1 && (syn == null || syn.javaArrayComponent != null)) {
                Mir.Value idx = lowerExpr(ctx, current, mc.arguments().getFirst());
                current = latestOpenBlock(ctx, current);
                Mir.Value res = ctx.newValue(mc.type(), "$idx");
                current.instructions.add(new Mir.ArrayLoadInstr(mc.line(), res, recv, idx, syn != null ? syn.javaArrayComponent : null, null));
                return res;
            }
            if (mc.safe() && recv != null) {
                Mir.Block nonNullBlock = ctx.newBlock("safe.call.ok");
                Mir.Block nullBlock = ctx.newBlock("safe.call.null");
                Mir.Block mergeBlock = ctx.newBlock("safe.call.merge");
                LocalKey resVar = new LocalKey("$safe_call_" + mergeBlock.id);

                Mir.Value nullVal = ctx.newValue(IrType.NULL, "$null");
                current.instructions.add(new Mir.ConstInstr(mc.line(), nullVal, null));
                Mir.Value cond = ctx.newValue(IrType.BOOL, "$nonnull");
                current.instructions.add(new Mir.BinaryInstr(mc.line(), cond, "!==", recv, nullVal));
                current.terminator = new Mir.BranchTerm(mc.line(), cond, nonNullBlock.id, nullBlock.id);

                Mir.Block callBlk = nonNullBlock;
                List<Mir.Value> args = new ArrayList<>(mc.arguments().size());
                for (Hir.Expr a : mc.arguments()) {
                    args.add(lowerExpr(ctx, callBlk, a));
                    callBlk = latestOpenBlock(ctx, callBlk);
                }
                String owner = mc.javaMethod() != null ? mc.javaMethod().owner()
                    : (mc.target() != null ? mc.target().ownerClass : (recv.type().className() != null ? recv.type().className() : ""));
                IrType rawRetType = mc.javaMethod() != null
                    ? IrType.fromJavaType(mc.javaMethod().result())
                    : (mc.target() != null ? IrType.fromSemantic(mc.target().returnType, mc.target().returnClass) : mc.type());
                Mir.Value callRes = mc.type().kind() == IrType.Kind.VOID ? null : ctx.newValue(rawRetType, "$mcall");
                callBlk.instructions.add(new Mir.CallInstr(mc.line(), callRes, owner, mc.methodName(), recv, args, true,
                    mc.target(), syn != null ? syn.invocation : null, mc.javaMethod(), null, syn));
                if (callRes != null) {
                    Mir.Value boxed = emitConvertIfNeeded(ctx, callBlk, callRes, mc.type(), mc.line());
                    recordDef(ctx, callBlk.id, resVar, boxed);
                }
                callBlk.terminator = new Mir.JumpTerm(mc.line(), mergeBlock.id);

                if (mc.type().kind() != IrType.Kind.VOID) {
                    Mir.Value absent = ctx.newValue(mc.type(), "$absent");
                    nullBlock.instructions.add(new Mir.ConstInstr(mc.line(), absent, null));
                    recordDef(ctx, nullBlock.id, resVar, absent);
                }
                nullBlock.terminator = new Mir.JumpTerm(mc.line(), mergeBlock.id);

                ctx.expressionEnd = mergeBlock;
                return mc.type().kind() == IrType.Kind.VOID ? null : readVar(ctx, mergeBlock, resVar, mc.type(), mc.line());
            }
            List<Mir.Value> args = new ArrayList<>(mc.arguments().size());
            if (syn != null && syn.invocation != null && mc.target() != null && syn.invocation.supplied().size() == mc.arguments().size()) {
                for (int i = 0; i < mc.arguments().size(); i++) {
                    Mir.Value av = lowerExpr(ctx, current, mc.arguments().get(i));
                    current = latestOpenBlock(ctx, current);
                    int paramIdx = syn.invocation.supplied().get(i).parameterIndex();
                    IrType pType = IrType.fromSemantic(mc.target().parameters.get(paramIdx), null);
                    av = emitConvertIfNeeded(ctx, current, av, pType, mc.line());
                    args.add(av);
                }
            } else {
                for (Hir.Expr a : mc.arguments()) {
                    args.add(lowerExpr(ctx, current, a));
                    current = latestOpenBlock(ctx, current);
                }
            }
            String owner = mc.javaMethod() != null ? mc.javaMethod().owner()
                : (mc.target() != null ? mc.target().ownerClass : (recv != null ? recv.type().className() : ""));
            Mir.Value res = mc.type().kind() == IrType.Kind.VOID ? null : ctx.newValue(mc.type(), "$mcall");
            current.instructions.add(new Mir.CallInstr(mc.line(), res, owner, mc.methodName(), recv, args, !isStatic,
                mc.target(), syn != null ? syn.invocation : null, mc.javaMethod(), null, syn));
            return res;
        }
        if (expr instanceof Hir.NewObjExpr no) {
            Ast.NewObject syn = no.syntax();
            if (syn != null && (syn.javaArrayComponent != null || syn.irkutArrayElementClass != null)) {
                Mir.Value len = lowerExpr(ctx, current, no.arguments().getFirst());
                current = latestOpenBlock(ctx, current);
                Mir.Value res = ctx.newValue(no.type(), "$newarr");
                current.instructions.add(new Mir.NewArrayInstr(no.line(), res, no.className(), len, null, syn));
                return res;
            }
            List<Mir.Value> args = new ArrayList<>(no.arguments().size());
            if (syn != null && syn.invocation != null && syn.target != null && syn.invocation.supplied().size() == no.arguments().size()) {
                for (int i = 0; i < no.arguments().size(); i++) {
                    Mir.Value av = lowerExpr(ctx, current, no.arguments().get(i));
                    current = latestOpenBlock(ctx, current);
                    int paramIdx = syn.invocation.supplied().get(i).parameterIndex();
                    IrType pType = IrType.fromSemantic(syn.target.parameters.get(paramIdx), null);
                    av = emitConvertIfNeeded(ctx, current, av, pType, no.line());
                    args.add(av);
                }
            } else {
                for (Hir.Expr a : no.arguments()) {
                    args.add(lowerExpr(ctx, current, a));
                    current = latestOpenBlock(ctx, current);
                }
            }
            Mir.Value res = ctx.newValue(no.type(), "$new");
            current.instructions.add(new Mir.NewObjectInstr(no.line(), res, no.className(), args, syn));
            return res;
        }
        if (expr instanceof Hir.ListExpr le) {
            Mir.Value len = ctx.newValue(IrType.INT, "$len");
            current.instructions.add(new Mir.ConstInstr(le.line(), len, le.elements().size()));
            Mir.Value arr = ctx.newValue(le.type(), "$list");
            current.instructions.add(new Mir.NewArrayInstr(le.line(), arr, "java.lang.Object", len, le.syntax(), null));
            for (int i = 0; i < le.elements().size(); i++) {
                Mir.Value idx = ctx.newValue(IrType.INT, "$i");
                current.instructions.add(new Mir.ConstInstr(le.line(), idx, i));
                Mir.Value elem = lowerExpr(ctx, current, le.elements().get(i));
                current = latestOpenBlock(ctx, current);
                String signature = le.syntax() != null ? le.syntax().genericType : null;
                int kind = PrimitiveCollectionTypes.kind(signature, "Список", true);
                if (kind == 0) kind = PrimitiveCollectionTypes.kind(signature, "Массив", true);
                if (kind != 0 && elem.type().isPrimitive())
                    elem = emitConvertIfNeeded(ctx, current, elem, PrimitiveCollectionTypes.type(kind), le.line());
                current.instructions.add(new Mir.ArrayStoreInstr(le.line(), arr, idx, elem, null, signature));
            }
            return arr;
        }
        if (expr instanceof Hir.InterpolatedExpr ie) {
            List<Mir.Value> parts = new ArrayList<>(ie.parts().size());
            for (Hir.Expr p : ie.parts()) {
                parts.add(lowerExpr(ctx, current, p));
                current = latestOpenBlock(ctx, current);
            }
            Mir.Value res = ctx.newValue(IrType.STRING, "$concat");
            current.instructions.add(new Mir.ConcatInstr(ie.line(), res, parts, false));
            return res;
        }
        if (expr instanceof Hir.CastExpr ce) {
            Mir.Value src = lowerExpr(ctx, current, ce.value());
            current = latestOpenBlock(ctx, current);
            Ast.TypeCast syn = ce.syntax();
            String jvmInt = syn != null ? syn.jvmInternal : ce.targetType().replace('.', '/');
            Mir.Value res = ctx.newValue(ce.type(), "$cast");
            current.instructions.add(new Mir.CastInstr(ce.line(), res, src, ce.targetType(), jvmInt, ce.safe()));
            return res;
        }
        if (expr instanceof Hir.TypeCheckExpr tc) {
            Mir.Value src = lowerExpr(ctx, current, tc.value());
            current = latestOpenBlock(ctx, current);
            Ast.TypeTest syn = tc.syntax();
            String jvmInt = syn != null ? syn.jvmInternal : tc.targetType().replace('.', '/');
            Mir.Value res = ctx.newValue(IrType.BOOL, "$is");
            current.instructions.add(new Mir.InstanceOfInstr(tc.line(), res, src, tc.targetType(), jvmInt));
            return res;
        }
        if (expr instanceof Hir.WhenExpr we) {
            Mir.Value subj = we.subject() != null ? lowerExpr(ctx, current, we.subject()) : null;
            current = latestOpenBlock(ctx, current);
            Mir.Block endBlock = ctx.newBlock("when.expr.end");
            LocalKey resVar = new LocalKey("$when_res_" + endBlock.id);

            if (canBuildSwitch(subj, we.arms())) {
                Mir.Block unexhaustiveBlock = ctx.newBlock("when.expr.unexhaustive");
                int defaultTarget = unexhaustiveBlock.id;
                List<Mir.Block> armBlocks = new ArrayList<>();
                boolean hasElse = false;
                for (Hir.WhenArm arm : we.arms()) {
                    Mir.Block armBlock = ctx.newBlock(arm.isElse() ? "when.else" : "when.case");
                    armBlocks.add(armBlock);
                    if (arm.isElse()) { defaultTarget = armBlock.id; hasElse = true; }
                }
                buildSwitch(ctx, current, subj, we.arms(), armBlocks, defaultTarget, we.line());

                for (int i = 0; i < we.arms().size(); i++) {
                    Hir.WhenArm arm = we.arms().get(i);
                    Mir.Block armEnd = lowerStatements(ctx, armBlocks.get(i), arm.body());
                    if (arm.resultExpr() != null && armEnd.terminator == null) {
                        Mir.Value armVal = lowerExpr(ctx, armEnd, arm.resultExpr());
                        armEnd = latestOpenBlock(ctx, armEnd);
                        Mir.Value conv = emitConvertIfNeeded(ctx, armEnd, armVal, we.type(), arm.line());
                        recordDef(ctx, armEnd.id, resVar, conv);
                    }
                    if (armEnd.terminator == null) {
                        armEnd.terminator = new Mir.JumpTerm(we.line(), endBlock.id);
                    }
                }
                if (!hasElse) {
                    Mir.Value exc = ctx.newValue(IrType.ofObject("java.lang.IncompatibleClassChangeError", false), "$err");
                    unexhaustiveBlock.instructions.add(new Mir.NewObjectInstr(we.line(), exc, "java.lang.IncompatibleClassChangeError", List.of(), null));
                    unexhaustiveBlock.terminator = new Mir.ThrowTerm(we.line(), exc);
                }
                ctx.expressionEnd = endBlock;
                return readVar(ctx, endBlock, resVar, we.type(), we.line());
            }

            Mir.Block checkBlock = current;
            boolean hasElse = false;
            for (Hir.WhenArm arm : we.arms()) {
                Mir.Block armBody = ctx.newBlock(arm.isElse() ? "when.expr.else" : "when.expr.arm");
                if (arm.isElse()) {
                    hasElse = true;
                    checkBlock.terminator = new Mir.JumpTerm(arm.line(), armBody.id);
                    Mir.Block armEnd = lowerStatements(ctx, armBody, arm.body());
                    if (arm.resultExpr() != null && armEnd.terminator == null) {
                        Mir.Value armVal = lowerExpr(ctx, armEnd, arm.resultExpr());
                        armEnd = latestOpenBlock(ctx, armEnd);
                        Mir.Value conv = emitConvertIfNeeded(ctx, armEnd, armVal, we.type(), arm.line());
                        recordDef(ctx, armEnd.id, resVar, conv);
                    }
                    if (armEnd.terminator == null) armEnd.terminator = new Mir.JumpTerm(arm.line(), endBlock.id);
                    checkBlock = null;
                    break;
                }
                Mir.Block nextCheck = ctx.newBlock("when.expr.next");
                lowerWhenTests(ctx, checkBlock, subj, arm, armBody, nextCheck);
                Mir.Block armEnd = lowerStatements(ctx, armBody, arm.body());
                if (arm.resultExpr() != null && armEnd.terminator == null) {
                    Mir.Value armVal = lowerExpr(ctx, armEnd, arm.resultExpr());
                    armEnd = latestOpenBlock(ctx, armEnd);
                    Mir.Value conv = emitConvertIfNeeded(ctx, armEnd, armVal, we.type(), arm.line());
                    recordDef(ctx, armEnd.id, resVar, conv);
                }
                if (armEnd.terminator == null) armEnd.terminator = new Mir.JumpTerm(arm.line(), endBlock.id);
                checkBlock = nextCheck;
            }
            if (!hasElse && checkBlock != null && checkBlock.terminator == null) {
                Mir.Value exc = ctx.newValue(IrType.ofObject("java.lang.IncompatibleClassChangeError", false), "$err");
                checkBlock.instructions.add(new Mir.NewObjectInstr(we.line(), exc, "java.lang.IncompatibleClassChangeError", List.of(), null));
                checkBlock.terminator = new Mir.ThrowTerm(we.line(), exc);
            }
            ctx.expressionEnd = endBlock;
            return readVar(ctx, endBlock, resVar, we.type(), we.line());
        }
        if (expr instanceof Hir.LambdaExpr le) {
            Ast.Lambda syn = le.syntax();
            List<Mir.Value> capVals = new ArrayList<>();
            if (syn != null) {
                for (var cap : syn.captures) {
                    IrType capType = cap.mutableCapture
                        ? IrType.ofObject(mutableCellArrayDescriptor(IrType.fromSemantic(cap.type, cap.className)), false)
                        : IrType.fromSemantic(cap.type, cap.className);
                    capVals.add(readVar(ctx, current, ctx.local(cap), capType, le.line()));
                }
            }
            Mir.Value res = ctx.newValue(le.type(), "$lambda");
            current.instructions.add(new Mir.LambdaInstr(le.line(), res, syn, capVals));
            return res;
        }
        if (expr instanceof Hir.MethodRefExpr mr) {
            Ast.MethodRef syn = mr.syntax();
            if (mr.receiver() != null) {
                Mir.Value boundRecv = lowerExpr(ctx, current, mr.receiver());
                current = latestOpenBlock(ctx, current);
                if (syn != null && syn.boundReceiverTemp != null) {
                    recordDef(ctx, current.id, ctx.local(syn.boundReceiverTemp), boundRecv);
                }
            }
            Ast.Lambda desugared = syn != null ? syn.desugared : null;
            List<Mir.Value> capVals = new ArrayList<>();
            if (desugared != null) {
                for (var cap : desugared.captures) {
                    IrType capType = cap.mutableCapture
                        ? IrType.ofObject(mutableCellArrayDescriptor(IrType.fromSemantic(cap.type, cap.className)), false)
                        : IrType.fromSemantic(cap.type, cap.className);
                    capVals.add(readVar(ctx, current, ctx.local(cap), capType, mr.line()));
                }
            }
            Mir.Value res = ctx.newValue(mr.type(), "$mref");
            current.instructions.add(new Mir.LambdaInstr(mr.line(), res, desugared, capVals));
            return res;
        }
        if (expr instanceof Hir.ClassConstExpr cc) {
            Mir.Value res = ctx.newValue(cc.type(), "$class");
            Ast.ClassLiteral syn = cc.syntax();
            String target = syn != null && syn.primitiveOwner != null ? syn.primitiveOwner
                : (syn != null && syn.jvmInternal != null ? syn.jvmInternal : cc.targetType());
            current.instructions.add(new Mir.ConstInstr(cc.line(), res, new Mir.ClassConstant(target,syn!=null && syn.primitiveOwner!=null)));
            return res;
        }
        if (expr instanceof Hir.AnonymousClassExpr ac) {
            Ast.AnonymousClass syn = ac.syntax();
            List<Mir.Value> superArgs = new ArrayList<>(ac.superArguments().size());
            for (Hir.Expr a : ac.superArguments()) {
                superArgs.add(lowerExpr(ctx, current, a));
                current = latestOpenBlock(ctx, current);
            }
            List<Mir.Value> capVals = new ArrayList<>();
            if (syn != null) {
                for (var cap : syn.captures) {
                    IrType capType = cap.mutableCapture
                        ? IrType.ofObject(mutableCellArrayDescriptor(IrType.fromSemantic(cap.type, cap.className)), false)
                        : IrType.fromSemantic(cap.type, cap.className);
                    capVals.add(readVar(ctx, current, ctx.local(cap), capType, ac.line()));
                }
            }
            Mir.Value res = ctx.newValue(ac.type(), "$anon");
            current.instructions.add(new Mir.AnonymousClassInstr(ac.line(), res, syn, superArgs, capVals));
            return res;
        }
        throw new IllegalStateException("Неподдерживаемое выражение HIR при понижении в MIR: " + expr.getClass().getName());
    }
}
