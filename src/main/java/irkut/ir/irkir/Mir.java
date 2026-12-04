package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.ir.InvocationPlan;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Уровень 2 ИРК-IR: Mid-IR (MIR).
 * Граф потока управления (CFG) базовых блоков в строгой SSA-форме
 * с phi-узлами, маской эффектов, доминаторами и структурой циклов.
 */
public final class Mir {
    private Mir() {}

    public enum Effect {
        PURE,
        READS_MEMORY,
        WRITES_MEMORY,
        MAY_THROW,
        ALLOCATES,
        IO_OR_NATIVE,
        GPU_ELIGIBLE,
        LLVM_ELIGIBLE
    }

    public static final class EffectMask {
        private final EnumSet<Effect> effects;

        public EffectMask(EnumSet<Effect> effects) {
            this.effects = EnumSet.copyOf(effects);
        }

        public static EffectMask pureCompute() {
            return new EffectMask(EnumSet.of(Effect.PURE, Effect.GPU_ELIGIBLE, Effect.LLVM_ELIGIBLE));
        }

        public static EffectMask observable() {
            return new EffectMask(EnumSet.of(Effect.READS_MEMORY, Effect.WRITES_MEMORY, Effect.MAY_THROW, Effect.IO_OR_NATIVE));
        }

        public boolean contains(Effect effect) {
            return effects.contains(effect);
        }

        public EnumSet<Effect> asSet() {
            return EnumSet.copyOf(effects);
        }

        @Override
        public String toString() {
            return effects.toString();
        }
    }

    public record Value(int id, IrType type, String debugName) {
        public Value {
            Objects.requireNonNull(type);
        }

        @Override
        public String toString() {
            return "%v" + id + ":" + type;
        }
    }

    public record Phi(Value result, String variableName, Map<Integer, Value> incomingByBlock) {
        public Phi {
            Objects.requireNonNull(result);
            incomingByBlock = Map.copyOf(new LinkedHashMap<>(incomingByBlock));
        }
    }

    public sealed interface Instr permits
        ConstInstr, CopyInstr, UnaryInstr, BinaryInstr,
        FieldLoadInstr, FieldStoreInstr,
        ArrayLoadInstr, ArrayStoreInstr,
        CallInstr, ConstructorInitInstr, ForwardCtorInstr, RawStoreInstr, EnumEntryInstr, EnumValuesInstr, NewObjectInstr, NewArrayInstr,
        CastInstr, InstanceOfInstr, PrintInstr,
        ConcatInstr, LambdaInstr, AnonymousClassInstr,
        ConvertInstr, CheckNotNullInstr, CatchEntryInstr, DebugBindInstr, DebugScopeInstr {
        Value result();
        int line();
        EffectMask effects();
    }

