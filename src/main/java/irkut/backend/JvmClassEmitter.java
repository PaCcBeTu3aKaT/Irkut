package irkut.backend;

import irkut.semantic.SemanticAnalyzer;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.TypeKind;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.classfile.attribute.InnerClassesAttribute;
import java.lang.classfile.attribute.NestHostAttribute;
import java.lang.classfile.attribute.NestMembersAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleParameterAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleParameterAnnotationsAttribute;
import java.lang.classfile.attribute.SignatureAttribute;
import java.lang.classfile.attribute.SourceFileAttribute;
import java.lang.classfile.instruction.SwitchCase;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.DynamicCallSiteDesc;
import java.lang.constant.DynamicConstantDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Генератор JVM байткода поверх стандартного JDK 27 Class-File API (java.lang.classfile, JEP 484).
 * Обеспечивает автоматический расчёт StackMapTable, генерацию LineNumberTable и LocalVariableTable,
 * tableswitch/lookupswitch, StringConcatFactory.makeConcatWithConstants, ConstantDynamic (condy)
 * и метаданных @IrkutMetadata.
 */
public final class JvmClassEmitter {
    private boolean condyConstants = true;
    public void setCondyConstants(boolean enabled) { condyConstants = enabled; }
    private static final DirectMethodHandleDesc BSM_LAMBDA_METAFACTORY = MethodHandleDesc.ofMethod(
        DirectMethodHandleDesc.Kind.STATIC,
        ClassDesc.of("java.lang.invoke.LambdaMetafactory"),
        "metafactory",
        MethodTypeDesc.ofDescriptor(
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;"
        )
    );
    private static final DirectMethodHandleDesc BSM_STRING_CONCAT_WITH_CONSTANTS = MethodHandleDesc.ofMethod(
        DirectMethodHandleDesc.Kind.STATIC,
        ClassDesc.of("java.lang.invoke.StringConcatFactory"),
        "makeConcatWithConstants",
        MethodTypeDesc.ofDescriptor(
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
            + "Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;"
        )
    );

    private final Map<String, ClassHierarchyResolver.ClassHierarchyInfo> knownHierarchy = new HashMap<>();
    private java.util.function.BiFunction<SemanticAnalyzer.Type, String, String> localDescriptorResolver;

    public void setLocalDescriptorResolver(java.util.function.BiFunction<SemanticAnalyzer.Type, String, String> resolver) {
        this.localDescriptorResolver = resolver;
    }

    private ClassLoader externalLoader = JvmClassEmitter.class.getClassLoader();

    public void setExternalLoader(ClassLoader loader) {
        if (loader != null) {
            this.externalLoader = loader;
        }
    }

    public void registerClassHierarchy(String internalName, String superInternalName, boolean isInterface) {
        if (internalName == null) return;
        ClassDesc cd = toClassDesc(internalName);
        if (isInterface) {
            knownHierarchy.put(cd.descriptorString(), ClassHierarchyResolver.ClassHierarchyInfo.ofInterface());
        } else {
            ClassDesc superCd = toClassDesc(superInternalName == null ? "java/lang/Object" : superInternalName);
            knownHierarchy.put(cd.descriptorString(), ClassHierarchyResolver.ClassHierarchyInfo.ofClass(superCd));
        }
    }

    private java.lang.classfile.ClassFile classFileEngine() {
        ClassHierarchyResolver custom = classDesc -> knownHierarchy.get(classDesc.descriptorString());
        ClassHierarchyResolver loaderResolver = ClassHierarchyResolver.ofResourceParsing(externalLoader);
        ClassHierarchyResolver combined = custom.orElse(ClassHierarchyResolver.defaultResolver()).orElse(loaderResolver);
        return java.lang.classfile.ClassFile.of(
            java.lang.classfile.ClassFile.ClassHierarchyResolverOption.of(combined)
        );
    }

    public static final class Label {
        int index = -1;
    }

    public record ClassRefValue(String descriptor) {}
    public record EnumRefValue(String enumDescriptor, String constantName) {}

    public record IrkutMetadataDef(
        int schemaVersion,
        String compilerVersion,
        String module,
        boolean moduleInternal,
        String nullability,
        String properties,
        String defaultParameters,
        String layout
    ) {
        public static final int CURRENT_SCHEMA_VERSION = 1;
        public IrkutMetadataDef(
            String compilerVersion,
            String module,
            boolean moduleInternal,
            String nullability,
            String properties,
            String defaultParameters,
            String layout
        ) {
            this(CURRENT_SCHEMA_VERSION, compilerVersion, module, moduleInternal, nullability, properties, defaultParameters, layout);
        }
        public static IrkutMetadataDef empty(String module) {
            return new IrkutMetadataDef(CURRENT_SCHEMA_VERSION, irkut.Compiler.VERSION, module == null ? "" : module, false, "", "", "", "auto");
        }
    }

    public record LocalVarDef(String name, String descriptor, int slot, Label start, Label end) {}

    private sealed interface Op permits
        SimpleOp, IntOp, LongOp, FloatOp, DoubleOp, StringOp, ClassConstOp,
        CondyOp, LocalOp, IincOp, FieldOp, InvokeOp, InvokeInterfaceOp,
        LambdaOp, ConcatOp, TypeOp, NewArrayOp, BranchOp,
        TableSwitchOp, LookupSwitchOp, MarkLabelOp, LineOp {}

