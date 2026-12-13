package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GenericClassScalarization {
    private GenericClassScalarization() {}
    record Model(Hir.ClassDecl declaration, List<SemanticAnalyzer.FieldSymbol> fields,
                         List<Integer> parameterForField, Map<SemanticAnalyzer.FunctionSymbol,Integer> projections) {}
    private record Shape(Model model, List<IrType> types) {}
    private record Allocation(Shape shape, List<Mir.Value> fields) {}

    public static void run(Mir.Module module, Hir.Module hir) { run(module, hir, true); }

    public static void run(Mir.Module module, Hir.Module hir, boolean interprocedural) {
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null)
            functions.put(fn.hirSource.symbol(), fn);
        var models = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Model>();
        for (var cls : hir.classes()) {
            var model = inspect(cls, functions);
            if (model != null) models.put(cls.symbol().constructors.getFirst(), model);
        }
        if (models.isEmpty()) return;
        for (var fn : module.functions()) scalarize(fn, models, interprocedural && fn.ownerClass == null ? functions : Map.of());
    }

    public static void runNested(Mir.Module module, Hir.Module hir) { runNested(module, hir, false); }

    public static Set<Mir.Function> runNested(Mir.Module module, Hir.Module hir, boolean mutableProvenance) {
        return runNested(module, hir, mutableProvenance, false);
    }

    public static Set<Mir.Function> runNested(Mir.Module module, Hir.Module hir, boolean mutableProvenance, boolean nominal) {
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null)
            functions.put(fn.hirSource.symbol(), fn);
        var models = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Model>();
        for (var cls : hir.classes()) {
            var model = inspect(cls, functions, false, nominal);
            if (model != null) models.put(cls.symbol().constructors.getFirst(), model);
        }
        if (models.isEmpty()) return Set.of();
        var rewritten = java.util.Collections.newSetFromMap(new IdentityHashMap<Mir.Function, Boolean>());
        var provenance = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Model>(models);
        if (mutableProvenance) for (var cls : hir.classes()) {
            var model = inspect(cls, functions, true);
            if (model != null && model.fields().stream().anyMatch(f -> f.mutable)
                    && cls.symbol().bridges.isEmpty() && cls.symbol().lambdas.isEmpty())
                provenance.put(cls.symbol().constructors.getFirst(), model);
        }
        for (var fn : module.functions()) {
            if (!fn.exceptionEdges.isEmpty()) continue;
            if (fn.blocks.stream().flatMap(b -> b.instructions.stream()).noneMatch(ins ->
                ins instanceof Mir.NewObjectInstr obj && obj.rawNewObj() != null
                && models.containsKey(obj.rawNewObj().target)
                && (nominal && nominal(models.get(obj.rawNewObj().target))
                    || obj.rawNewObj().genericType != null && GenericTypes.parse(obj.rawNewObj().genericType).args().stream().anyMatch(a -> !a.args().isEmpty() || nominal && primitive(a) == null)))) continue;
            for (int round = 0; round < 8; round++) {
                if (!scalarize(fn, models, Map.of(), true, provenance)) break;
                rewritten.add(fn);
            }
        }
        return rewritten;
    }

    static Model inspect(Hir.ClassDecl cls, Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions) {
        return inspect(cls, functions, false);
    }

    static Model inspect(Hir.ClassDecl cls, Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions, boolean allowMutable) {
        return inspect(cls, functions, allowMutable, false);
    }

    private static boolean nominal(Model model) {
        return model.declaration.symbol().syntax.valueType || model.declaration.symbol().syntax.denseType;
    }

    static Model inspect(Hir.ClassDecl cls, Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions, boolean allowMutable, boolean allowNominal) {
        var syntax = cls.symbol().syntax;
        boolean nominal = allowNominal && (syntax.valueType || syntax.denseType);
        if (!cls.isFinal() || cls.isInterface() || cls.isAbstract() || cls.isEnum() || (!nominal && (syntax.valueType || syntax.denseType))
                || syntax.anonymousType || syntax.enclosingName != null || !syntax.nestedTypes.isEmpty()
                || !syntax.annotations.isEmpty() || (cls.typeParameters().isEmpty() && !nominal) || !syntax.typeBounds.isEmpty()
                || !"java/lang/Object".equals(cls.superInternalName()) || !cls.interfaceInternalNames().isEmpty()
                || cls.symbol().constructors.size() != 1 || cls.fields().isEmpty() || cls.fields().size() > 16
                || cls.methods().stream().anyMatch(m -> m.name().equals("<clinit>") || m.name().equals("finalize"))) return null;
        var fields = cls.fields().stream().map(Hir.FieldDecl::symbol).toList();
        for (var field : fields) if ((!allowMutable && field.mutable) || field.staticMember || field.syntax.computed() || field.syntax.init != null
                || !field.syntax.annotations.isEmpty() || (!cls.typeParameters().contains(field.syntax.declaredType)
                && !IrType.fromSemantic(field.type, field.className).isPrimitive()
                && !(nominal && syntax.denseType && field.syntax.denseComponent && field.type == SemanticAnalyzer.Type.OBJECT
                    && field.className != null))) return null;
        var ctor = cls.symbol().constructors.getFirst();
        if (ctor.hasDefaults() || !ctor.syntax.typeParameters.isEmpty() || ctor.syntax.nativeSpec != null
                || !ctor.syntax.annotations.isEmpty()) return null;
        var fn = functions.get(ctor);
        if (!straightLine(fn) || !fn.isConstructor || fn.parameters.size() != ctor.parameters.size() + 1
                || !(fn.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret) || ret.value() != null) return null;
        var assignments = new HashMap<SemanticAnalyzer.FieldSymbol,Integer>();
        var receiver = fn.parameters.getFirst();
        boolean initialized = false;
        for (var ins : body(fn)) {
            if (!initialized && ins instanceof Mir.ConstructorInitInstr ci && ci.receiver().equals(receiver)
                    && ci.owner().equals("java/lang/Object") && ci.arguments().isEmpty() && ci.target() == null
                    && !ci.enumPrefix() && !ci.enumSuper()) { initialized = true; continue; }
            if (!initialized || !(ins instanceof Mir.FieldStoreInstr store) || store.isStatic()
                    || !receiver.equals(store.receiver()) || store.javaField() != null || !fields.contains(store.fieldSymbol())) return null;
            int parameter = fn.parameters.indexOf(store.value()) - 1;
            if (parameter < 0 || assignments.putIfAbsent(store.fieldSymbol(), parameter) != null) return null;
        }
        if (!initialized || assignments.size() != fields.size()) return null;
        var projections = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Integer>();
        for (var method : cls.methods()) {
            var symbol = method.symbol();
            if (symbol == null || symbol.hasDefaults() || !symbol.syntax.typeParameters.isEmpty()
                    || symbol.syntax.nativeSpec != null || !symbol.syntax.annotations.isEmpty()) continue;
            var target = functions.get(symbol);
            if (!straightLine(target) || target.isStatic || target.isConstructor || target.parameters.size() != 1) continue;
            var body = body(target);
            if (body.size() != 1 || !(body.getFirst() instanceof Mir.FieldLoadInstr load) || load.isStatic()
                    || !target.parameters.getFirst().equals(load.receiver()) || load.javaField() != null
                    || !(target.blocks.getFirst().terminator instanceof Mir.ReturnTerm r) || !load.result().equals(r.value())) continue;
            int index = fields.indexOf(load.fieldSymbol());
            if (index >= 0) projections.put(symbol,index);
        }
        return new Model(cls,fields,fields.stream().map(assignments::get).toList(),Map.copyOf(projections));
    }

    public static void runMutable(Mir.Module module, Hir.Module hir) { runMutable(module, hir, false); }

    public static void runMutable(Mir.Module module, Hir.Module hir, boolean cfg) { runMutable(module, hir, cfg, false); }

    public static void runMutable(Mir.Module module, Hir.Module hir, boolean cfg, boolean liveness) { runMutable(module, hir, cfg, liveness, false); }

    public static void runMutable(Mir.Module module, Hir.Module hir, boolean cfg, boolean liveness, boolean ipa) {
        runMutable(module, hir, cfg, liveness, ipa, null);
    }

    public static void runMutable(Mir.Module module, Hir.Module hir, boolean cfg, boolean liveness, boolean ipa, Set<Mir.Function> selected) {
        if (selected != null && selected.isEmpty()) return;
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null)
            functions.put(fn.hirSource.symbol(), fn);
        var models = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Model>();
        var setters = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FieldSymbol>();
        for (var cls : hir.classes()) {
            var model = inspect(cls, functions, true);
            if (model == null || model.fields().stream().noneMatch(f -> f.mutable)
                    || !cls.symbol().bridges.isEmpty() || !cls.symbol().lambdas.isEmpty()) continue;
            models.put(cls.symbol().constructors.getFirst(), model);
            for (var method : cls.methods()) {
                var symbol = method.symbol();
                var field = simpleSetter(model, symbol, functions.get(symbol));
                if (field != null) setters.put(symbol, field);
            }
        }
        if (models.isEmpty()) return;
        for (var fn : module.functions()) {
            if ((selected != null && !selected.contains(fn)) || !fn.exceptionEdges.isEmpty()) continue;
            for (var block : fn.blocks) {
                var candidates = block.instructions.stream().filter(Mir.NewObjectInstr.class::isInstance)
                        .map(Mir.NewObjectInstr.class::cast).toList();
                for (var candidate : candidates) {
                    var helpers = ipa && fn.ownerClass == null ? functions : Map.<SemanticAnalyzer.FunctionSymbol, Mir.Function>of();
                    if (!cfg || !scalarizeMutableCfg(fn, block, candidate, models, setters, liveness, helpers))
                        scalarizeMutable(fn, block, candidate, models, setters, helpers);
                }
            }
        }
    }

    static SemanticAnalyzer.FieldSymbol simpleSetter(Model model, SemanticAnalyzer.FunctionSymbol symbol, Mir.Function fn) {
        if (symbol == null || symbol.hasDefaults() || !symbol.syntax.typeParameters.isEmpty()
                || symbol.syntax.nativeSpec != null || !symbol.syntax.annotations.isEmpty()) return null;
        if (!straightLine(fn) || fn.isStatic || fn.isConstructor || !fn.returnType.equals(IrType.VOID) || fn.parameters.size() != 2
                || !(fn.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret) || ret.value() != null) return null;
        var instructions = body(fn);
        if (instructions.size() == 1 && instructions.getFirst() instanceof Mir.FieldStoreInstr store
                && !store.isStatic() && store.javaField() == null && fn.parameters.getFirst().equals(store.receiver())
                && fn.parameters.get(1).equals(store.value()) && model.fields().contains(store.fieldSymbol())
                && store.fieldSymbol().mutable) return store.fieldSymbol();
        return null;
    }

    private static Mir.Value mutablePrimitive(Mir.Value value, IrType expected, Map<Integer, Mir.Instr> definitions) {
        if (value.type().equals(expected)) return value;
        if (definitions.get(value.id()) instanceof Mir.ConvertInstr box && !box.numericCast()
                && box.targetType().equals(IrType.OBJECT) && box.source().type().equals(expected)) return box.source();
        return null;
    }

    private static void scalarizeMutable(Mir.Function fn, Mir.Block block, Mir.NewObjectInstr candidate,
            Map<SemanticAnalyzer.FunctionSymbol, Model> models,
            Map<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FieldSymbol> setters,
            Map<SemanticAnalyzer.FunctionSymbol, Mir.Function> helpers) {
        if (candidate.rawNewObj() == null || !models.containsKey(candidate.rawNewObj().target)
                || !block.instructions.contains(candidate)) return;
        var definitions = new HashMap<Integer, Mir.Instr>();
        for (var b : fn.blocks) for (var ins : b.instructions) if (ins.result() != null) definitions.put(ins.result().id(), ins);
        var initial = allocation(candidate, models, definitions);
        if (initial == null) return;
        var shape = initial.shape();
        var refs = new HashSet<Integer>();
        var state = new ArrayList<>(initial.fields());
        var changes = new IdentityHashMap<Mir.Instr, Mir.Instr>();
        var expansions = new IdentityHashMap<Mir.Instr, List<Mir.Instr>>();
        var boxes = new HashSet<Integer>();
        changes.put(candidate, null);
        for (var arg : candidate.arguments()) {
            if (definitions.get(arg.id()) instanceof Mir.ConvertInstr box && !box.numericCast()
                    && box.targetType().equals(IrType.OBJECT) && box.source().type().isPrimitive()) boxes.add(arg.id());
        }
        int nextId = fn.nextValueId;
        int at = block.instructions.indexOf(candidate);
        refs.add(candidate.result().id());
        for (int i = at + 1; i < block.instructions.size(); i++) {
            var ins = block.instructions.get(i);
            var operands = IrVerifier.operandsOf(ins);
            if (operands.stream().noneMatch(v -> refs.contains(v.id()))) continue;
            if (operands.stream().filter(v -> refs.contains(v.id())).count() != 1) return;
            if (ins instanceof Mir.DebugBindInstr d) {
                changes.put(ins, new Mir.DebugBindInstr(d.line(), d.local(), null)); continue;
            }
            if (alias(ins)) {
                refs.add(ins.result().id()); changes.put(ins, null); continue;
            }
            if (ins instanceof Mir.CallInstr call && call.receiver() == null && !helpers.isEmpty()) {
                var recipe = new MutableRecipe(nextId, setters, helpers);
                var actual = new HashMap<Integer, Mir.Value>();
                for (var arg : call.arguments()) if (!refs.contains(arg.id())) actual.put(arg.id(), arg);
                var expanded = recipe.expand(call, shape, refs, actual, state, 0);
                if (expanded == null) return;
                if (call.result() != null) recipe.instructions.add(new Mir.CopyInstr(call.line(), call.result(), expanded.value()));
                nextId = recipe.nextId;
                expansions.put(ins, List.copyOf(recipe.instructions)); changes.put(ins, null); continue;
            }
            int index = -1;
            Mir.Value value = null;
            if (ins instanceof Mir.FieldStoreInstr store && !store.isStatic() && store.javaField() == null
                    && store.receiver() != null && refs.contains(store.receiver().id())) {
                index = shape.model().fields().indexOf(store.fieldSymbol()); value = store.value();
            } else if (ins instanceof Mir.CallInstr call && call.receiver() != null && refs.contains(call.receiver().id())
                    && call.result() == null && call.arguments().size() == 1 && call.javaMethod() == null
                    && call.irkutTarget() != null && call.invocationPlan() != null && !call.invocationPlan().hasOmissions()
                    && call.invocationPlan().argumentForParameter(0) == 0) {
                var field = setters.get(call.irkutTarget());
                if (field == null) return;
                index = shape.model().fields().indexOf(field); value = call.arguments().getFirst();
            }
            if (value != null) {
                if (index < 0 || !shape.model().fields().get(index).mutable) return;
                var primitive = mutablePrimitive(value, shape.types().get(index), definitions);
                if (primitive == null) return;
                if (!primitive.equals(value)) boxes.add(value.id());
                state.set(index, primitive); changes.put(ins, null); continue;
            }
            for (var operand : operands) if (refs.contains(operand.id())) { index = projection(ins, shape, operand.id()); break; }
            if (index < 0) return;
            changes.put(ins, new Mir.CopyInstr(ins.line(), ins.result(), state.get(index)));
        }
        for (var b : fn.blocks) {
            for (var phi : b.phis) if (phi.incomingByBlock().values().stream().anyMatch(v -> refs.contains(v.id()))) return;
            var term = terminalUse(b.terminator);
            if (term != null && refs.contains(term.id())) return;
            for (var ins : b.instructions) if (IrVerifier.operandsOf(ins).stream().anyMatch(v -> refs.contains(v.id()))
                    && (b != block || !changes.containsKey(ins))) return;
        }
        fn.nextValueId = nextId;
        var rewritten = new ArrayList<Mir.Instr>();
        for (var ins : block.instructions) {
            if (expansions.containsKey(ins)) { rewritten.addAll(expansions.get(ins)); continue; }
            var replacement = changes.containsKey(ins) ? changes.get(ins) : ins;
            if (replacement != null) rewritten.add(replacement);
        }
        block.instructions.clear(); block.instructions.addAll(rewritten);
        var counts = GenericClassStorage.useCounts(fn);
        for (var b : fn.blocks) b.instructions.removeIf(ins -> ins.result() != null && boxes.contains(ins.result().id())
                && counts.getOrDefault(ins.result().id(), 0) == 0);
    }

    private static boolean scalarizeMutableCfg(Mir.Function fn, Mir.Block block, Mir.NewObjectInstr candidate,
            Map<SemanticAnalyzer.FunctionSymbol, Model> models,
            Map<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FieldSymbol> setters, boolean liveness,
            Map<SemanticAnalyzer.FunctionSymbol, Mir.Function> helpers) {
        if (candidate.rawNewObj() == null || !models.containsKey(candidate.rawNewObj().target)
                || !block.instructions.contains(candidate)) return false;
        var definitions = new HashMap<Integer, Mir.Instr>();
        for (var b : fn.blocks) for (var ins : b.instructions) if (ins.result() != null) definitions.put(ins.result().id(), ins);
        var initial = allocation(candidate, models, definitions);
        if (initial == null) return false;
        var shape = initial.shape();
        if (block.allSuccessorIds().isEmpty()) return false;
        var refs = new HashSet<Integer>();
        refs.add(candidate.result().id());
        var referencePhis = new HashSet<Mir.Phi>();
        boolean changed;
        do {
            changed = false;
            for (var b : fn.blocks) {
                for (var ins : b.instructions)
                    if (alias(ins) && refs.contains(IrVerifier.operandsOf(ins).getFirst().id()))
                        changed |= refs.add(ins.result().id());
                if (liveness && b.id != block.id) for (var phi : b.phis)
                    if (phi.result().type().isReference() && !phi.incomingByBlock().isEmpty()
                            && phi.incomingByBlock().values().stream().allMatch(v -> refs.contains(v.id()) && v.type().equals(phi.result().type()))) {
                        referencePhis.add(phi);
                        changed |= refs.add(phi.result().id());
                    }
            }
        } while (changed);
        var region = new java.util.LinkedHashSet<Integer>();
        var queue = new ArrayDeque<Integer>();
        region.add(block.id);
        if (liveness) {
            for (var b : fn.blocks) {
                if (b.id == block.id) continue;
                if (b.phis.stream().anyMatch(referencePhis::contains)
                        || b.instructions.stream().anyMatch(ins -> IrVerifier.operandsOf(ins).stream()
                            .anyMatch(v -> v != null && refs.contains(v.id())))) queue.add(b.id);
            }
        } else queue.addAll(block.allSuccessorIds());
        while (!queue.isEmpty()) {
            int id = queue.removeFirst();
            if (id == block.id) {
                if (liveness) continue;
                return false;
            }
            if (id == fn.entryBlockId) return false;
            if (!region.add(id)) continue;
            if (region.size() > 128 || region.size() * shape.types().size() > 512) return false;
            var current = fn.blocks.get(id);
            if (liveness) {
                if (current.predecessors.isEmpty()) return false;
                queue.addAll(current.predecessors);
            } else queue.addAll(current.allSuccessorIds());
        }
        for (int id : region) if (id != block.id) {
            var predecessors = fn.blocks.get(id).predecessors;
            if (predecessors.isEmpty() || !region.containsAll(predecessors)) return false;
        }
        var changes = new IdentityHashMap<Mir.Instr, Mir.Instr>();
        var expansions = new IdentityHashMap<Mir.Instr, List<Mir.Instr>>();
        var boxes = new HashSet<Integer>();
        changes.put(candidate, null);
        for (var arg : candidate.arguments()) {
            if (definitions.get(arg.id()) instanceof Mir.ConvertInstr box && !box.numericCast()
                    && box.targetType().equals(IrType.OBJECT) && box.source().type().isPrimitive()) boxes.add(arg.id());
        }
        int nextId = fn.nextValueId;
        var inputs = new LinkedHashMap<Integer, List<Mir.Value>>();
        var outputs = new LinkedHashMap<Integer, List<Mir.Value>>();
        inputs.put(block.id, initial.fields());
        for (int id : region) if (id != block.id) {
            var fields = new ArrayList<Mir.Value>();
            for (var type : shape.types()) fields.add(new Mir.Value(nextId++, type, "$mutable_field"));
            inputs.put(id, fields);
        }
        boolean crossBlock = false;
        for (var b : fn.blocks) {
            for (var phi : b.phis) if (phi.incomingByBlock().values().stream().anyMatch(v -> refs.contains(v.id()))
                    && !referencePhis.contains(phi)) return false;
            var term = terminalUse(b.terminator);
            if (term != null && refs.contains(term.id())) return false;
            var state = region.contains(b.id) ? new ArrayList<>(inputs.get(b.id)) : null;
            boolean active = b.id != block.id;
            for (var ins : b.instructions) {
                if (ins == candidate) { active = true; continue; }
                var operands = IrVerifier.operandsOf(ins);
                long count = operands.stream().filter(v -> v != null && refs.contains(v.id())).count();
                if (count == 0) continue;
                if (!active || state == null || count != 1) return false;
                crossBlock |= b.id != block.id;
                if (ins instanceof Mir.DebugBindInstr d) {
                    changes.put(ins, new Mir.DebugBindInstr(d.line(), d.local(), null)); continue;
                }
                if (alias(ins)) {
                    changes.put(ins, null); continue;
                }
                if (ins instanceof Mir.CallInstr call && call.receiver() == null && !helpers.isEmpty()) {
                    var recipe = new MutableRecipe(nextId, setters, helpers);
                    var actual = new HashMap<Integer, Mir.Value>();
                    for (var arg : call.arguments()) if (!refs.contains(arg.id())) actual.put(arg.id(), arg);
                    var expanded = recipe.expand(call, shape, refs, actual, state, 0);
                    if (expanded == null) return false;
                    if (call.result() != null) recipe.instructions.add(new Mir.CopyInstr(call.line(), call.result(), expanded.value()));
                    nextId = recipe.nextId;
                    expansions.put(ins, List.copyOf(recipe.instructions)); changes.put(ins, null); continue;
                }
                int index = -1;
                Mir.Value value = null;
                if (ins instanceof Mir.FieldStoreInstr store && !store.isStatic() && store.javaField() == null
                        && store.receiver() != null && refs.contains(store.receiver().id())) {
                    index = shape.model().fields().indexOf(store.fieldSymbol()); value = store.value();
                } else if (ins instanceof Mir.CallInstr call && call.receiver() != null && refs.contains(call.receiver().id())
                        && call.result() == null && call.arguments().size() == 1 && call.javaMethod() == null
                        && call.irkutTarget() != null && call.invocationPlan() != null && !call.invocationPlan().hasOmissions()
                        && call.invocationPlan().argumentForParameter(0) == 0) {
                    var field = setters.get(call.irkutTarget());
                    if (field == null) return false;
                    index = shape.model().fields().indexOf(field); value = call.arguments().getFirst();
                }
                if (value != null) {
                    if (index < 0 || !shape.model().fields().get(index).mutable) return false;
                    var primitive = mutablePrimitive(value, shape.types().get(index), definitions);
                    if (primitive == null) return false;
                    if (!primitive.equals(value)) boxes.add(value.id());
                    state.set(index, primitive); changes.put(ins, null); continue;
                }
                for (var operand : operands) if (refs.contains(operand.id())) { index = projection(ins, shape, operand.id()); break; }
                if (index < 0) return false;
                changes.put(ins, new Mir.CopyInstr(ins.line(), ins.result(), state.get(index)));
            }
            if (state != null) outputs.put(b.id, state);
        }
        if (!crossBlock) return false;
        fn.nextValueId = nextId;
        for (int id : region) if (id != block.id) {
            var b = fn.blocks.get(id);
            for (int i = 0; i < shape.types().size(); i++) {
                var incoming = new LinkedHashMap<Integer, Mir.Value>();
                for (int pred : b.predecessors) incoming.put(pred, outputs.get(pred).get(i));
                b.phis.add(new Mir.Phi(inputs.get(id).get(i), "$mutable_field_" + i, incoming));
            }
        }
        for (var b : fn.blocks) {
            b.phis.removeIf(referencePhis::contains);
            var rewritten = new ArrayList<Mir.Instr>();
            for (var ins : b.instructions) {
                if (expansions.containsKey(ins)) { rewritten.addAll(expansions.get(ins)); continue; }
                var replacement = changes.containsKey(ins) ? changes.get(ins) : ins;
                if (replacement != null) rewritten.add(replacement);
            }
            b.instructions.clear(); b.instructions.addAll(rewritten);
        }
        var counts = GenericClassStorage.useCounts(fn);
        for (var b : fn.blocks) b.instructions.removeIf(ins -> ins.result() != null && boxes.contains(ins.result().id())
                && counts.getOrDefault(ins.result().id(), 0) == 0);
        return true;
    }

    private static boolean straightLine(Mir.Function fn) {
        return fn != null && fn.blocks.size() == 1 && fn.exceptionEdges.isEmpty() && fn.blocks.getFirst().phis.isEmpty();
    }
    private static List<Mir.Instr> body(Mir.Function fn) {
        return fn.blocks.getFirst().instructions.stream().filter(i -> !(i instanceof Mir.DebugBindInstr || i instanceof Mir.DebugScopeInstr)).toList();
    }
    static IrType primitive(GenericTypes.Reference ref) {
        if (ref == null || ref.nullable() || !ref.args().isEmpty()) return null;
        return switch (ref.name()) {
            case "логическое" -> IrType.BOOL; case "байт" -> IrType.BYTE; case "целое16" -> IrType.SHORT; case "символ" -> IrType.CHAR;
            case "целое32" -> IrType.INT; case "целое64" -> IrType.LONG; case "дробное32" -> IrType.FLOAT; case "дробное64" -> IrType.DOUBLE;
            default -> null;
        };
    }
    private static IrType substitute(String name, Map<String,IrType> bindings) {
        return name == null ? null : bindings.containsKey(name) ? bindings.get(name) : primitive(GenericTypes.parse(name));
    }
    private static Allocation allocation(Mir.NewObjectInstr ins, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                         Map<Integer,Mir.Instr> definitions) {
        return allocation(ins, models, definitions, false);
    }

    private static Mir.Value nestedArgument(Mir.Value value, GenericTypes.Reference ref,
            Map<Integer, Mir.Instr> definitions, Map<SemanticAnalyzer.FunctionSymbol, Model> models) {
        if (ref.nullable()) return null;
        if (definitions.get(value.id()) instanceof Mir.ConvertInstr cast && alias(cast)) value = cast.source();
        if (!value.type().isReference() || value.type().nullable() || value.type().equals(IrType.OBJECT)) return null;
        var original = value;
        for (int depth = 0; depth < 16; depth++) {
            var def = definitions.get(value.id());
            if (def instanceof Mir.CopyInstr copy && alias(copy)) { value = copy.source(); continue; }
            if (!(def instanceof Mir.NewObjectInstr obj) || obj.rawNewObj() == null) return null;
            var raw = obj.rawNewObj();
            if (raw.target == null || !models.containsKey(raw.target)) return null;
            var model = models.get(raw.target);
            if (ref.args().isEmpty()) {
                if (!nominal(model) || !ref.name().equals(model.declaration.name()) || !obj.className().equals(ref.name())) return null;
            } else if (raw.genericType == null || !GenericTypes.parse(raw.genericType).equals(ref)) return null;
            return original.type().equals(obj.result().type()) ? original : null;
        }
        return null;
    }

    private static Allocation allocation(Mir.NewObjectInstr ins, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                         Map<Integer,Mir.Instr> definitions, boolean nested) {
        return allocation(ins, models, definitions, nested, models);
    }

    private static Allocation allocation(Mir.NewObjectInstr ins, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                         Map<Integer,Mir.Instr> definitions, boolean nested,
                                         Map<SemanticAnalyzer.FunctionSymbol,Model> provenance) {
        var raw = ins.rawNewObj();
        if (raw == null || raw.target == null || raw.invocation == null || raw.invocation.hasOmissions()
                || !models.containsKey(raw.target)) return null;
        var model = models.get(raw.target);
        if (raw.genericType == null && !(nested && nominal(model))) return null;
        var ref = GenericTypes.parse(raw.genericType == null ? model.declaration.name() : raw.genericType);
        var params = model.declaration.typeParameters();
        if (ref.nullable() || ref.args().size() != params.size() || ins.arguments().size() != raw.target.parameters.size()) return null;
        var bindings = new HashMap<String,IrType>();
        for (int i=0;i<params.size();i++) {
            var type=primitive(ref.args().get(i));
            if(type==null) {
                var arg = ref.args().get(i);
                if (!nested || arg.nullable() || (arg.args().isEmpty() && provenance.values().stream().noneMatch(m -> nominal(m) && m.declaration.name().equals(arg.name())))) return null;
            }
            else bindings.put(params.get(i),type);
        }
        var arguments = new ArrayList<Mir.Value>();
        for (int i=0;i<raw.target.parameters.size();i++) {
            var parameter = raw.target.syntax.parameters.get(i);
            var expected = nominal(model) && parameter.symbol != null
                    ? IrType.fromSemantic(parameter.symbol.type, parameter.symbol.className)
                    : substitute(parameter.typeName, bindings);
            int at = raw.invocation.argumentForParameter(i);
            if (at < 0 || at >= ins.arguments().size()) return null;
            var value = ins.arguments().get(at);
            int binding = params.indexOf(raw.target.syntax.parameters.get(i).typeName);
            if (nested && binding >= 0 && primitive(ref.args().get(binding)) == null) {
                value = nestedArgument(value, ref.args().get(binding), definitions, provenance);
                if (value == null) return null;
                var previous = bindings.putIfAbsent(params.get(binding), value.type());
                if (previous != null && !previous.equals(value.type())) return null;
                arguments.add(value);
                continue;
            }
            if (expected == null) return null;
            if (!value.type().equals(expected)) {
                if (!(bindings.containsKey(raw.target.syntax.parameters.get(i).typeName) || nominal(model) && expected.isReference() && !expected.nullable())
                        || !(definitions.get(value.id()) instanceof Mir.ConvertInstr box) || box.numericCast()
                        || !box.targetType().equals(IrType.OBJECT) || !box.source().type().equals(expected)) return null;
                value = box.source();
            }
            arguments.add(value);
        }
        var values = new ArrayList<Mir.Value>();
        for (int i=0;i<model.fields.size();i++) {
            var value = arguments.get(model.parameterForField.get(i));
            var field = model.fields.get(i);
            var expected = nominal(model) ? IrType.fromSemantic(field.type, field.className)
                    : substitute(field.syntax.declaredType,bindings);
            if (!value.type().equals(expected)) return null;
            values.add(value);
        }
        return new Allocation(new Shape(model,values.stream().map(Mir.Value::type).toList()),List.copyOf(values));
    }

    private static boolean alias(Mir.Instr ins) {
        return ins instanceof Mir.CopyInstr copy && copy.result().type().isReference() && copy.result().type().equals(copy.source().type())
            || ins instanceof Mir.ConvertInstr cast && !cast.numericCast() && cast.source().type().isReference()
                && !cast.source().type().nullable() && cast.targetType().equals(IrType.OBJECT);
    }
    private static int projection(Mir.Instr ins, Shape shape, int receiver) {
        int field = -1;
        if (ins instanceof Mir.FieldLoadInstr load && !load.isStatic() && load.javaField() == null && load.receiver() != null
                && load.receiver().id() == receiver) field=shape.model.fields.indexOf(load.fieldSymbol());
        else if (ins instanceof Mir.CallInstr call && call.receiver() != null && call.receiver().id() == receiver
                && call.arguments().isEmpty() && call.javaMethod() == null && call.irkutTarget() != null
                && (call.invocationPlan() == null || !call.invocationPlan().hasOmissions()))
            field=shape.model.projections.getOrDefault(call.irkutTarget(),-1);
        return field >= 0 && ins.result() != null && ins.result().type().equals(shape.types.get(field)) ? field : -1;
    }
    private static Mir.Value terminalUse(Mir.Terminator term) {
        return switch (term) {
            case Mir.BranchTerm b -> b.condition(); case Mir.SwitchTerm s -> s.selector();
            case Mir.ReturnTerm r -> r.value(); case Mir.ThrowTerm t -> t.exception(); default -> null;
        };
    }

    private record MutableResult(Mir.Value value) {}
    private static final class MutableRecipe {
        int nextId, steps;
        final List<Mir.Instr> instructions = new ArrayList<>();
        final Set<Mir.Function> stack = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        final Map<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FieldSymbol> setters;
        final Map<SemanticAnalyzer.FunctionSymbol, Mir.Function> helpers;
        MutableRecipe(int nextId, Map<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FieldSymbol> setters,
                      Map<SemanticAnalyzer.FunctionSymbol, Mir.Function> helpers) {
            this.nextId = nextId; this.setters = setters; this.helpers = helpers;
        }
        MutableResult expand(Mir.CallInstr call, Shape shape, Set<Integer> aliases, Map<Integer, Mir.Value> actual,
                             List<Mir.Value> state, int depth) {
            var symbol = call.irkutTarget();
            if (depth > 4 || call.receiver() != null || call.isVirtual() || call.rawCall() == null || call.javaMethod() != null
                    || symbol == null || symbol.ownerClass != null || call.invocationPlan() == null || call.invocationPlan().hasOmissions()
                    || symbol.hasDefaults() || !symbol.syntax.typeParameters.isEmpty() || !symbol.syntax.annotations.isEmpty()
                    || symbol.syntax.nativeSpec != null) return null;
            var target = helpers.get(symbol);
            if (!straightLine(target) || !target.isStatic || target.ownerClass != null || target.isConstructor
                    || !target.name.equals(symbol.syntax.name) || target.parameters.size() != call.arguments().size()
                    || target.parameters.size() != symbol.syntax.parameters.size() || body(target).size() > 160
                    || !(call.result() == null ? target.returnType.equals(IrType.VOID)
                        : call.result().type().isPrimitive() && target.returnType.equals(call.result().type()))
                    || !stack.add(target)) return null;
            try {
                var mapped = new HashMap<Integer, Mir.Value>();
                var boxed = new HashMap<Integer, Mir.Value>();
                var refs = new HashSet<Integer>();
                var seen = new HashSet<Integer>();
                int aggregates = 0;
                for (int p = 0; p < target.parameters.size(); p++) {
                    int a = call.invocationPlan().argumentForParameter(p);
                    if (a < 0 || a >= call.arguments().size() || !seen.add(a)) return null;
                    var arg = call.arguments().get(a); var parameter = target.parameters.get(p);
                    if (aliases.contains(arg.id())) {
                        if (++aggregates != 1 || !matchesShape(call, p, shape, target)) return null;
                        refs.add(parameter.id());
                    } else {
                        var value = actual.get(arg.id());
                        if (value == null || !value.type().isPrimitive() || !value.type().equals(parameter.type())) return null;
                        mapped.put(parameter.id(), value);
                    }
                }
                if (aggregates != 1) return null;
                for (var ins : body(target)) {
                    if (++steps > 256 || instructions.size() >= 64) return null;
                    if (alias(ins) && refs.contains(IrVerifier.operandsOf(ins).getFirst().id())) { refs.add(ins.result().id()); continue; }
                    if (ins instanceof Mir.ConvertInstr box && !box.numericCast() && box.targetType().equals(IrType.OBJECT)
                            && box.source().type().isPrimitive() && mapped.containsKey(box.source().id())) {
                        boxed.put(box.result().id(), mapped.get(box.source().id())); continue;
                    }
                    int index = -1; Mir.Value write = null;
                    if (ins instanceof Mir.FieldStoreInstr store && !store.isStatic() && store.javaField() == null
                            && store.receiver() != null && refs.contains(store.receiver().id())) {
                        index = shape.model().fields().indexOf(store.fieldSymbol()); write = store.value();
                    } else if (ins instanceof Mir.CallInstr setter && setter.receiver() != null && refs.contains(setter.receiver().id())
                            && setter.result() == null && setter.arguments().size() == 1 && setter.javaMethod() == null
                            && setter.irkutTarget() != null && setter.invocationPlan() != null && !setter.invocationPlan().hasOmissions()
                            && setter.invocationPlan().argumentForParameter(0) == 0) {
                        var field = setters.get(setter.irkutTarget());
                        if (field == null) return null;
                        index = shape.model().fields().indexOf(field); write = setter.arguments().getFirst();
                    }
                    if (write != null) {
                        if (index < 0 || !shape.model().fields().get(index).mutable) return null;
                        var value = mapped.getOrDefault(write.id(), boxed.get(write.id()));
                        if (value == null || !value.type().equals(shape.types().get(index))) return null;
                        state.set(index, value); continue;
                    }
                    for (var operand : IrVerifier.operandsOf(ins)) if (refs.contains(operand.id())) {
                        index = projection(ins, shape, operand.id()); if (index >= 0) break;
                    }
                    if (index >= 0) { mapped.put(ins.result().id(), state.get(index)); continue; }
                    if (ins instanceof Mir.CallInstr nested) {
                        var result = expand(nested, shape, refs, mapped, state, depth + 1);
                        if (result == null) return null;
                        if (nested.result() != null) mapped.put(nested.result().id(), result.value());
                        continue;
                    }
                    if (!ScalarInstructionCloner.scalarInstruction(ins) || IrVerifier.operandsOf(ins).stream().anyMatch(v -> !mapped.containsKey(v.id()))) return null;
                    var result = new Mir.Value(nextId++, ins.result().type(), "$mutable_ipa");
                    instructions.add(ScalarInstructionCloner.remap(ins, result, mapped, call.line())); mapped.put(ins.result().id(), result);
                }
                if (!(target.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret)) return null;
                if (call.result() == null) return ret.value() == null ? new MutableResult(null) : null;
                var value = ret.value() == null ? null : mapped.get(ret.value().id());
                return value != null && value.type().equals(call.result().type()) ? new MutableResult(value) : null;
            } finally { stack.remove(target); }
        }
    }

    private record ConsumerPlan(int aggregateId, List<Mir.Value> fields, Map<Integer,Mir.Value> inputs,
                                List<Mir.Instr> instructions, Mir.Value result) {
        void emit(Mir.Function fn, Mir.CallInstr call, List<Mir.Value> actualFields, List<Mir.Instr> output) {
            var mapped=new HashMap<Integer,Mir.Value>();
            for(int i=0;i<fields.size();i++)mapped.put(fields.get(i).id(),actualFields.get(i));
            for(var entry:inputs.entrySet())mapped.put(entry.getValue().id(),call.arguments().get(entry.getKey()));
            for(var ins:instructions) {
                var value=new Mir.Value(fn.nextValueId++,ins.result().type(),"$ipa_scalar");
                output.add(ScalarInstructionCloner.remap(ins,value,mapped,call.line()));
                mapped.put(ins.result().id(),value);
            }
            output.add(new Mir.CopyInstr(call.line(),call.result(),mapped.get(result.id())));
        }
    }
    private static Mir.Function consumerTarget(Mir.CallInstr call, Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions) {
        if(call.receiver()!=null || call.isVirtual() || call.rawCall()==null || call.javaMethod()!=null
                || call.irkutTarget()==null || call.irkutTarget().ownerClass!=null || call.invocationPlan()==null
                || call.invocationPlan().hasOmissions() || call.result()==null || !call.result().type().isPrimitive())return null;
        var target=functions.get(call.irkutTarget());
        if(!straightLine(target)||!target.isStatic||target.ownerClass!=null||target.isConstructor
                ||!target.name.equals(call.irkutTarget().syntax.name)||!target.returnType.equals(call.result().type())
                ||target.parameters.size()!=call.arguments().size()||target.parameters.size()!=call.irkutTarget().syntax.parameters.size()
                ||!call.irkutTarget().syntax.typeParameters.isEmpty()||!call.irkutTarget().syntax.annotations.isEmpty()
                ||call.irkutTarget().syntax.nativeSpec!=null||call.irkutTarget().hasDefaults())return null;
        return target;
    }
    private static boolean matchesShape(Mir.CallInstr call,int formal,Shape shape,Mir.Function target) {
        var ref=GenericTypes.parse(call.irkutTarget().syntax.parameters.get(formal).typeName);
        var cls=shape.model.declaration;
        if(ref==null||ref.nullable()||!ref.shortName().equals(cls.name())||ref.args().size()!=cls.typeParameters().size())return false;
        var type=target.parameters.get(formal).type();
        if(!type.isReference()||type.nullable()||!(type.descriptor().equals("L"+cls.internalName()+";")||cls.name().equals(type.className())))return false;
        var bindings=new HashMap<String,IrType>();
        for(int i=0;i<ref.args().size();i++) {
            var primitive=primitive(ref.args().get(i));if(primitive==null)return false;
            bindings.put(cls.typeParameters().get(i),primitive);
        }
        for(int i=0;i<shape.model.fields.size();i++)if(!shape.types.get(i).equals(substitute(shape.model.fields.get(i).syntax.declaredType,bindings)))return false;
        return true;
    }
    private static final class Recipe {
        int nextId;
        final List<Mir.Instr> instructions=new ArrayList<>();
        final Set<Mir.Function> stack=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Mir.Value value(IrType type){return new Mir.Value(nextId++,type,"$ipa_recipe");}
        Mir.Value expand(Mir.CallInstr call,Shape shape,Set<Integer> aliases,Map<Integer,Mir.Value> actual,
                         List<Mir.Value> fields,Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions,int depth) {
            var target=consumerTarget(call,functions);
            if(target==null||depth>4||body(target).size()>160||!stack.add(target))return null;
            try {
                var mapped=new HashMap<Integer,Mir.Value>();var refs=new HashSet<Integer>();
                var seen=new HashSet<Integer>();int aggregates=0;
                for(int p=0;p<target.parameters.size();p++) {
                    int a=call.invocationPlan().argumentForParameter(p);
                    if(a<0||a>=call.arguments().size()||!seen.add(a))return null;
                    var arg=call.arguments().get(a);var parameter=target.parameters.get(p);
                    if(aliases.contains(arg.id())) {
                        if(++aggregates>1||!matchesShape(call,p,shape,target))return null;
                        refs.add(parameter.id());
                    } else {
                        var value=actual.get(arg.id());
                        if(value==null||!value.type().isPrimitive()||!value.type().equals(parameter.type()))return null;
                        mapped.put(parameter.id(),value);
                    }
                }
                if(aggregates!=1)return null;
                for(var ins:body(target)) {
                    if(instructions.size()>=64)return null;
                    if(alias(ins)&&refs.contains(IrVerifier.operandsOf(ins).getFirst().id())) {refs.add(ins.result().id());continue;}
                    int projected=-1;
                    for(var operand:IrVerifier.operandsOf(ins))if(refs.contains(operand.id())) {
                        projected=projection(ins,shape,operand.id());if(projected>=0)break;
                    }
                    if(projected>=0){mapped.put(ins.result().id(),fields.get(projected));continue;}
                    if(ins instanceof Mir.CallInstr nested) {
                        var result=expand(nested,shape,refs,mapped,fields,functions,depth+1);
                        if(result==null)return null;
                        mapped.put(nested.result().id(),result);continue;
                    }
                    if(!ScalarInstructionCloner.scalarInstruction(ins)||IrVerifier.operandsOf(ins).stream().anyMatch(v->!mapped.containsKey(v.id())))return null;
                    var result=value(ins.result().type());
                    instructions.add(ScalarInstructionCloner.remap(ins,result,mapped,call.line()));mapped.put(ins.result().id(),result);
                }
                if(!(target.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret)||ret.value()==null)return null;
                var result=mapped.get(ret.value().id());return result!=null&&result.type().equals(call.result().type())?result:null;
            } finally {stack.remove(target);}
        }
    }
    private static ConsumerPlan consumerPlan(Mir.CallInstr call,Shape shape,int aggregate,Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions) {
        if(call.arguments().stream().filter(v->v.id()==aggregate).count()!=1)return null;
        var recipe=new Recipe();var fields=shape.types.stream().map(recipe::value).toList();
        var actual=new HashMap<Integer,Mir.Value>();var inputs=new HashMap<Integer,Mir.Value>();
        for(int i=0;i<call.arguments().size();i++) {
            var arg=call.arguments().get(i);if(arg.id()==aggregate)continue;
            if(!arg.type().isPrimitive())return null;
            var v=recipe.value(arg.type());actual.put(arg.id(),v);inputs.put(i,v);
        }
        var result=recipe.expand(call,shape,Set.of(aggregate),actual,fields,functions,0);
        return result==null?null:new ConsumerPlan(aggregate,fields,Map.copyOf(inputs),List.copyOf(recipe.instructions),result);
    }

    private record FactoryPlan(Shape shape, Map<Integer,Mir.Value> inputs, List<Mir.Instr> instructions, List<Mir.Value> fields) {
        void emit(Mir.Function fn,Mir.CallInstr call,List<Mir.Value> outputFields,List<Mir.Instr> output) {
            var mapped=new HashMap<Integer,Mir.Value>();
            for(var entry:inputs.entrySet())mapped.put(entry.getValue().id(),call.arguments().get(entry.getKey()));
            for(var ins:instructions) {
                var value=new Mir.Value(fn.nextValueId++,ins.result().type(),"$ipa_factory");
                output.add(ScalarInstructionCloner.remap(ins,value,mapped,call.line()));mapped.put(ins.result().id(),value);
            }
            for(int i=0;i<fields.size();i++)output.add(new Mir.CopyInstr(call.line(),outputFields.get(i),mapped.get(fields.get(i).id())));
        }
    }
    private static FactoryPlan factoryPlan(Mir.CallInstr call, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                           Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions) {
        if(call.receiver()!=null||call.isVirtual()||call.rawCall()==null||call.javaMethod()!=null||call.irkutTarget()==null
            ||call.irkutTarget().ownerClass!=null||call.invocationPlan()==null||call.invocationPlan().hasOmissions()||call.result()==null
            ||!call.result().type().isReference()||call.result().type().nullable())return null;
        var symbol=call.irkutTarget();var target=functions.get(symbol);
        if(!straightLine(target)||!target.isStatic||target.ownerClass!=null||target.isConstructor||!target.name.equals(symbol.syntax.name)
            ||!target.returnType.equals(call.result().type())||symbol.hasDefaults()||!symbol.syntax.typeParameters.isEmpty()
            ||!symbol.syntax.annotations.isEmpty()||symbol.syntax.nativeSpec!=null||target.parameters.size()!=call.arguments().size()||body(target).size()>160)return null;
        var recipe=new Recipe();var mapped=new HashMap<Integer,Mir.Value>();var inputs=new HashMap<Integer,Mir.Value>();var used=new HashSet<Integer>();
        for(int p=0;p<target.parameters.size();p++) {
            int at=call.invocationPlan().argumentForParameter(p);var formal=target.parameters.get(p);
            if(at<0||at>=call.arguments().size()||!used.add(at)||!formal.type().isPrimitive()||!formal.type().equals(call.arguments().get(at).type()))return null;
            var value=recipe.value(formal.type());mapped.put(formal.id(),value);inputs.put(at,value);
        }
        var definitions=new HashMap<Integer,Mir.Instr>();var refs=new HashSet<Integer>();Allocation allocation=null;
        for(var ins:body(target)) {
            if(recipe.instructions.size()>=64)return null;
            if(ins.result()!=null)definitions.put(ins.result().id(),ins);
            if(ins instanceof Mir.NewObjectInstr obj) {
                if(allocation!=null)return null;
                allocation=allocation(obj,models,definitions);if(allocation==null)return null;
                refs.add(obj.result().id());continue;
            }
            if(alias(ins)&&refs.contains(IrVerifier.operandsOf(ins).getFirst().id())){refs.add(ins.result().id());continue;}
            if(ins instanceof Mir.ConvertInstr box&&!box.numericCast()&&box.targetType().equals(IrType.OBJECT)&&box.source().type().isPrimitive()&&mapped.containsKey(box.source().id()))continue;
            if(!ScalarInstructionCloner.scalarInstruction(ins)||IrVerifier.operandsOf(ins).stream().anyMatch(v->!mapped.containsKey(v.id())))return null;
            var value=recipe.value(ins.result().type());recipe.instructions.add(ScalarInstructionCloner.remap(ins,value,mapped,call.line()));mapped.put(ins.result().id(),value);
        }
        if(allocation==null||!(target.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret)||ret.value()==null||!refs.contains(ret.value().id()))return null;
        var fields=allocation.fields.stream().map(v->mapped.get(v.id())).toList();if(fields.stream().anyMatch(java.util.Objects::isNull))return null;
        var ref=GenericTypes.parse(symbol.syntax.declaredReturnType);var cls=allocation.shape.model.declaration;
        if(ref==null||ref.nullable()||!ref.shortName().equals(cls.name())||ref.args().size()!=cls.typeParameters().size())return null;
        var bindings=new HashMap<String,IrType>();for(int i=0;i<ref.args().size();i++) {
            var type=primitive(ref.args().get(i));if(type==null)return null;bindings.put(cls.typeParameters().get(i),type);
        }
        for(int i=0;i<fields.size();i++)if(!fields.get(i).type().equals(substitute(allocation.shape.model.fields.get(i).syntax.declaredType,bindings)))return null;
        return new FactoryPlan(allocation.shape,Map.copyOf(inputs),List.copyOf(recipe.instructions),fields);
    }

    private static void scalarize(Mir.Function fn, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                  Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions) {
        scalarize(fn, models, functions, false);
    }

    private static boolean scalarize(Mir.Function fn, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                     Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions, boolean nested) {
        return scalarize(fn, models, functions, nested, models);
    }

    private static boolean scalarize(Mir.Function fn, Map<SemanticAnalyzer.FunctionSymbol,Model> models,
                                     Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> functions, boolean nested,
                                     Map<SemanticAnalyzer.FunctionSymbol,Model> provenance) {
        if (!fn.exceptionEdges.isEmpty()) return false;
        var definitions = new HashMap<Integer,Mir.Instr>();
        for (var block : fn.blocks) for (var ins : block.instructions) if (ins.result()!=null) definitions.put(ins.result().id(),ins);
        var allocations = new LinkedHashMap<Integer,Allocation>();
        var factories = new LinkedHashMap<Integer,FactoryPlan>();
        int remainingFactoryBudget=256;
        var shapes = new LinkedHashMap<Integer,Shape>();
        var deps = new LinkedHashMap<Integer,List<Mir.Value>>();
        for (var block : fn.blocks) {
            for (var phi : block.phis) if (phi.result().type().isReference()) deps.put(phi.result().id(), List.copyOf(phi.incomingByBlock().values()));
            for (var ins : block.instructions) {
                if (ins instanceof Mir.NewObjectInstr obj) {
                    var a = allocation(obj,models,definitions,nested,provenance);
                    if (a != null) { allocations.put(obj.result().id(),a); shapes.put(obj.result().id(),a.shape); }
                } else if(ins instanceof Mir.CallInstr call&&!functions.isEmpty()) {
                    var plan=factoryPlan(call,models,functions);
                    if(plan!=null&&plan.instructions.size()+plan.fields.size()<=remainingFactoryBudget) {
                        factories.put(call.result().id(),plan);shapes.put(call.result().id(),plan.shape);
                        remainingFactoryBudget-=plan.instructions.size()+plan.fields.size();
                    }
                } else if (alias(ins)&&(ins instanceof Mir.CopyInstr||nested||!functions.isEmpty())) deps.put(ins.result().id(),IrVerifier.operandsOf(ins));
            }
        }
        if (allocations.isEmpty()&&factories.isEmpty()) return false;
        boolean changed;
        do {
            changed=false;
            for (var entry : deps.entrySet()) {
                if (shapes.containsKey(entry.getKey())) continue;
                Shape common=null; boolean conflict=false;
                for (var operand : entry.getValue()) {
                    var shape=shapes.get(operand.id()); if(shape==null)continue;
                    if(common!=null && !common.equals(shape)) { conflict=true; break; }
                    common=shape;
                }
                if(common!=null&&!conflict){shapes.put(entry.getKey(),common);changed=true;}
            }
        } while(changed);
        var plans = new IdentityHashMap<Mir.Instr,ConsumerPlan>();
        int remainingInlineBudget=256;
        var reject = new HashSet<Integer>();
        var related = new HashMap<Integer,Set<Integer>>();
        for (var entry : deps.entrySet()) {
            int id=entry.getKey(); var shape=shapes.get(id);
            for (var operand : entry.getValue()) {
                int source=operand.id(); var other=shapes.get(source);
                if(shape!=null&&other!=null) {
                    related.computeIfAbsent(id,k->new HashSet<>()).add(source);
                    related.computeIfAbsent(source,k->new HashSet<>()).add(id);
                }
                if(!java.util.Objects.equals(shape,other)) { if(shape!=null)reject.add(id); if(other!=null)reject.add(source); }
            }
        }
        for (var block : fn.blocks) {
            for (var ins : block.instructions) for (var operand : IrVerifier.operandsOf(ins)) {
                if (operand == null) continue;
                int id=operand.id(); var shape=shapes.get(id); if(shape==null)continue;
                if(ins instanceof Mir.DebugBindInstr || alias(ins) && (ins instanceof Mir.CopyInstr||nested||!functions.isEmpty()) && shape.equals(shapes.get(ins.result().id()))
                        || projection(ins,shape,id)>=0)continue;
                if(ins instanceof Mir.CallInstr call && !functions.isEmpty()) {
                    var plan=plans.get(ins);
                    if(plan==null) {
                        plan=consumerPlan(call,shape,id,functions);
                        if(plan!=null && plan.instructions.size()+1<=remainingInlineBudget) {
                            remainingInlineBudget-=plan.instructions.size()+1;plans.put(ins,plan);
                        } else plan=null;
                    }
                    if(plan!=null&&plan.aggregateId==id)continue;
                }
                reject.add(id);
            }
            var term=terminalUse(block.terminator); if(term!=null&&shapes.containsKey(term.id()))reject.add(term.id());
        }
        var work = new ArrayDeque<>(reject);
        while(!work.isEmpty()) for(int id:related.getOrDefault(work.removeFirst(),Set.of()))if(reject.add(id))work.addLast(id);
        shapes.keySet().removeAll(reject);
        if(shapes.isEmpty())return false;
        var scalars = new HashMap<Integer,List<Mir.Value>>();
        for(var entry:shapes.entrySet()) {
            var fields=new ArrayList<Mir.Value>();
            for(int i=0;i<entry.getValue().types.size();i++)fields.add(new Mir.Value(fn.nextValueId++,entry.getValue().types.get(i),"$generic_field_"+i));
            scalars.put(entry.getKey(),fields);
        }
        for (var block : fn.blocks) {
            var phis=new ArrayList<Mir.Phi>();
            for (var phi:block.phis) {
                var fields=scalars.get(phi.result().id());
                if(fields==null){phis.add(phi);continue;}
                for(int i=0;i<fields.size();i++) {
                    var incoming=new LinkedHashMap<Integer,Mir.Value>();
                    for(var entry:phi.incomingByBlock().entrySet())incoming.put(entry.getKey(),scalars.get(entry.getValue().id()).get(i));
                    phis.add(new Mir.Phi(fields.get(i),phi.variableName()+"$"+i,incoming));
                }
            }
            block.phis.clear();block.phis.addAll(phis);
            var instructions=new ArrayList<Mir.Instr>();
            for(var ins:block.instructions) {
                var fields=ins.result()==null?null:scalars.get(ins.result().id());
                if(fields!=null) {
                    var factory=factories.get(ins.result().id());
                    if(factory!=null) {factory.emit(fn,(Mir.CallInstr)ins,fields,instructions);continue;}
                    var sources=ins instanceof Mir.NewObjectInstr?allocations.get(ins.result().id()).fields:scalars.get(IrVerifier.operandsOf(ins).getFirst().id());
                    for(int i=0;i<fields.size();i++)instructions.add(new Mir.CopyInstr(ins.line(),fields.get(i),sources.get(i)));
                    continue;
                }
                if(ins instanceof Mir.DebugBindInstr d && d.value()!=null && scalars.containsKey(d.value().id())) {
                    instructions.add(new Mir.DebugBindInstr(d.line(),d.local(),null));continue;
                }
                var plan=plans.get(ins);
                if(plan!=null && scalars.containsKey(plan.aggregateId)) {
                    plan.emit(fn,(Mir.CallInstr)ins,scalars.get(plan.aggregateId),instructions);
                    continue;
                }
                boolean projected=false;
                for(var operand:IrVerifier.operandsOf(ins)) {
                    if(operand==null||!shapes.containsKey(operand.id()))continue;
                    int index=projection(ins,shapes.get(operand.id()),operand.id());
                    if(index>=0){instructions.add(new Mir.CopyInstr(ins.line(),ins.result(),scalars.get(operand.id()).get(index)));projected=true;break;}
                }
                if(!projected)instructions.add(ins);
            }
            block.instructions.clear();block.instructions.addAll(instructions);
        }
        return true;
    }
}
