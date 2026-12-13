package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.ir.InvocationPlan;
import irkut.semantic.SemanticAnalyzer;
import java.util.List;
import java.util.Map;

/**
 * Уровень 3a ИРК-IR: JVM-LIR.
 * Низкоуровневое представление после разрушения phi-узлов и линейного
 * распределения локальных слотов JVM (Linear Scan Slot Allocator).
 */
public final class JvmLir {
    private JvmLir() {}

    public record LiveInterval(int valueId, IrType type, int startPos, int endPos, int assignedSlot) {}

    public record LocalVarScope(String name, String descriptor, int slot, String startLabel, String endLabel) {}

    public record ExceptionRegion(String startLabel, String endLabel, String handlerLabel, String catchJvmInternal, int catchVarSlot) {}

    public sealed interface LirInstr permits
        LineMark, LabelMark, LoadConst, MoveSlot, CatchStoreOp,
        UnaryOp, BinaryOp,
        GetField, PutField, ArrayGet, ArrayPut,
        InvokeOp, NativeCallOp, ConstructorInitOp, ForwardCtorOp, RawStoreOp, EnumEntryOp, EnumValuesOp, NewObjOp, NewArrOp, CastOp, InstanceOfOp,
        ConcatOp, LambdaOp, AnonClassOp, ConvertOp, CheckNotNullOp,
        GotoOp, BranchOp, SwitchOp, ReturnOp, ThrowOp {
        int line();
    }

    public record LineMark(int line) implements LirInstr {}
    public record LabelMark(int line, String label) implements LirInstr {}
    public record LoadConst(int line, int dstSlot, IrType type, Object literal) implements LirInstr {}
    public record MoveSlot(int line, int dstSlot, int srcSlot, IrType type) implements LirInstr {}
    public record CatchStoreOp(int line, int dstSlot, String catchJvmInternal) implements LirInstr {}
    public record UnaryOp(int line, int dstSlot, String operator, int srcSlot, IrType type) implements LirInstr {}
    public record BinaryOp(int line, int dstSlot, String operator, int leftSlot, int rightSlot, IrType type, IrType leftType, IrType rightType) implements LirInstr {}
    public record GetField(int line, int dstSlot, int receiverSlot, String owner, String name, IrType type, boolean isStatic,
                           SemanticAnalyzer.FieldSymbol fieldSymbol, JavaInterop.ResolvedField javaField) implements LirInstr {}
    public record PutField(int line, int receiverSlot, String owner, String name, int valueSlot, IrType type, boolean isStatic,
                           SemanticAnalyzer.FieldSymbol fieldSymbol, JavaInterop.ResolvedField javaField) implements LirInstr {}
    public record ArrayGet(int line, int dstSlot, int arraySlot, String arrayClassName, int indexSlot, IrType elementType,
                           JavaInterop.JavaType javaComponent, String genericSignature) implements LirInstr {}
    public record ArrayPut(int line, int arraySlot, String arrayClassName, int indexSlot, int valueSlot, IrType elementType,
                           JavaInterop.JavaType javaComponent, String genericSignature) implements LirInstr {}
    public record InvokeOp(int line, int dstSlot, IrType returnType, String owner, String name, int receiverSlot,
                           List<Integer> argSlots, List<IrType> argTypes, boolean isVirtual,
                           SemanticAnalyzer.FunctionSymbol irkutTarget, InvocationPlan invocationPlan,
                           JavaInterop.ResolvedMethod javaMethod, Ast.Call rawCall,
                           Ast.MethodCall rawMethodCall) implements LirInstr {
        public InvokeOp(int line, int dstSlot, IrType returnType, String owner, String name, int receiverSlot,
                        List<Integer> argSlots, List<IrType> argTypes, boolean isVirtual,
                        SemanticAnalyzer.FunctionSymbol irkutTarget, InvocationPlan invocationPlan,
                        JavaInterop.ResolvedMethod javaMethod, Ast.Call rawCall) {
            this(line, dstSlot, returnType, owner, name, receiverSlot, argSlots, argTypes, isVirtual,
                 irkutTarget, invocationPlan, javaMethod, rawCall, null);
        }
    }
    public record NativeCallOp(int line,int dstSlot,IrType returnType,Ast.NativeSpec spec,List<Integer> argSlots,List<IrType> argTypes) implements LirInstr {}
    public record ForwardCtorOp(int line, int receiverSlot, String owner, List<Integer> argSlots, List<IrType> argTypes,
        SemanticAnalyzer.FunctionSymbol target, JavaInterop.ResolvedConstructor javaConstructor, boolean useDefaults, boolean enumPrefix) implements LirInstr {}
    public record RawStoreOp(int line, int receiverSlot, String owner, String name, IrType storageType, int valueSlot, IrType valueType, boolean isStatic) implements LirInstr {}
    public record EnumEntryOp(int line, String owner, String name, int ordinal, List<Integer> argSlots, List<IrType> argTypes,
        SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan) implements LirInstr {}
    public record EnumValuesOp(int line, String owner, List<String> entries) implements LirInstr {}
    public record ConstructorInitOp(int line, int receiverSlot, String owner, List<Integer> argSlots, List<IrType> argTypes,
        SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan, JavaInterop.ResolvedConstructor javaConstructor,
        boolean enumPrefix, boolean enumSuper) implements LirInstr {}
    public record NewObjOp(int line, int dstSlot, String className, List<Integer> argSlots, List<IrType> argTypes,
                           Ast.NewObject rawNewObj) implements LirInstr {}
    public record NewArrOp(int line, int dstSlot, String elementType, int lengthSlot,
                           Ast.ListLiteral rawList, Ast.NewObject rawNewArray) implements LirInstr {
        public NewArrOp(int line, int dstSlot, String elementType, int lengthSlot, Ast.ListLiteral rawList) {
            this(line, dstSlot, elementType, lengthSlot, rawList, null);
        }
    }
    public record CastOp(int line, int dstSlot, int srcSlot, IrType srcType, IrType dstType, String targetType, String jvmInternal, boolean safe) implements LirInstr {}
    public record InstanceOfOp(int line, int dstSlot, int srcSlot, IrType srcType, String targetType, String jvmInternal) implements LirInstr {}
    public record ConcatOp(int line, int dstSlot, List<Integer> partSlots, List<IrType> partTypes, boolean strictString) implements LirInstr {}
    public record LambdaOp(int line, int dstSlot, Ast.Lambda lambdaSyntax, List<Integer> captureSlots) implements LirInstr {}
    public record AnonClassOp(int line, int dstSlot, Ast.AnonymousClass anonSyntax, List<Integer> superArgSlots, List<Integer> captureSlots) implements LirInstr {}
    public record ConvertOp(int line, int dstSlot, int srcSlot, IrType srcType, IrType targetType, boolean numericCast) implements LirInstr {}
    public record CheckNotNullOp(int line, int dstSlot, int srcSlot, IrType srcType, IrType dstType) implements LirInstr {}
    public record GotoOp(int line, String targetLabel) implements LirInstr {}
    public record BranchOp(int line, int condSlot, String trueLabel, String falseLabel) implements LirInstr {}
    public record SwitchOp(int line, int selectorSlot, String defaultLabel, Map<Integer, String> cases, boolean tableSwitch) implements LirInstr {}
    public record ReturnOp(int line, int valueSlot, IrType type) implements LirInstr {}
    public record ThrowOp(int line, int exceptionSlot) implements LirInstr {}