    private record SimpleOp(int opcode) implements Op {}
    private record IntOp(int value) implements Op {}
    private record LongOp(long value) implements Op {}
    private record FloatOp(float value) implements Op {}
    private record DoubleOp(double value) implements Op {}
    private record StringOp(String value) implements Op {}
    private record ClassConstOp(String internalName) implements Op {}
    private record CondyOp(String bsmOwner, String bsmName, String bsmDescriptor, String constName, String constDescriptor, List<ConstantDesc> bsmArgs) implements Op {}
    private record LocalOp(int opcode, int slot) implements Op {}
    private record IincOp(int slot, int delta) implements Op {}
    private record FieldOp(int opcode, String owner, String name, String descriptor) implements Op {}
    private record InvokeOp(int opcode, String owner, String name, String descriptor, boolean isInterface) implements Op {}
    private record InvokeInterfaceOp(String owner, String name, String descriptor) implements Op {}
    private record LambdaOp(String owner, String implName, String implDesc, String captures,
                            String samInterface, String samMethod, String samDescriptor, String instantiatedDescriptor) implements Op {}
    private record ConcatOp(String recipe, String argumentDescriptor) implements Op {}
    private record TypeOp(int opcode, String internalName) implements Op {}
    private record NewArrayOp(int atype) implements Op {}
    private record BranchOp(int opcode, Label target) implements Op {}
    private record TableSwitchOp(int low, int high, Label defaultTarget, Map<Integer, Label> cases) implements Op {}
    private record LookupSwitchOp(Label defaultTarget, Map<Integer, Label> cases) implements Op {}
    private record MarkLabelOp(Label label) implements Op {}
    private record LineOp(int line) implements Op {}
    private record HandlerOp(Label start, Label end, Label handler, String catchType) {}

    public final class Code {
        public boolean condyConstants() { return condyConstants; }
        private final List<Op> ops = new ArrayList<>();
        private final List<HandlerOp> handlers = new ArrayList<>();
        private final List<LocalVarDef> localVarDefs = new ArrayList<>();
        private final List<SemanticAnalyzer.Symbol> locals;
        private final int maxLocals;
        private final boolean mainEntry;
        private int lastLine = -1;
        private boolean explicitLocalScopes;
        public void useExplicitLocalScopes() { explicitLocalScopes=true; }

        public void addLocalVariable(String name, String descriptor, int slot, Label start, Label end) {
            if (name != null && descriptor != null && start != null && end != null && !"V".equals(descriptor)) {
                localVarDefs.add(new LocalVarDef(name, descriptor, slot, start, end));
            }
        }

        public Code(List<SemanticAnalyzer.Symbol> locals, int maxLocals, boolean mainEntry) {
            this.locals = locals == null ? List.of() : List.copyOf(locals);
            this.maxLocals = maxLocals;
            this.mainEntry = mainEntry;
        }

        public void constructorInitialized() {}
        public List<Integer> setStackBase(List<Integer> base) { return List.of(); }
        public List<Integer> pushStackBase(List<Integer> extra) { return List.of(); }

        public int pc() { return ops.size(); }

        public void line(int lineNumber) {
            if (lineNumber > 0 && lineNumber != lastLine) {
                lastLine = lineNumber;
                ops.add(new LineOp(lineNumber));
            }
        }

        public void op(int opcode) { ops.add(new SimpleOp(opcode)); }
        public void u1(int v) {
            if (!ops.isEmpty() && ops.getLast() instanceof SimpleOp(int op) && op == 188) {
                ops.set(ops.size() - 1, new NewArrayOp(v));
            }
        }
        public void u2(int v) {}

        public void invoke(int opcode, String owner, String name, String desc) {
            ops.add(new InvokeOp(opcode, owner, name, desc, false));
        }

        public void invokeStaticInterface(String owner, String name, String desc) {
            ops.add(new InvokeOp(184, owner, name, desc, true));
        }

        public void invokeInterface(String owner, String name, String desc, int count) {
            ops.add(new InvokeInterfaceOp(owner, name, desc));
        }

        public void invokeLambda(String owner, String implName, String implDesc, String captures,
                                 String samInterface, String samMethod, String samDescriptor) {
            invokeLambda(owner, implName, implDesc, captures, samInterface, samMethod, samDescriptor, samDescriptor);
        }

        public void invokeLambda(String owner, String implName, String implDesc, String captures,
                                 String samInterface, String samMethod, String samDescriptor, String instantiatedDescriptor) {
            ops.add(new LambdaOp(owner, implName, implDesc, captures, samInterface, samMethod, samDescriptor, instantiatedDescriptor));
        }

        public void invokeLambda(String owner, String implName, String implDesc, String captures) {
            invokeLambda(owner, implName, implDesc, captures, "java/util/function/IntUnaryOperator", "applyAsInt", "(I)I", "(I)I");
        }

        public void invokeConcat(String argumentDescriptor) {
            int count = countDescriptorArgs(argumentDescriptor);
            String recipe = "\u0001".repeat(count);
            ops.add(new ConcatOp(recipe, argumentDescriptor));
        }

        public void invokeConcatWithConstants(String recipe, String argumentDescriptor) {
            ops.add(new ConcatOp(recipe, argumentDescriptor));
        }

        public void loadConstantDynamic(String bsmOwner, String bsmName, String bsmDescriptor,
                                        String constName, String constDescriptor, ConstantDesc... args) {
            ops.add(new CondyOp(bsmOwner, bsmName, bsmDescriptor, constName, constDescriptor, List.of(args)));
        }

        public void field(int opcode, String owner, String name, String desc) {
            ops.add(new FieldOp(opcode, owner, name, desc));
        }

        public void classRef(int opcode, String owner) {
            ops.add(new TypeOp(opcode, owner));
        }

        public void classConst(String internalName) {
            ops.add(new ClassConstOp(internalName));
        }

        public Label label() { return new Label(); }

        public void mark(Label label) {
            ops.add(new MarkLabelOp(label));
        }

        public void mark(Label label, List<Integer> stack) {
            ops.add(new MarkLabelOp(label));
        }

        public void addHandler(Label start, Label end, Label handler, String catchType) {
            handlers.add(new HandlerOp(start, end, handler, catchType));
        }

        public void branch(int opcode, Label target) {
            ops.add(new BranchOp(opcode, target));
        }