    /** Source-level binding, distinct from SSA value identity. */
    public record DebugLocal(int id, String name, IrType type) {}
    /** A null value means that an optimizer removed the materialized source location. */
    public record DebugBindInstr(int line, DebugLocal local, Value value) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }
    public record DebugScopeInstr(int line, DebugLocal local, boolean enter) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record ForwardCtorInstr(int line, Value receiver, String owner, List<Value> arguments,
        SemanticAnalyzer.FunctionSymbol target, JavaInterop.ResolvedConstructor javaConstructor,
        boolean useDefaults, boolean enumPrefix) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }
    public record RawStoreInstr(int line, Value receiver, String owner, String name, IrType storageType, Value value, boolean isStatic) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }
    public record EnumEntryInstr(int line, String owner, String name, int ordinal, List<Value> arguments,
        SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }
    public record EnumValuesInstr(int line, String owner, List<String> entries) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }
    public record ConstructorInitInstr(int line, Value receiver, String owner, List<Value> arguments,
        irkut.semantic.SemanticAnalyzer.FunctionSymbol target, irkut.ir.InvocationPlan plan,
        irkut.interop.JavaInterop.ResolvedConstructor javaConstructor, boolean enumPrefix, boolean enumSuper) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }
    public record ClassConstant(String internalName, boolean primitive) {}
    public record ConstInstr(int line, Value result, Object literal) implements Instr {
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record CopyInstr(int line, Value result, Value source) implements Instr {
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record UnaryInstr(int line, Value result, String operator, Value operand) implements Instr {
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record BinaryInstr(int line, Value result, String operator, Value left, Value right) implements Instr {
        @Override public EffectMask effects() {
            if ("/".equals(operator) || "//".equals(operator) || "%".equals(operator)) {
                return new EffectMask(EnumSet.of(Effect.MAY_THROW, Effect.LLVM_ELIGIBLE));
            }
            return EffectMask.pureCompute();
        }
    }

    public record FieldLoadInstr(int line, Value result, Value receiver, String owner, String fieldName,
                                 boolean isStatic, SemanticAnalyzer.FieldSymbol fieldSymbol,
                                 JavaInterop.ResolvedField javaField) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.READS_MEMORY, Effect.MAY_THROW)); }
    }

    public record FieldStoreInstr(int line, Value receiver, String owner, String fieldName, Value value,
                                  boolean isStatic, SemanticAnalyzer.FieldSymbol fieldSymbol,
                                  JavaInterop.ResolvedField javaField) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.WRITES_MEMORY, Effect.MAY_THROW)); }
    }

    public record ArrayLoadInstr(int line, Value result, Value array, Value index,
                                 JavaInterop.JavaType javaComponent, String genericSignature) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.READS_MEMORY, Effect.MAY_THROW, Effect.GPU_ELIGIBLE, Effect.LLVM_ELIGIBLE)); }
    }

    public record ArrayStoreInstr(int line, Value array, Value index, Value value,
                                  JavaInterop.JavaType javaComponent, String genericSignature) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.WRITES_MEMORY, Effect.MAY_THROW, Effect.GPU_ELIGIBLE, Effect.LLVM_ELIGIBLE)); }
    }

    public record CallInstr(int line, Value result, String targetOwner, String targetName, Value receiver,
                            List<Value> arguments, boolean isVirtual,
                            SemanticAnalyzer.FunctionSymbol irkutTarget,
                            InvocationPlan invocationPlan,
                            JavaInterop.ResolvedMethod javaMethod,
                            Ast.Call rawCall,
                            Ast.MethodCall rawMethodCall) implements Instr {
        public CallInstr(int line, Value result, String targetOwner, String targetName, Value receiver,
                         List<Value> arguments, boolean isVirtual,
                         SemanticAnalyzer.FunctionSymbol irkutTarget,
                         InvocationPlan invocationPlan,
                         JavaInterop.ResolvedMethod javaMethod,
                         Ast.Call rawCall) {
            this(line, result, targetOwner, targetName, receiver, arguments, isVirtual,
                 irkutTarget, invocationPlan, javaMethod, rawCall, null);
        }
        @Override public EffectMask effects() { return EffectMask.observable(); }
    }

    public record NewObjectInstr(int line, Value result, String className, List<Value> arguments,
                                 Ast.NewObject rawNewObj) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.ALLOCATES, Effect.MAY_THROW)); }
    }

    public record NewArrayInstr(int line, Value result, String elementType, Value length,
                                Ast.ListLiteral rawList, Ast.NewObject rawNewArray) implements Instr {
        public NewArrayInstr(int line, Value result, String elementType, Value length, Ast.ListLiteral rawList) {
            this(line, result, elementType, length, rawList, null);
        }
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.ALLOCATES, Effect.MAY_THROW)); }
    }

    public record CastInstr(int line, Value result, Value source, String targetType, String jvmInternal, boolean safe) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.MAY_THROW)); }
    }

    public record InstanceOfInstr(int line, Value result, Value source, String targetType, String jvmInternal) implements Instr {
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record PrintInstr(int line, Value value, Value end) implements Instr {
        @Override public Value result() { return null; }
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.IO_OR_NATIVE)); }
    }

    public record ConcatInstr(int line, Value result, List<Value> parts, boolean strictString) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.ALLOCATES, Effect.MAY_THROW)); }
    }

    public record LambdaInstr(int line, Value result, Ast.Lambda lambdaSyntax, List<Value> captureValues) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.ALLOCATES)); }
    }

    public record AnonymousClassInstr(int line, Value result, Ast.AnonymousClass anonSyntax,
                                      List<Value> superArgs, List<Value> captureValues) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.ALLOCATES, Effect.MAY_THROW)); }
    }

    public record ConvertInstr(int line, Value result, Value source, IrType targetType, boolean numericCast) implements Instr {
        @Override public EffectMask effects() { return EffectMask.pureCompute(); }
    }

    public record CheckNotNullInstr(int line, Value result, Value source) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.MAY_THROW)); }
    }

    public record CatchEntryInstr(int line, Value result, String catchJvmInternal) implements Instr {
        @Override public EffectMask effects() { return new EffectMask(EnumSet.of(Effect.MAY_THROW)); }
    }

    public record SwitchCase(int key, int targetBlockId) {}

    public sealed interface Terminator permits
        JumpTerm, BranchTerm, SwitchTerm, ReturnTerm, ThrowTerm, UnreachableTerm {
        int line();
        List<Integer> successorIds();
    }

    public record JumpTerm(int line, int targetBlockId) implements Terminator {
        @Override public List<Integer> successorIds() { return List.of(targetBlockId); }
    }

    public record BranchTerm(int line, Value condition, int trueBlockId, int falseBlockId) implements Terminator {
        @Override public List<Integer> successorIds() { return List.of(trueBlockId, falseBlockId); }
    }

    public record SwitchTerm(int line, Value selector, int defaultBlockId, List<SwitchCase> cases, boolean tableSwitch) implements Terminator {
        @Override public List<Integer> successorIds() {
            List<Integer> ids = new ArrayList<>(cases.size() + 1);
            for (SwitchCase c : cases) ids.add(c.targetBlockId());
            ids.add(defaultBlockId);
            return List.copyOf(ids);
        }
    }

    public record ReturnTerm(int line, Value value) implements Terminator {
        @Override public List<Integer> successorIds() { return List.of(); }
    }

    public record ThrowTerm(int line, Value exception) implements Terminator {
        @Override public List<Integer> successorIds() { return List.of(); }
    }

    public record UnreachableTerm(int line) implements Terminator {
        @Override public List<Integer> successorIds() { return List.of(); }
    }

    public record ExceptionEdge(int startBlockId, int endBlockId, int handlerBlockId, String catchJvmInternal, String catchVarName) {}

    public static final class Block {
        public final int id;
        public final String label;
        public final List<Phi> phis = new ArrayList<>();
        public final Set<DebugLocal> debugScopeAtEntry = new LinkedHashSet<>();
        public final List<Instr> instructions = new ArrayList<>();
        public Terminator terminator;
        public final List<Integer> predecessors = new ArrayList<>();
        public final List<Integer> exceptionalSuccessors = new ArrayList<>();

        public Block(int id, String label) {
            this.id = id;
            this.label = label;
        }

        public List<Integer> allSuccessorIds() {
            LinkedHashSet<Integer> all = new LinkedHashSet<>();
            if (terminator != null) all.addAll(terminator.successorIds());
            all.addAll(exceptionalSuccessors);
            return List.copyOf(all);
        }
    }

    public static final class Function {
        public final String name;
        public final String ownerClass;
        public final boolean isStatic;
        public final boolean isConstructor;
        public final List<Value> parameters;
        public final IrType returnType;
        public final List<Block> blocks;
        public final int entryBlockId;
        public int nextValueId;
        public final List<ExceptionEdge> exceptionEdges;
        public final Hir.Function hirSource;
        public DominatorTree dominatorTree;
        public LoopTree loopTree;
        public EffectMask summaryEffects;

        public Function(String name, String ownerClass, boolean isStatic, boolean isConstructor,
                        List<Value> parameters, IrType returnType,
                        List<Block> blocks, int entryBlockId, int nextValueId,
                        List<ExceptionEdge> exceptionEdges, Hir.Function hirSource) {
            this.name = name;
            this.ownerClass = ownerClass;
            this.isStatic = isStatic;
            this.isConstructor = isConstructor;
            this.parameters = List.copyOf(parameters);
            this.returnType = returnType;
            this.blocks = List.copyOf(blocks);
            this.entryBlockId = entryBlockId;
            this.nextValueId = nextValueId;
            this.exceptionEdges = List.copyOf(exceptionEdges);
            this.hirSource = hirSource;
            this.summaryEffects = EffectMask.pureCompute();
        }
    }

    public record Module(
        String moduleName,
        String sourceFile,
        String entryInternalName,
        List<Function> functions
    ) {}
}