    public record Function(
        String name,
        String ownerClass,
        boolean isStatic,
        boolean isConstructor,
        String descriptor,
        IrType returnType,
        int maxLocals,
        Map<Integer, Integer> valueToSlot,
        List<LiveInterval> intervals,
        List<LirInstr> instructions,
        List<ExceptionRegion> exceptionRegions,
        List<LocalVarScope> localScopes,
        List<SemanticAnalyzer.Symbol> debugSymbols,
        SemanticAnalyzer.FunctionSymbol sourceSymbol
    ) {
        public Function(
            String name,
            String ownerClass,
            boolean isStatic,
            boolean isConstructor,
            String descriptor,
            IrType returnType,
            int maxLocals,
            Map<Integer, Integer> valueToSlot,
            List<LiveInterval> intervals,
            List<LirInstr> instructions,
            List<ExceptionRegion> exceptionRegions,
            List<SemanticAnalyzer.Symbol> debugSymbols,
            SemanticAnalyzer.FunctionSymbol sourceSymbol
        ) {
            this(name, ownerClass, isStatic, isConstructor, descriptor, returnType, maxLocals,
                 valueToSlot, intervals, instructions, exceptionRegions, List.of(), debugSymbols, sourceSymbol);
        }
    }

    public record Module(String moduleName, String sourceFile, List<Function> functions) {
        public Function findFunction(String ownerClass, String name, String descriptor) {
            for (Function fn : functions) {
                boolean ownerMatch = (ownerClass == null && fn.ownerClass() == null)
                    || (ownerClass != null && ownerClass.equals(fn.ownerClass()))
                    || (ownerClass != null && fn.ownerClass() != null && ownerClass.replace('/', '.').equals(fn.ownerClass().replace('/', '.')));
                if (ownerMatch && fn.name().equals(name)) {
                    if (descriptor == null || descriptor.equals(fn.descriptor())) {
                        return fn;
                    }
                }
            }
            return null;
        }
        public Function requireFunction(SemanticAnalyzer.FunctionSymbol symbol) {
            for (Function fn : functions) if (fn.sourceSymbol() == symbol && !fn.name().equals(symbol.defaultName())) return fn;
            throw new IllegalStateException("Отсутствует JVM-LIR для " + symbol.ownerClass + "." + symbol.syntax.name);
        }
        public Function requireDefaults(SemanticAnalyzer.FunctionSymbol symbol) {
            for (Function fn : functions) if (fn.sourceSymbol() == symbol && fn.name().equals(symbol.defaultName())) return fn;
            throw new IllegalStateException("Отсутствует JVM-LIR параметров по умолчанию для " + symbol.syntax.name);
        }
    }
}