        public void branch(int opcode, Label target, List<Integer> remainingStack) {
            ops.add(new BranchOp(opcode, target));
        }

        public void tableSwitch(int low, int high, Label defaultTarget, Map<Integer, Label> cases) {
            ops.add(new TableSwitchOp(low, high, defaultTarget, new LinkedHashMap<>(cases)));
        }

        public void lookupSwitch(Label defaultTarget, Map<Integer, Label> cases) {
            ops.add(new LookupSwitchOp(defaultTarget, new LinkedHashMap<>(cases)));
        }

        public void number(int value) { ops.add(new IntOp(value)); }
        public void number(long value) { ops.add(new LongOp(value)); }
        public void number(float value) { ops.add(new FloatOp(value)); }
        public void number(double value) { ops.add(new DoubleOp(value)); }
        public void text(String value) { ops.add(new StringOp(value)); }

        public void load(SemanticAnalyzer.Symbol symbol) {
            int opcode = switch (symbol.type) {
                case BYTE, SHORT, CHAR, INT, BOOL -> 21;
                case LONG -> 22;
                case FLOAT -> 23;
                case DOUBLE -> 24;
                case STRING, FUNCTION, OBJECT, NULL, NBYTE, NSHORT, NCHAR, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 25;
                case VOID -> throw new IllegalStateException("Нельзя загрузить ничего");
            };
            local(opcode, symbol.slot);
        }

        public void store(SemanticAnalyzer.Symbol symbol) {
            int opcode = switch (symbol.type) {
                case BYTE, SHORT, CHAR, INT, BOOL -> 54;
                case LONG -> 55;
                case FLOAT -> 56;
                case DOUBLE -> 57;
                case STRING, FUNCTION, OBJECT, NULL, NBYTE, NSHORT, NCHAR, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 58;
                case VOID -> throw new IllegalStateException("Нельзя сохранить ничего");
            };
            local(opcode, symbol.slot);
        }

        public void incrementLocal(int slot, int delta) {
            ops.add(new IincOp(slot, delta));
        }

        public void local(int opcode, int slot) {
            ops.add(new LocalOp(opcode, slot));
        }

        void emitTo(CodeBuilder cb) {
            Map<Label, java.lang.classfile.Label> labelMap = new IdentityHashMap<>();
            java.util.function.Function<Label, java.lang.classfile.Label> resolve =
                lbl -> labelMap.computeIfAbsent(lbl, k -> cb.newLabel());

            java.lang.classfile.Label scopeStart = cb.newLabel();
            java.lang.classfile.Label scopeEnd = cb.newLabel();
            cb.labelBinding(scopeStart);

            for (Op op : ops) {
                switch (op) {
                    case LineOp(int line) -> cb.lineNumber(line);
                    case MarkLabelOp(Label lbl) -> cb.labelBinding(resolve.apply(lbl));
                    case SimpleOp(int opcode) -> emitSimpleOpcode(cb, opcode);
                    case IntOp(int v) -> {
                        switch (v) {
                            case -1 -> cb.iconst_m1();
                            case 0 -> cb.iconst_0();
                            case 1 -> cb.iconst_1();
                            case 2 -> cb.iconst_2();
                            case 3 -> cb.iconst_3();
                            case 4 -> cb.iconst_4();
                            case 5 -> cb.iconst_5();
                            default -> {
                                if (v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) cb.bipush(v);
                                else if (v >= Short.MIN_VALUE && v <= Short.MAX_VALUE) cb.sipush(v);
                                else cb.loadConstant(v);
                            }
                        }
                    }
                    case LongOp(long v) -> {
                        if (v == 0L) cb.lconst_0();
                        else if (v == 1L) cb.lconst_1();
                        else cb.loadConstant(v);
                    }
                    case FloatOp(float v) -> {
                        if (Float.floatToRawIntBits(v) == Float.floatToRawIntBits(0.0f)) cb.fconst_0();
                        else if (v == 1.0f) cb.fconst_1();
                        else if (v == 2.0f) cb.fconst_2();
                        else cb.loadConstant(v);
                    }
                    case DoubleOp(double v) -> {
                        if (Double.doubleToRawLongBits(v) == Double.doubleToRawLongBits(0.0d)) cb.dconst_0();
                        else if (v == 1.0d) cb.dconst_1();
                        else cb.loadConstant(v);
                    }
                    case StringOp(String s) -> cb.loadConstant(s);
                    case ClassConstOp(String internalName) -> cb.loadConstant(toClassDesc(internalName));
                    case CondyOp(String bsmOwner, String bsmName, String bsmDesc, String constName, String constDesc, List<ConstantDesc> bsmArgs) -> {
                        DirectMethodHandleDesc bsm = MethodHandleDesc.ofMethod(
                            DirectMethodHandleDesc.Kind.STATIC,
                            toClassDesc(bsmOwner),
                            bsmName,
                            MethodTypeDesc.ofDescriptor(bsmDesc)
                        );
                        DynamicConstantDesc<?> condy = DynamicConstantDesc.ofNamed(
                            bsm,
                            constName,
                            ClassDesc.ofDescriptor(constDesc),
                            bsmArgs.toArray(ConstantDesc[]::new)
                        );
                        cb.loadConstant(condy);
                    }
                    case LocalOp(int opcode, int slot) -> {
                        switch (opcode) {
                            case 21 -> cb.iload(slot);
                            case 22 -> cb.lload(slot);
                            case 23 -> cb.fload(slot);
                            case 24 -> cb.dload(slot);
                            case 25 -> cb.aload(slot);
                            case 54 -> cb.istore(slot);
                            case 55 -> cb.lstore(slot);
                            case 56 -> cb.fstore(slot);
                            case 57 -> cb.dstore(slot);
                            case 58 -> cb.astore(slot);
                            default -> throw new IllegalStateException("Неподдерживаемый локальный opcode: " + opcode);
                        }
                    }
                    case IincOp(int slot, int delta) -> cb.iinc(slot, delta);
                    case FieldOp(int opcode, String owner, String name, String desc) -> {
                        ClassDesc ownerCd = toClassDesc(owner);
                        ClassDesc fieldCd = ClassDesc.ofDescriptor(desc);
                        switch (opcode) {
                            case 178 -> cb.getstatic(ownerCd, name, fieldCd);
                            case 179 -> cb.putstatic(ownerCd, name, fieldCd);
                            case 180 -> cb.getfield(ownerCd, name, fieldCd);
                            case 181 -> cb.putfield(ownerCd, name, fieldCd);
                            default -> throw new IllegalStateException("Неподдерживаемый opcode поля: " + opcode);
                        }
                    }
                    case InvokeOp(int opcode, String owner, String name, String desc, boolean isInterface) -> {
                        ClassDesc ownerCd = toClassDesc(owner);
                        MethodTypeDesc mtd = MethodTypeDesc.ofDescriptor(desc);
                        switch (opcode) {
                            case 182 -> cb.invokevirtual(ownerCd, name, mtd);
                            case 183 -> cb.invokespecial(ownerCd, name, mtd, isInterface);
                            case 184 -> cb.invokestatic(ownerCd, name, mtd, isInterface);
                            default -> throw new IllegalStateException("Неподдерживаемый opcode вызова: " + opcode);
                        }
                    }
                    case InvokeInterfaceOp(String owner, String name, String desc) -> {
                        cb.invokeinterface(toClassDesc(owner), name, MethodTypeDesc.ofDescriptor(desc));
                    }
                    case LambdaOp(String owner, String implName, String implDesc, String captures,
                                  String samInterface, String samMethod, String samDescriptor, String instantiatedDescriptor) -> {
                        DirectMethodHandleDesc implHandle = MethodHandleDesc.ofMethod(
                            DirectMethodHandleDesc.Kind.STATIC,
                            toClassDesc(owner),
                            implName,
                            MethodTypeDesc.ofDescriptor(implDesc)
                        );
                        DynamicCallSiteDesc callSite = DynamicCallSiteDesc.of(
                            BSM_LAMBDA_METAFACTORY,
                            samMethod,
                            MethodTypeDesc.ofDescriptor("(" + captures + ")L" + samInterface + ";"),
                            MethodTypeDesc.ofDescriptor(samDescriptor),
                            implHandle,
                            MethodTypeDesc.ofDescriptor(instantiatedDescriptor)
                        );
                        cb.invokedynamic(callSite);
                    }
                    case ConcatOp(String recipe, String argumentDescriptor) -> {
                        DynamicCallSiteDesc callSite = DynamicCallSiteDesc.of(
                            BSM_STRING_CONCAT_WITH_CONSTANTS,
                            "makeConcatWithConstants",
                            MethodTypeDesc.ofDescriptor("(" + argumentDescriptor + ")Ljava/lang/String;"),
                            recipe
                        );
                        cb.invokedynamic(callSite);
                    }
                    case TypeOp(int opcode, String internalName) -> {
                        ClassDesc cd = toClassDesc(internalName);
                        switch (opcode) {
                            case 187 -> cb.new_(cd);
                            case 189 -> cb.anewarray(cd);
                            case 192 -> cb.checkcast(cd);
                            case 193 -> cb.instanceOf(cd);
                            default -> throw new IllegalStateException("Неподдерживаемый типовой opcode: " + opcode);
                        }
                    }
                    case NewArrayOp(int atype) -> {
                        TypeKind tk = switch (atype) {
                            case 4 -> TypeKind.BOOLEAN;
                            case 5 -> TypeKind.CHAR;
                            case 6 -> TypeKind.FLOAT;
                            case 7 -> TypeKind.DOUBLE;
                            case 8 -> TypeKind.BYTE;
                            case 9 -> TypeKind.SHORT;
                            case 10 -> TypeKind.INT;
                            case 11 -> TypeKind.LONG;
                            default -> throw new IllegalStateException("Неизвестный atype для newarray: " + atype);
                        };
                        cb.newarray(tk);
                    }
                    case BranchOp(int opcode, Label target) -> {
                        java.lang.classfile.Label dest = resolve.apply(target);
                        switch (opcode) {
                            case 153 -> cb.ifeq(dest);
                            case 154 -> cb.ifne(dest);
                            case 155 -> cb.iflt(dest);
                            case 156 -> cb.ifge(dest);
                            case 157 -> cb.ifgt(dest);
                            case 158 -> cb.ifle(dest);
                            case 159 -> cb.if_icmpeq(dest);
                            case 160 -> cb.if_icmpne(dest);
                            case 161 -> cb.if_icmplt(dest);
                            case 162 -> cb.if_icmpge(dest);
                            case 163 -> cb.if_icmpgt(dest);
                            case 164 -> cb.if_icmple(dest);
                            case 165 -> cb.if_acmpeq(dest);
                            case 166 -> cb.if_acmpne(dest);
                            case 167 -> cb.goto_(dest);
                            case 198 -> cb.ifnull(dest);
                            case 199 -> cb.ifnonnull(dest);
                            default -> throw new IllegalStateException("Неподдерживаемый переход: " + opcode);
                        }
                    }
                    case TableSwitchOp(int low, int high, Label defaultTarget, Map<Integer, Label> cases) -> {
                        List<SwitchCase> sc = new ArrayList<>();
                        for (Map.Entry<Integer, Label> e : cases.entrySet()) {
                            sc.add(SwitchCase.of(e.getKey(), resolve.apply(e.getValue())));
                        }
                        cb.tableswitch(low, high, resolve.apply(defaultTarget), sc);
                    }
                    case LookupSwitchOp(Label defaultTarget, Map<Integer, Label> cases) -> {
                        List<SwitchCase> sc = new ArrayList<>();
                        List<Integer> sortedKeys = new ArrayList<>(cases.keySet());
                        sortedKeys.sort(Integer::compareTo);
                        for (int k : sortedKeys) {
                            sc.add(SwitchCase.of(k, resolve.apply(cases.get(k))));
                        }
                        cb.lookupswitch(resolve.apply(defaultTarget), sc);
                    }
                }
            }

            cb.labelBinding(scopeEnd);

            if (mainEntry) {
                cb.localVariable(0, "args", ClassDesc.ofDescriptor("[Ljava/lang/String;"), scopeStart, scopeEnd);
            }
            if (explicitLocalScopes || !localVarDefs.isEmpty()) {
                for (LocalVarDef lv : localVarDefs) {
                    if (mainEntry && lv.slot() == 0 && "args".equals(lv.name())) continue;
                    if (lv.name() == null || lv.name().startsWith("$") || "V".equals(lv.descriptor())) continue;
                    cb.localVariable(
                        lv.slot(),
                        lv.name(),
                        ClassDesc.ofDescriptor(lv.descriptor()),
                        resolve.apply(lv.start()),
                        resolve.apply(lv.end())
                    );
                }
            } else {
                java.util.Set<Integer> emittedLocalSlots = new java.util.HashSet<>();
                if (mainEntry) emittedLocalSlots.add(0);
                for (SemanticAnalyzer.Symbol sym : locals) {
                    if (mainEntry && sym.slot == 0 && "args".equals(sym.name)) continue;
                    if (sym.name == null || sym.name.startsWith("$") || sym.type == SemanticAnalyzer.Type.VOID) continue;
                    if (sym.narrowedFromNullable || sym.narrowedCast || sym.flowSource != null) continue;
                    if (!emittedLocalSlots.add(sym.slot)) continue;
                    String desc = sym.mutableCapture ? "[Ljava/lang/Object;" : localTypeDescriptor(sym);
                    cb.localVariable(sym.slot, sym.name, ClassDesc.ofDescriptor(desc), scopeStart, scopeEnd);
                }
            }

            Map<Label, Integer> instructionPositions = new IdentityHashMap<>();
            int instructionPosition = 0;
            for (Op op : ops) {
                if (op instanceof MarkLabelOp mark) instructionPositions.put(mark.label(), instructionPosition);
                else if (!(op instanceof LineOp)) instructionPosition++;
            }
            for (HandlerOp h : handlers) {
                Integer startPosition = instructionPositions.get(h.start());
                Integer endPosition = instructionPositions.get(h.end());
                if (startPosition != null && startPosition.equals(endPosition)) continue;
                java.lang.classfile.Label s = resolve.apply(h.start());
                java.lang.classfile.Label e = resolve.apply(h.end());
                java.lang.classfile.Label target = resolve.apply(h.handler());
                if (h.catchType() == null) {
                    cb.exceptionCatchAll(s, e, target);
                } else {
                    cb.exceptionCatch(s, e, target, toClassDesc(h.catchType()));
                }
            }
        }

        private String localTypeDescriptor(SemanticAnalyzer.Symbol sym) {
            if (localDescriptorResolver != null) return localDescriptorResolver.apply(sym.type, sym.className);
            if (sym.type.base() == SemanticAnalyzer.Type.OBJECT && sym.className != null) {
                if (sym.className.startsWith("[")) return sym.className.replace('.', '/');
                return "L" + sym.className.replace('.', '/') + ";";
            }
            return sym.type.descriptor;
        }

        private static void emitSimpleOpcode(CodeBuilder cb, int opcode) {
            switch (opcode) {
                case 0 -> cb.nop();
                case 1 -> cb.aconst_null();
                case 2 -> cb.iconst_m1();
                case 3 -> cb.iconst_0();
                case 4 -> cb.iconst_1();
                case 5 -> cb.iconst_2();
                case 6 -> cb.iconst_3();
                case 7 -> cb.iconst_4();
                case 8 -> cb.iconst_5();
                case 9 -> cb.lconst_0();
                case 10 -> cb.lconst_1();
                case 11 -> cb.fconst_0();
                case 12 -> cb.fconst_1();
                case 13 -> cb.fconst_2();
                case 14 -> cb.dconst_0();
                case 15 -> cb.dconst_1();
                case 46 -> cb.iaload();
                case 47 -> cb.laload();
                case 48 -> cb.faload();
                case 49 -> cb.daload();
                case 50 -> cb.aaload();
                case 51 -> cb.baload();
                case 52 -> cb.caload();
                case 53 -> cb.saload();
                case 79 -> cb.iastore();
                case 80 -> cb.lastore();
                case 81 -> cb.fastore();
                case 82 -> cb.dastore();
                case 83 -> cb.aastore();
                case 84 -> cb.bastore();
                case 85 -> cb.castore();
                case 86 -> cb.sastore();
                case 87 -> cb.pop();
                case 88 -> cb.pop2();
                case 89 -> cb.dup();
                case 90 -> cb.dup_x1();
                case 91 -> cb.dup_x2();
                case 92 -> cb.dup2();
                case 95 -> cb.swap();
                case 96 -> cb.iadd();
                case 97 -> cb.ladd();
                case 98 -> cb.fadd();
                case 99 -> cb.dadd();
                case 100 -> cb.isub();
                case 101 -> cb.lsub();
                case 102 -> cb.fsub();
                case 103 -> cb.dsub();
                case 104 -> cb.imul();
                case 105 -> cb.lmul();
                case 106 -> cb.fmul();
                case 107 -> cb.dmul();
                case 108 -> cb.idiv();
                case 109 -> cb.ldiv();
                case 110 -> cb.fdiv();
                case 111 -> cb.ddiv();
                case 112 -> cb.irem();
                case 113 -> cb.lrem();
                case 114 -> cb.frem();
                case 115 -> cb.drem();
                case 116 -> cb.ineg();
                case 117 -> cb.lneg();
                case 118 -> cb.fneg();
                case 119 -> cb.dneg();
                case 120 -> cb.ishl();
                case 121 -> cb.lshl();
                case 122 -> cb.ishr();
                case 123 -> cb.lshr();
                case 124 -> cb.iushr();
                case 125 -> cb.lushr();
                case 126 -> cb.iand();
                case 127 -> cb.land();
                case 128 -> cb.ior();
                case 129 -> cb.lor();
                case 130 -> cb.ixor();
                case 131 -> cb.lxor();
                case 133 -> cb.i2l();
                case 134 -> cb.i2f();
                case 135 -> cb.i2d();
                case 136 -> cb.l2i();
                case 137 -> cb.l2f();
                case 138 -> cb.l2d();
                case 139 -> cb.f2i();
                case 140 -> cb.f2l();
                case 141 -> cb.f2d();
                case 142 -> cb.d2i();
                case 143 -> cb.d2l();
                case 144 -> cb.d2f();
                case 145 -> cb.i2b();
                case 146 -> cb.i2c();
                case 147 -> cb.i2s();
                case 148 -> cb.lcmp();
                case 149 -> cb.fcmpl();
                case 150 -> cb.fcmpg();
                case 151 -> cb.dcmpl();
                case 152 -> cb.dcmpg();
                case 172 -> cb.ireturn();
                case 173 -> cb.lreturn();
                case 174 -> cb.freturn();
                case 175 -> cb.dreturn();
                case 176 -> cb.areturn();
                case 177 -> cb.return_();
                case 190 -> cb.arraylength();
                case 191 -> cb.athrow();
                default -> throw new IllegalStateException("Неподдерживаемый opcode JVM: " + opcode);
            }
        }
    }

    public record MethodDef(String name, String descriptor, Code code, String signature,
                            List<AnnotationInfo> annotations, List<List<AnnotationInfo>> parameterAnnotations) {
        public MethodDef(String name, String descriptor, Code code) { this(name, descriptor, code, null, List.of(), List.of()); }
        public MethodDef(String name, String descriptor, Code code, String signature) {
            this(name, descriptor, code, signature, List.of(), List.of());
        }
    }

    public record AnnotationInfo(String descriptor, Map<String, Object> values, boolean visible) {}

    public record FieldDef(String name, String descriptor, int access, String signature, List<AnnotationInfo> annotations) {
        public FieldDef(String name, String descriptor, int access) { this(name, descriptor, access, null, List.of()); }
        public FieldDef(String name, String descriptor, int access, String signature) { this(name, descriptor, access, signature, List.of()); }
    }

    public record InstanceMethod(String name, String descriptor, Code code, int access, String signature,
                                 List<AnnotationInfo> annotations, List<List<AnnotationInfo>> parameterAnnotations) {
        public InstanceMethod(String name, String descriptor, Code code, int access) { this(name, descriptor, code, access, null, List.of(), List.of()); }
        public InstanceMethod(String name, String descriptor, Code code, int access, String signature) { this(name, descriptor, code, access, signature, List.of(), List.of()); }
        public InstanceMethod(String name, String descriptor, Code code, int access, String signature, List<AnnotationInfo> annotations) {
            this(name, descriptor, code, access, signature, annotations, List.of());
        }
    }

    public record InnerClassDef(String innerInternal, String outerInternal, String simpleName, int access) {}

    public byte[] create(String internalName, String sourceName, Code main, List<MethodDef> userMethods) {
        return create(internalName, sourceName, main, userMethods, IrkutMetadataDef.empty(""));
    }

    public byte[] create(String internalName, String sourceName, Code main, List<MethodDef> userMethods, IrkutMetadataDef metadata) {
        registerClassHierarchy(internalName, "java/lang/Object", false);
        ClassDesc thisClass = toClassDesc(internalName);
        return classFileEngine().build(thisClass, cb -> {
            cb.withVersion(java.lang.classfile.ClassFile.latestMajorVersion(), 0);
            cb.withFlags(0x0021);
            cb.withSuperclass(ClassDesc.of("java.lang.Object"));
            cb.with(SourceFileAttribute.of(sourceName));

            List<Annotation> runtimeAnns = new ArrayList<>();
            if (metadata != null) {
                runtimeAnns.add(buildIrkutMetadataAnnotation(metadata));
            }
            if (!runtimeAnns.isEmpty()) {
                cb.with(RuntimeVisibleAnnotationsAttribute.of(runtimeAnns));
            }

            cb.withMethodBody("<init>", MethodTypeDesc.ofDescriptor("()V"), 0x0001, codeBuilder -> {
                codeBuilder.aload(0);
                codeBuilder.invokespecial(ClassDesc.of("java.lang.Object"), "<init>", MethodTypeDesc.ofDescriptor("()V"));
                codeBuilder.return_();
            });

            if (main != null) {
                cb.withMethodBody("main", MethodTypeDesc.ofDescriptor("([Ljava/lang/String;)V"), 0x0009, main::emitTo);
            }

            for (MethodDef method : userMethods) {
                cb.withMethod(method.name(), MethodTypeDesc.ofDescriptor(method.descriptor()), (method.name().startsWith("$irk$generic$") || method.name().startsWith("$irk$tail$")) ? 0x100a : method.name().startsWith("$irk$scalar$") ? 0x1009 : 0x0009, mb -> {
                    if (method.signature() != null) {
                        mb.with(SignatureAttribute.of(java.lang.classfile.MethodSignature.parseFrom(method.signature())));
                    }
                    emitAnnotationsOnBuilder(mb, method.annotations());
                    emitParameterAnnotationsOnBuilder(mb, method.parameterAnnotations());
                    if (method.code() != null) {
                        mb.withCode(method.code()::emitTo);
                    }
                });
            }
        });
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods) {
        return createObject(internalName, sourceName, parent, interfaces, classFlags, fields, methods, null);
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods, String classSignature) {
        return createObject(internalName, sourceName, parent, interfaces, classFlags, fields, methods,
            classSignature, List.of(), null, List.of());
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods, String classSignature,
                               List<InnerClassDef> nested, String nestHost, List<String> nestMembers) {
        return createObject(internalName, sourceName, parent, interfaces, classFlags, fields, methods, classSignature,
            nested, nestHost, nestMembers, List.of(), IrkutMetadataDef.empty(""));
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods, String classSignature,
                               List<InnerClassDef> nested, String nestHost, List<String> nestMembers,
                               List<AnnotationInfo> annotations) {
        return createObject(internalName, sourceName, parent, interfaces, classFlags, fields, methods, classSignature,
            nested, nestHost, nestMembers, annotations, IrkutMetadataDef.empty(""));
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods, String classSignature,
                               List<InnerClassDef> nested, String nestHost, List<String> nestMembers,
                               List<AnnotationInfo> annotations, IrkutMetadataDef metadata) {
        boolean isInterface = (classFlags & 0x0200) != 0;
        String effectiveParent = parent == null ? "java/lang/Object" : parent;
        registerClassHierarchy(internalName, effectiveParent, isInterface);

        ClassDesc thisClass = toClassDesc(internalName);
        return classFileEngine().build(thisClass, cb -> {
            cb.withVersion(java.lang.classfile.ClassFile.latestMajorVersion(), 0);
            cb.withFlags(classFlags);
            cb.withSuperclass(toClassDesc(effectiveParent));
            if (!interfaces.isEmpty()) {
                List<ClassDesc> ifaceDescs = interfaces.stream().map(JvmClassEmitter::toClassDesc).toList();
                cb.withInterfaceSymbols(ifaceDescs);
            }
            cb.with(SourceFileAttribute.of(sourceName));
            if (classSignature != null) {
                cb.with(SignatureAttribute.of(java.lang.classfile.ClassSignature.parseFrom(classSignature)));
            }
            if (!nested.isEmpty()) {
                List<InnerClassInfo> infos = new ArrayList<>();
                for (InnerClassDef item : nested) {
                    infos.add(InnerClassInfo.of(
                        toClassDesc(item.innerInternal()),
                        Optional.of(toClassDesc(item.outerInternal())),
                        Optional.of(item.simpleName()),
                        item.access()
                    ));
                }
                cb.with(InnerClassesAttribute.of(infos));
            }
            if (nestHost != null) {
                cb.with(NestHostAttribute.of(toClassDesc(nestHost)));
            }
            if (!nestMembers.isEmpty()) {
                List<ClassDesc> memberDescs = nestMembers.stream().map(JvmClassEmitter::toClassDesc).toList();
                cb.with(NestMembersAttribute.ofSymbols(memberDescs));
            }

            List<AnnotationInfo> allClassAnnotations = new ArrayList<>(annotations);
            if (metadata != null) {
                allClassAnnotations.add(toAnnotationInfo(metadata));
            }
            emitAnnotationsOnBuilder(cb, allClassAnnotations);

            for (FieldDef field : fields) {
                cb.withField(field.name(), ClassDesc.ofDescriptor(field.descriptor()), fb -> {
                    fb.withFlags(field.access());
                    if (field.signature() != null) {
                        fb.with(SignatureAttribute.of(java.lang.classfile.Signature.parseFrom(field.signature())));
                    }
                    emitAnnotationsOnBuilder(fb, field.annotations());
                });
            }

            for (InstanceMethod method : methods) {
                cb.withMethod(method.name(), MethodTypeDesc.ofDescriptor(method.descriptor()), method.access(), mb -> {
                    if (method.signature() != null) {
                        mb.with(SignatureAttribute.of(java.lang.classfile.MethodSignature.parseFrom(method.signature())));
                    }
                    emitAnnotationsOnBuilder(mb, method.annotations());
                    emitParameterAnnotationsOnBuilder(mb, method.parameterAnnotations());
                    if (method.code() != null) {
                        mb.withCode(method.code()::emitTo);
                    }
                });
            }
        });
    }

    public static AnnotationInfo toAnnotationInfo(IrkutMetadataDef meta) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("schemaVersion", meta.schemaVersion());
        values.put("compilerVersion", meta.compilerVersion());
        values.put("module", meta.module());
        values.put("moduleInternal", meta.moduleInternal());
        values.put("nullability", meta.nullability());
        values.put("properties", meta.properties());
        values.put("defaultParameters", meta.defaultParameters());
        values.put("layout", meta.layout());
        return new AnnotationInfo("Lиркут/рантайм/IrkutMetadata;", values, true);
    }

    private static Annotation buildIrkutMetadataAnnotation(IrkutMetadataDef meta) {
        return toClassFileAnnotation(toAnnotationInfo(meta));
    }

    private static void emitAnnotationsOnBuilder(ClassBuilder cb, List<AnnotationInfo> annotations) {
        List<Annotation> vis = new ArrayList<>();
        List<Annotation> invis = new ArrayList<>();
        for (AnnotationInfo info : annotations) {
            if (info.visible()) vis.add(toClassFileAnnotation(info));
            else invis.add(toClassFileAnnotation(info));
        }
        if (!vis.isEmpty()) cb.with(RuntimeVisibleAnnotationsAttribute.of(vis));
        if (!invis.isEmpty()) cb.with(RuntimeInvisibleAnnotationsAttribute.of(invis));
    }

    private static void emitAnnotationsOnBuilder(java.lang.classfile.FieldBuilder fb, List<AnnotationInfo> annotations) {
        List<Annotation> vis = new ArrayList<>();
        List<Annotation> invis = new ArrayList<>();
        for (AnnotationInfo info : annotations) {
            if (info.visible()) vis.add(toClassFileAnnotation(info));
            else invis.add(toClassFileAnnotation(info));
        }
        if (!vis.isEmpty()) fb.with(RuntimeVisibleAnnotationsAttribute.of(vis));
        if (!invis.isEmpty()) fb.with(RuntimeInvisibleAnnotationsAttribute.of(invis));
    }

    private static void emitAnnotationsOnBuilder(java.lang.classfile.MethodBuilder mb, List<AnnotationInfo> annotations) {
        List<Annotation> vis = new ArrayList<>();
        List<Annotation> invis = new ArrayList<>();
        for (AnnotationInfo info : annotations) {
            if (info.visible()) vis.add(toClassFileAnnotation(info));
            else invis.add(toClassFileAnnotation(info));
        }
        if (!vis.isEmpty()) mb.with(RuntimeVisibleAnnotationsAttribute.of(vis));
        if (!invis.isEmpty()) mb.with(RuntimeInvisibleAnnotationsAttribute.of(invis));
    }

    private static void emitParameterAnnotationsOnBuilder(java.lang.classfile.MethodBuilder mb, List<List<AnnotationInfo>> paramAnns) {
        if (paramAnns == null || paramAnns.isEmpty()) return;
        boolean hasVis = false;
        boolean hasInvis = false;
        List<List<Annotation>> visList = new ArrayList<>();
        List<List<Annotation>> invisList = new ArrayList<>();
        for (List<AnnotationInfo> list : paramAnns) {
            List<Annotation> v = new ArrayList<>();
            List<Annotation> iv = new ArrayList<>();
            for (AnnotationInfo info : list) {
                if (info.visible()) { v.add(toClassFileAnnotation(info)); hasVis = true; }
                else { iv.add(toClassFileAnnotation(info)); hasInvis = true; }
            }
            visList.add(v);
            invisList.add(iv);
        }
        if (hasVis) mb.with(RuntimeVisibleParameterAnnotationsAttribute.of(visList));
        if (hasInvis) mb.with(RuntimeInvisibleParameterAnnotationsAttribute.of(invisList));
    }

    private static Annotation toClassFileAnnotation(AnnotationInfo info) {
        List<AnnotationElement> elements = new ArrayList<>();
        for (Map.Entry<String, Object> entry : info.values().entrySet()) {
            elements.add(AnnotationElement.of(entry.getKey(), toAnnotationValue(entry.getValue())));
        }
        return Annotation.of(ClassDesc.ofDescriptor(info.descriptor()), elements);
    }

    private static AnnotationValue toAnnotationValue(Object value) {
        if (value instanceof List<?> list) {
            List<AnnotationValue> items = new ArrayList<>(list.size());
            for (Object item : list) items.add(toAnnotationValue(item));
            return AnnotationValue.ofArray(items);
        }
        if (value instanceof AnnotationInfo nested) {
            return AnnotationValue.ofAnnotation(toClassFileAnnotation(nested));
        }
        if (value instanceof ClassRefValue crv) {
            return AnnotationValue.ofClass(ClassDesc.ofDescriptor(crv.descriptor()));
        }
        if (value instanceof EnumRefValue erv) {
            return AnnotationValue.ofEnum(ClassDesc.ofDescriptor(erv.enumDescriptor()), erv.constantName());
        }
        if (value instanceof Enum<?> e) {
            String desc = "L" + e.getDeclaringClass().getName().replace('.', '/') + ";";
            return AnnotationValue.ofEnum(ClassDesc.ofDescriptor(desc), e.name());
        }
        if (value instanceof Class<?> cls) {
            String desc = cls.isArray() ? cls.getName().replace('.', '/') : "L" + cls.getName().replace('.', '/') + ";";
            return AnnotationValue.ofClass(ClassDesc.ofDescriptor(desc));
        }
        if (value instanceof String s) return AnnotationValue.ofString(s);
        if (value instanceof Boolean b) return AnnotationValue.ofBoolean(b);
        if (value instanceof Byte b) return AnnotationValue.ofByte(b);
        if (value instanceof Short s) return AnnotationValue.ofShort(s);
        if (value instanceof Character c) return AnnotationValue.ofChar(c);
        if (value instanceof Integer i) return AnnotationValue.ofInt(i);
        if (value instanceof Long l) return AnnotationValue.ofLong(l);
        if (value instanceof Float f) return AnnotationValue.ofFloat(f);
        if (value instanceof Double d) return AnnotationValue.ofDouble(d);
        throw new IllegalStateException("Недопустимое значение JVM-аннотации: " + value);
    }

    public static ClassDesc toClassDesc(String internalOrDescriptor) {
        if (internalOrDescriptor == null || internalOrDescriptor.isEmpty()) {
            return ClassDesc.of("java.lang.Object");
        }
        String norm = internalOrDescriptor.replace('.', '/');
        if (norm.startsWith("[") || (norm.startsWith("L") && norm.endsWith(";"))) {
            return ClassDesc.ofDescriptor(norm);
        }
        return ClassDesc.ofInternalName(norm);
    }

    private static int countDescriptorArgs(String desc) {
        int count = 0;
        int i = 0;
        while (i < desc.length()) {
            char c = desc.charAt(i);
            if (c == '[') {
                i++;
                continue;
            }
            if (c == 'L') {
                int semi = desc.indexOf(';', i + 1);
                if (semi < 0) break;
                count++;
                i = semi + 1;
            } else {
                count++;
                i++;
            }
        }
        return count;
    }

    public Code code(List<SemanticAnalyzer.Symbol> locals, int maxLocals) { return new Code(locals, maxLocals, true); }
    public Code functionCode(List<SemanticAnalyzer.Symbol> locals, int maxLocals) { return new Code(locals, maxLocals, false); }
}
