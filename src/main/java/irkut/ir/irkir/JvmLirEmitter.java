package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.backend.AnnotationCompiler;
import irkut.backend.JvmClassEmitter;
import irkut.interop.JavaInterop;
import irkut.ir.InvocationPlan;
import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import irkut.semantic.SemanticAnalyzer.Type;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Полнофункциональный прямой генератор JVM байткода из уровня JVM-LIR (JvmLir.Function)
 * в JvmClassEmitter.Code (JDK 27 Class-File API, JEP 484).
 * Поддерживает все конструкции языка: управление потоком (if, while, for, when/switch,
 * try/catch/finally, использовать), объекты, обобщения, массивы, коллекции, лямбды,
 * замыкания с изменяемым захватом, ссылки на методы, анонимные классы и Java interop.
 */
public final class JvmLirEmitter {
    public interface ClassResolver {
        String classInternal(String name);
        boolean isInterface(String name);
        default String topLevelOwner() { return null; }
        default boolean primitiveLists() { return false; }
        default boolean primitiveHashes() { return false; }
    }

    private final ClassResolver resolver;
    private final String currentOwnerInternal;
    private AnnotationCompiler annotationCompiler;
    private String returnReferenceDescriptor;
    public JvmLirEmitter returnReferenceDescriptor(String descriptor) {
        this.returnReferenceDescriptor = descriptor;
        return this;
    }

    public JvmLirEmitter(ClassResolver resolver, String currentOwnerInternal) {
        this(resolver, currentOwnerInternal, null);
    }

    public JvmLirEmitter(ClassResolver resolver, String currentOwnerInternal, AnnotationCompiler annotationCompiler) {
        this.resolver = resolver;
        this.currentOwnerInternal = currentOwnerInternal;
        this.annotationCompiler = annotationCompiler;
    }

    public void emit(JvmLir.Function fn, JvmClassEmitter.Code out) {
        out.useExplicitLocalScopes();
        Map<String, JvmClassEmitter.Label> labels = new LinkedHashMap<>();
        java.util.function.Function<String, JvmClassEmitter.Label> labelOf =
            name -> labels.computeIfAbsent(name, k -> out.label());

        List<JvmLir.LirInstr> instrs = fn.instructions();
        for (int idx = 0; idx < instrs.size(); idx++) {
            JvmLir.LirInstr instr = instrs.get(idx);
            if (instr.line() > 0) {
                out.line(instr.line());
            }
            switch (instr) {
                case JvmLir.LineMark lm -> out.line(lm.line());
                case JvmLir.LabelMark lbl -> out.mark(labelOf.apply(lbl.label()));
                case JvmLir.LoadConst lc -> {
                    emitConstant(out, lc.type(), lc.literal());
                    emitStore(out, lc.type(), lc.dstSlot());
                }
                case JvmLir.MoveSlot ms -> {
                    if (ms.dstSlot() != ms.srcSlot()) {
                        emitLoad(out, ms.type(), ms.srcSlot());
                        emitStore(out, ms.type(), ms.dstSlot());
                    }
                }
                case JvmLir.CatchStoreOp cs -> {
                    out.local(58, cs.dstSlot());
                }
                case JvmLir.UnaryOp uo -> {
                    emitLoad(out, uo.type(), uo.srcSlot());
                    switch (uo.operator()) {
                        case "-" -> out.op(switch (uo.type().kind()) {
                            case BYTE, SHORT, CHAR, INT -> 116;
                            case LONG -> 117;
                            case FLOAT -> 118;
                            case DOUBLE -> 119;
                            default -> throw new IllegalStateException("Унарный минус для " + uo.type());
                        });
                        case "~" -> {
                            if (uo.type().kind() == IrType.Kind.LONG) { out.number(-1L); out.op(131); }
                            else { out.number(-1); out.op(130); }
                        }
                        case "не", "!" -> { out.number(1); out.op(130); }
                        default -> {}
                    }
                    emitStore(out, uo.type(), uo.dstSlot());
                }
                case JvmLir.BinaryOp bo -> emitBinaryOp(out, bo);
                case JvmLir.GetField gf -> emitGetField(out, gf);
                case JvmLir.PutField pf -> emitPutField(out, pf);
                case JvmLir.ArrayGet ag -> emitArrayGet(out, ag);
                case JvmLir.ArrayPut ap -> emitArrayPut(out, ap);
                case JvmLir.InvokeOp inv -> emitInvokeOp(out, inv);
                case JvmLir.NativeCallOp nc -> emitNativeCall(out,nc);
                case JvmLir.ConstructorInitOp ci -> emitConstructorInit(out, ci);
                case JvmLir.ForwardCtorOp ci -> emitForwardCtor(out, ci);
                case JvmLir.RawStoreOp rs -> {
                    if (!rs.isStatic()) { out.local(25, rs.receiverSlot()); out.classRef(192, resolveInternal(rs.owner())); }
                    emitLoad(out, rs.valueType(), rs.valueSlot()); emitConvert(out, rs.valueType(), rs.storageType(), false);
                    String d = resolveJvmDescriptor(rs.storageType().descriptor());
                    if (rs.storageType().isReference() && !d.equals("Ljava/lang/Object;")) out.classRef(192, d.startsWith("[") ? d : d.substring(1, d.length()-1));
                    out.field(rs.isStatic() ? 179 : 181, resolveInternal(rs.owner()), rs.name(), d);
                }
                case JvmLir.EnumEntryOp ee -> {
                    String internal = resolveInternal(ee.owner());
                    out.classRef(187, internal); out.op(89); out.text(ee.name()); out.number(ee.ordinal());
                    String desc = "()V";
                    if (ee.target() != null) {
                        emitPlanFromSlots(out, ee.plan(), ee.argSlots(), ee.argTypes());
                        desc = ee.plan().hasOmissions() ? defaultDescriptor(ee.target()) : functionDescriptor(ee.target());
                    }
                    out.invoke(183, internal, "<init>", "(Ljava/lang/String;I" + desc.substring(1));
                    out.field(179, internal, ee.name(), "L" + internal + ";");
                }
                case JvmLir.EnumValuesOp ev -> {
                    String internal = resolveInternal(ev.owner());
                    out.number(ev.entries().size()); out.classRef(189, internal);
                    for (int i = 0; i < ev.entries().size(); i++) {
                        out.op(89); out.number(i); out.field(178, internal, ev.entries().get(i), "L" + internal + ";"); out.op(83);
                    }
                    out.field(179, internal, "$VALUES", "[L" + internal + ";");
                }
                case JvmLir.NewObjOp no -> emitNewObjOp(out, no);
                case JvmLir.NewArrOp na -> emitNewArrOp(out, na);
                case JvmLir.CastOp co -> emitCastOp(out, co);
                case JvmLir.InstanceOfOp io -> {
                    emitLoad(out, io.srcType(), io.srcSlot());
                    if (io.srcType().isPrimitive()) {
                        convertToBoxedIfNeeded(out, io.srcType());
                    }
                    out.classRef(193, resolveInternal(io.jvmInternal()));
                    emitStore(out, IrType.BOOL, io.dstSlot());
                }
                case JvmLir.ConcatOp cc -> emitConcatOp(out, cc);
                case JvmLir.LambdaOp lo -> emitLambdaOp(out, lo);
                case JvmLir.AnonClassOp ac -> emitAnonClassOp(out, ac);
                case JvmLir.ConvertOp cv -> {
                    emitLoad(out, cv.srcType(), cv.srcSlot());
                    emitConvert(out, cv.srcType(), cv.targetType(), cv.numericCast());
                    emitStore(out, cv.targetType(), cv.dstSlot());
                }
                case JvmLir.CheckNotNullOp cnn -> {
                    emitLoad(out, cnn.srcType(), cnn.srcSlot());
                    if (cnn.srcType().isPrimitive()) {
                        convertToBoxedIfNeeded(out, cnn.srcType());
                    }
                    out.invoke(184, "иркут/основа/Проверки", "проверить_не_пусто", "(Ljava/lang/Object;)Ljava/lang/Object;");
                    if (cnn.dstType().isPrimitive()) {
                        emitUnbox(out, cnn.dstType());
                    } else if (cnn.dstType().className() != null && !"java.lang.Object".equals(cnn.dstType().className())) {
                        out.classRef(192, resolver.classInternal(cnn.dstType().className()));
                    }
                    emitStore(out, cnn.dstType(), cnn.dstSlot());
                }
                case JvmLir.GotoOp go -> {
                    if (idx + 1 < instrs.size() && instrs.get(idx + 1) instanceof JvmLir.LabelMark nextLbl
                            && nextLbl.label().equals(go.targetLabel())) {
                        // Fallthrough directly to next label
                    } else {
                        out.branch(167, labelOf.apply(go.targetLabel()));
                    }
                }
                case JvmLir.BranchOp br -> {
                    emitLoad(out, IrType.BOOL, br.condSlot());
                    out.branch(153, labelOf.apply(br.falseLabel()));
                    if (idx + 1 < instrs.size() && instrs.get(idx + 1) instanceof JvmLir.LabelMark nextLbl
                            && nextLbl.label().equals(br.trueLabel())) {
                        // Fallthrough directly to trueLabel
                    } else {
                        out.branch(167, labelOf.apply(br.trueLabel()));
                    }
                }
                case JvmLir.SwitchOp sw -> {
                    emitLoad(out, IrType.INT, sw.selectorSlot());
                    Map<Integer, JvmClassEmitter.Label> targetLabels = new LinkedHashMap<>();
                    int min = Integer.MAX_VALUE;
                    int max = Integer.MIN_VALUE;
                    for (Map.Entry<Integer, String> e : sw.cases().entrySet()) {
                        int k = e.getKey();
                        min = Math.min(min, k);
                        max = Math.max(max, k);
                        targetLabels.put(k, labelOf.apply(e.getValue()));
                    }
                    JvmClassEmitter.Label defLbl = labelOf.apply(sw.defaultLabel());
                    if (sw.tableSwitch() && !targetLabels.isEmpty()) {
                        out.tableSwitch(min, max, defLbl, targetLabels);
                    } else {
                        out.lookupSwitch(defLbl, targetLabels);
                    }
                }
                case JvmLir.ReturnOp ret -> {
                    if (ret.type() == null || ret.type().kind() == IrType.Kind.VOID) {
                        out.op(177);
                    } else {
                        if (ret.valueSlot() >= 0) {
                            emitLoad(out, ret.type(), ret.valueSlot());
                            if (!ret.type().isPrimitive() && ret.type().className() != null
                                    && !"java.lang.Object".equals(ret.type().className())) {
                                out.classRef(192, resolver.classInternal(ret.type().className()));
                            }
                        } else {
                            emitDefaultConst(out, ret.type());
                        }
                        if (ret.type().isReference() && returnReferenceDescriptor != null
                                && !"Ljava/lang/Object;".equals(returnReferenceDescriptor)) {
                            String d = resolveJvmDescriptor(returnReferenceDescriptor);
                            out.classRef(192, d.startsWith("[") ? d : d.substring(1, d.length() - 1));
                        }
                        emitReturnOpcode(out, ret.type());
                    }
                }
                case JvmLir.ThrowOp thr -> {
                    emitLoad(out, IrType.OBJECT, thr.exceptionSlot());
                    out.classRef(192, "java/lang/Throwable");
                    out.op(191);
                }
            }
        }

        for (JvmLir.LocalVarScope scope : fn.localScopes()) {
            String desc = resolveJvmDescriptor(scope.descriptor());
            out.addLocalVariable(
                scope.name(),
                desc,
                scope.slot(),
                labelOf.apply(scope.startLabel()),
                labelOf.apply(scope.endLabel())
            );
        }

        for (JvmLir.ExceptionRegion er : fn.exceptionRegions()) {
            String catchInternal = er.catchJvmInternal() == null ? null : resolveInternal(er.catchJvmInternal());
            out.addHandler(labelOf.apply(er.startLabel()), labelOf.apply(er.endLabel()), labelOf.apply(er.handlerLabel()), catchInternal);
        }
    }

    private String resolveInternal(String jvmOrSourceName) {
        if (jvmOrSourceName == null) return "java/lang/Object";
        if (jvmOrSourceName.startsWith("[")) {
            int dims = 0;
            while (dims < jvmOrSourceName.length() && jvmOrSourceName.charAt(dims) == '[') dims++;
            String rest = jvmOrSourceName.substring(dims);
            if (rest.startsWith("L") && rest.endsWith(";")) {
                String inner = rest.substring(1, rest.length() - 1);
                return "[".repeat(dims) + "L" + resolver.classInternal(inner) + ";";
            }
            return jvmOrSourceName;
        }
        return resolver.classInternal(jvmOrSourceName);
    }

    private String resolveJvmDescriptor(String desc) {
        if (desc == null) return null;
        StringBuilder sb = new StringBuilder(desc.length());
        int i = 0;
        while (i < desc.length()) {
            char c = desc.charAt(i);
            if (c == 'L') {
                int semi = desc.indexOf(';', i + 1);
                if (semi > i) {
                    String internal = desc.substring(i + 1, semi);
                    sb.append('L').append(resolveInternal(internal)).append(';');
                    i = semi + 1;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private void emitConstant(JvmClassEmitter.Code out, IrType type, Object literal) {
        if (literal == null) {
            out.op(1);
            return;
        }
        if (literal instanceof Boolean b) {
            out.number(b ? 1 : 0);
        } else if (literal instanceof Character c) {
            out.number((int) c);
        } else if(literal instanceof Mir.ClassConstant constant) {
            if(constant.primitive() && !out.condyConstants()) {
                out.field(178,constant.internalName(),"TYPE","Ljava/lang/Class;");
            } else if(constant.primitive()) {
                String name=switch(constant.internalName()) {
                    case "java/lang/Byte" -> "B"; case "java/lang/Short" -> "S"; case "java/lang/Character" -> "C";
                    case "java/lang/Integer" -> "I"; case "java/lang/Long" -> "J"; case "java/lang/Float" -> "F";
                    case "java/lang/Double" -> "D"; case "java/lang/Boolean" -> "Z"; case "java/lang/Void" -> "V";
                    default -> throw new IllegalStateException("Unknown primitive class: "+constant.internalName());
                };
                out.loadConstantDynamic("java/lang/invoke/ConstantBootstraps","primitiveClass",
                    "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Class;",name,"Ljava/lang/Class;");
            } else out.classConst(resolveInternal(constant.internalName()));
        } else if (literal instanceof String s) {
            out.text(s);
        } else if (literal instanceof BigInteger bi) {
            if (type.kind() == IrType.Kind.LONG) out.number(bi.longValueExact());
            else out.number(bi.intValueExact());
        } else if (literal instanceof Number num) {
            switch (type.kind()) {
                case BYTE, SHORT, CHAR, INT -> out.number(num.intValue());
                case LONG -> out.number(num.longValue());
                case FLOAT -> out.number(num.floatValue());
                case DOUBLE -> out.number(num.doubleValue());
                default -> out.number(num.intValue());
            }
        } else {
            out.op(1);
        }
    }

    private void emitDefaultConst(JvmClassEmitter.Code out, IrType type) {
        switch (type.kind()) {
            case BOOL, BYTE, SHORT, CHAR, INT -> out.number(0);
            case LONG -> out.number(0L);
            case FLOAT -> out.number(0.0f);
            case DOUBLE -> out.number(0.0d);
            default -> out.op(1);
        }
    }

    private void emitLoad(JvmClassEmitter.Code out, IrType type, int slot) {
        if (type == null || type.kind() == IrType.Kind.VOID) return;
        int op = switch (type.kind()) {
            case BOOL, BYTE, SHORT, CHAR, INT -> type.nullable() ? 25 : 21;
            case LONG -> type.nullable() ? 25 : 22;
            case FLOAT -> type.nullable() ? 25 : 23;
            case DOUBLE -> type.nullable() ? 25 : 24;
            default -> 25;
        };
        out.local(op, slot);
    }

    private void emitStore(JvmClassEmitter.Code out, IrType type, int slot) {
        if (type == null || type.kind() == IrType.Kind.VOID || slot < 0) return;
        int op = switch (type.kind()) {
            case BOOL, BYTE, SHORT, CHAR, INT -> type.nullable() ? 58 : 54;
            case LONG -> type.nullable() ? 58 : 55;
            case FLOAT -> type.nullable() ? 58 : 56;
            case DOUBLE -> type.nullable() ? 58 : 57;
            default -> 58;
        };
        out.local(op, slot);
    }

    private void emitReturnOpcode(JvmClassEmitter.Code out, IrType type) {
        out.op(switch (type.kind()) {
            case BOOL, BYTE, SHORT, CHAR, INT -> type.nullable() ? 176 : 172;
            case LONG -> type.nullable() ? 176 : 173;
            case FLOAT -> type.nullable() ? 176 : 174;
            case DOUBLE -> type.nullable() ? 176 : 175;
            case VOID -> 177;
            default -> 176;
        });
    }

    private void emitBinaryOp(JvmClassEmitter.Code out, JvmLir.BinaryOp bo) {
        String op = bo.operator();
        IrType l = bo.leftType();
        IrType r = bo.rightType();
        if (op.equals("value-fp-eq") || op.equals("value-fp-ne")) {
            if (!l.isFloatingPoint() || !l.equals(r)) throw new IllegalStateException("Некорректное сравнение компонентов класса-значения");
            emitLoad(out,l,bo.leftSlot());emitLoad(out,r,bo.rightSlot());
            String owner=l.equals(IrType.FLOAT)?"java/lang/Float":"java/lang/Double";
            out.invoke(184,owner,"compare","("+l.descriptor()+l.descriptor()+")I");
            JvmClassEmitter.Label yes=out.label(),end=out.label();
            out.branch(op.equals("value-fp-eq")?153:154,yes);
            out.number(0);out.branch(167,end);out.mark(yes);out.number(1);out.mark(end);
            emitStore(out,IrType.BOOL,bo.dstSlot());return;
        }
        if (List.of("==", "!=", "===", "!==", "<", "<=", ">", ">=").contains(op)) {
            if (l.isReference() || r.isReference() || "===".equals(op) || "!==".equals(op)) {
                emitLoad(out, l, bo.leftSlot());
                if (l.isPrimitive()) convertToBoxedIfNeeded(out, l);
                emitLoad(out, r, bo.rightSlot());
                if (r.isPrimitive()) convertToBoxedIfNeeded(out, r);
                if ("===".equals(op) || "!==".equals(op)) {
                    JvmClassEmitter.Label yes = out.label();
                    JvmClassEmitter.Label end = out.label();
                    out.branch("===".equals(op) ? 165 : 166, yes);
                    out.number(0);
                    out.branch(167, end);
                    out.mark(yes);
                    out.number(1);
                    out.mark(end);
                } else {
                    out.invoke(184, "java/util/Objects", "equals", "(Ljava/lang/Object;Ljava/lang/Object;)Z");
                    if ("!=".equals(op)) {
                        out.number(1);
                        out.op(130);
                    }
                }
                emitStore(out, IrType.BOOL, bo.dstSlot());
                return;
            }
            IrType common = widerNumeric(l, r);
            emitLoad(out, l, bo.leftSlot());
            emitConvert(out, l, common, false);
            emitLoad(out, r, bo.rightSlot());
            emitConvert(out, r, common, false);
            int cmpOp;
            if (common.kind() == IrType.Kind.INT || common.kind() == IrType.Kind.BYTE || common.kind() == IrType.Kind.SHORT
                    || common.kind() == IrType.Kind.CHAR || common.kind() == IrType.Kind.BOOL) {
                cmpOp = switch (op) {
                    case "==" -> 159;
                    case "!=" -> 160;
                    case "<" -> 161;
                    case ">=" -> 162;
                    case ">" -> 163;
                    case "<=" -> 164;
                    default -> 159;
                };
            } else {
                if (common.kind() == IrType.Kind.LONG) out.op(148);
                else if (common.kind() == IrType.Kind.FLOAT) out.op("<".equals(op) || "<=".equals(op) ? 150 : 149);
                else out.op("<".equals(op) || "<=".equals(op) ? 152 : 151);
                cmpOp = switch (op) {
                    case "==" -> 153;
                    case "!=" -> 154;
                    case "<" -> 155;
                    case ">=" -> 156;
                    case ">" -> 157;
                    case "<=" -> 158;
                    default -> 153;
                };
            }
            JvmClassEmitter.Label yes = out.label();
            JvmClassEmitter.Label end = out.label();
            out.branch(cmpOp, yes);
            out.number(0);
            out.branch(167, end);
            out.mark(yes);
            out.number(1);
            out.mark(end);
            emitStore(out, IrType.BOOL, bo.dstSlot());
            return;
        }

        IrType resType = bo.type();
        if ("**".equals(op)) {
            emitLoad(out, l, bo.leftSlot());
            emitConvert(out, l, IrType.DOUBLE, false);
            emitLoad(out, r, bo.rightSlot());
            emitConvert(out, r, IrType.DOUBLE, false);
            out.invoke(184, "java/lang/StrictMath", "pow", "(DD)D");
            emitStore(out, resType, bo.dstSlot());
            return;
        }
        if ("/".equals(op)) {
            IrType divT = resType.kind() == IrType.Kind.FLOAT ? IrType.FLOAT : IrType.DOUBLE;
            emitLoad(out, l, bo.leftSlot());
            emitConvert(out, l, divT, false);
            emitLoad(out, r, bo.rightSlot());
            emitConvert(out, r, divT, false);
            out.op(divT.kind() == IrType.Kind.FLOAT ? 110 : 111);
            emitStore(out, resType, bo.dstSlot());
            return;
        }
        if ("$truncRem".equals(op) || "$truncDiv".equals(op)) {
            emitLoad(out, l, bo.leftSlot());
            emitLoad(out, r, bo.rightSlot());
            out.op(("$truncRem".equals(op) ? 112 : 108) + (resType.kind() == IrType.Kind.LONG ? 1 : 0));
            emitStore(out, resType, bo.dstSlot());
            return;
        }
        if ("//".equals(op) || "%".equals(op)) {
            emitLoad(out, l, bo.leftSlot());
            emitConvert(out, l, resType, false);
            emitLoad(out, r, bo.rightSlot());
            emitConvert(out, r, resType, false);
            String desc = resType.kind() == IrType.Kind.LONG ? "(JJ)J" : "(II)I";
            out.invoke(184, "java/lang/Math", "//".equals(op) ? "floorDiv" : "floorMod", desc);
            emitStore(out, resType, bo.dstSlot());
            return;
        }
        if ("<<".equals(op) || ">>".equals(op) || ">>>".equals(op)) {
            emitLoad(out, l, bo.leftSlot());
            emitConvert(out, l, resType, false);
            emitLoad(out, r, bo.rightSlot());
            if (r.kind() == IrType.Kind.LONG) out.op(136);
            emitArithmeticOpcode(out, op, resType);
            emitStore(out, resType, bo.dstSlot());
            return;
        }
        emitLoad(out, l, bo.leftSlot());
        emitConvert(out, l, resType, false);
        emitLoad(out, r, bo.rightSlot());
        emitConvert(out, r, resType, false);
        emitArithmeticOpcode(out, op, resType);
        emitStore(out, resType, bo.dstSlot());
    }

    private void emitArithmeticOpcode(JvmClassEmitter.Code out, String op, IrType type) {
        int code = switch (type.kind()) {
            case BOOL -> switch (op) { case "&" -> 126; case "|" -> 128; case "^" -> 130; default -> throw new IllegalStateException("Неподдерживаемый логический оператор: " + op); };
            case INT, BYTE, SHORT, CHAR -> switch (op) {
                case "+" -> 96; case "-" -> 100; case "*" -> 104;
                case "<<" -> 120; case ">>" -> 122; case ">>>" -> 124;
                case "&" -> 126; case "|" -> 128; case "^" -> 130;
                default -> throw new IllegalStateException("Неподдерживаемый оператор int: " + op);
            };
            case LONG -> switch (op) {
                case "+" -> 97; case "-" -> 101; case "*" -> 105;
                case "<<" -> 121; case ">>" -> 123; case ">>>" -> 125;
                case "&" -> 127; case "|" -> 129; case "^" -> 131;
                default -> throw new IllegalStateException("Неподдерживаемый оператор long: " + op);
            };
            case FLOAT -> switch (op) { case "+" -> 98; case "-" -> 102; case "*" -> 106; default -> throw new IllegalStateException("Неподдерживаемый оператор float: " + op); };
            case DOUBLE -> switch (op) { case "+" -> 99; case "-" -> 103; case "*" -> 107; default -> throw new IllegalStateException("Неподдерживаемый оператор double: " + op); };
            default -> throw new IllegalStateException("Неарифметический тип: " + type);
        };
        out.op(code);
    }

    private void emitGetField(JvmClassEmitter.Code out, JvmLir.GetField gf) {
        if (!gf.isStatic() && gf.receiverSlot() >= 0) {
            emitLoad(out, IrType.OBJECT, gf.receiverSlot());
            if ("length".equals(gf.name()) && gf.fieldSymbol() == null && gf.javaField() == null) {
                if (gf.owner() != null && !gf.owner().isEmpty()) {
                    out.classRef(192, resolveInternal(gf.owner()));
                }
                out.op(190);
                emitStore(out, IrType.INT, gf.dstSlot());
                return;
            }
        }
        if (gf.javaField() != null) {
            JavaInterop.ResolvedField jf = gf.javaField();
            if (!jf.isStatic()) out.classRef(192, jf.owner());
            out.field(jf.isStatic() ? 178 : 180, jf.owner(), jf.name(), jf.descriptor());
            if (!jf.result().isPrimitive() && annotationCompiler != null
                    && annotationCompiler.fieldNullness(jf) == JavaInterop.Nullness.NONNULL
                    && !gf.type().nullable()) {
                out.invoke(184, "иркут/основа/Проверки", "проверить_не_пусто", "(Ljava/lang/Object;)Ljava/lang/Object;");
                out.classRef(192, jf.result().internalName());
            }
            if (jf.result().isPrimitive() && gf.type().isReference()) convertToBoxedIfNeeded(out, IrType.fromJavaType(jf.result()));
            else if (!jf.result().isPrimitive()) unpackFromObject(out, gf.type());
            emitStore(out, gf.type(), gf.dstSlot());
            return;
        }
        if (gf.fieldSymbol() != null) {
            SemanticAnalyzer.FieldSymbol fs = gf.fieldSymbol();
            String ownerInternal = resolver.classInternal(fs.ownerClass);
            if (!fs.staticMember) out.classRef(192, ownerInternal);
            String backing = fs.property ? "$irk$prop$" + fs.name : fs.name;
            String desc = fs.type.base() == SemanticAnalyzer.Type.OBJECT && fs.className != null
                ? (fs.className.startsWith("[") ? resolveInternal(fs.className) : "L" + resolver.classInternal(fs.className) + ";")
                : fs.type.descriptor;
            if (fs.property && (!ownerInternal.equals(currentOwnerInternal) || fs.syntax.computed())) {
                String getter = accessorName("get", fs.name);
                int op = fs.staticMember ? 184 : (!fs.publicAccess && !fs.protectedAccess && ownerInternal.equals(currentOwnerInternal) ? 183 : 182);
                out.invoke(op, ownerInternal, getter, "()" + desc);
            } else {
                out.field(fs.staticMember ? 178 : 180, ownerInternal, backing, desc);
            }
            if (fs.type == Type.OBJECT && gf.type().kind() != IrType.Kind.OBJECT) {
                unpackFromObject(out, gf.type());
            } else if (!gf.type().isPrimitive() && gf.type().className() != null
                    && !"java.lang.Object".equals(gf.type().className())) {
                out.classRef(192, resolveInternal(gf.type().className()));
            }
            emitStore(out, gf.type(), gf.dstSlot());
            return;
        }
        // Compiler-generated fields have a concrete owner and storage type but no source FieldSymbol.
        String owner = resolveInternal(gf.owner());
        if (!gf.isStatic()) out.classRef(192, owner);
        out.field(gf.isStatic() ? 178 : 180, owner, gf.name(), resolveJvmDescriptor(gf.type().descriptor()));
        emitStore(out, gf.type(), gf.dstSlot());
    }

    private void emitPutField(JvmClassEmitter.Code out, JvmLir.PutField pf) {
        if (pf.javaField() != null) {
            JavaInterop.ResolvedField jf = pf.javaField();
            if (!jf.isStatic()) {
                emitLoad(out, IrType.OBJECT, pf.receiverSlot());
                out.classRef(192, jf.owner());
            }
            emitLoad(out, pf.type(), pf.valueSlot());
            convertToJava(out, pf.type(), jf.result());
            out.field(jf.isStatic() ? 179 : 181, jf.owner(), jf.name(), jf.descriptor());
            return;
        }
        if (pf.fieldSymbol() != null) {
            SemanticAnalyzer.FieldSymbol fs = pf.fieldSymbol();
            String ownerInternal = resolver.classInternal(fs.ownerClass);
            if (!fs.staticMember) {
                emitLoad(out, IrType.OBJECT, pf.receiverSlot());
                out.classRef(192, ownerInternal);
            }
            emitLoad(out, pf.type(), pf.valueSlot());
            IrType fieldIrType = IrType.fromSemantic(fs.type, fs.className);
            emitConvert(out, pf.type(), fieldIrType, false);
            if (fs.type.base() == Type.OBJECT && fs.className != null) {
                out.classRef(192, resolveInternal(fs.className));
            }
            String backing = fs.property ? "$irk$prop$" + fs.name : fs.name;
            String desc = fs.type.base() == SemanticAnalyzer.Type.OBJECT && fs.className != null
                ? (fs.className.startsWith("[") ? resolveInternal(fs.className) : "L" + resolver.classInternal(fs.className) + ";")
                : fs.type.descriptor;
            if (fs.property && (!ownerInternal.equals(currentOwnerInternal) || fs.syntax.computed())) {
                String setter = accessorName("set", fs.name);
                int op = fs.staticMember ? 184 : (!fs.publicAccess && !fs.protectedAccess && ownerInternal.equals(currentOwnerInternal) ? 183 : 182);
                out.invoke(op, ownerInternal, setter, "(" + desc + ")V");
            } else {
                out.field(fs.staticMember ? 179 : 181, ownerInternal, backing, desc);
            }
        }
    }

    private void emitArrayGet(JvmClassEmitter.Code out, JvmLir.ArrayGet ag) {
        emitLoad(out, IrType.OBJECT, ag.arraySlot());
        if (ag.arrayClassName() != null && !ag.arrayClassName().isEmpty() && !"java.lang.Object".equals(ag.arrayClassName())) {
            out.classRef(192, resolveInternal(ag.arrayClassName()));
        }
        emitLoad(out, IrType.INT, ag.indexSlot());
        if (ag.javaComponent() != null) {
            out.op(javaArrayLoadOpcode(ag.javaComponent()));
            if (!ag.javaComponent().isPrimitive() && ag.elementType().className() != null
                    && !"java.lang.Object".equals(ag.elementType().className())) {
                out.classRef(192, resolveInternal(ag.elementType().className()));
            }
        } else {
            // Raw JVM array (e.g., mutable capture cell [I/[J/[Ljava/lang/Object; or Irkut object array)
            int loadOp = switch (ag.elementType().kind()) {
                case INT -> 46;
                case LONG -> 47;
                case FLOAT -> 48;
                case DOUBLE -> 49;
                case BYTE, BOOL -> ag.elementType().nullable() ? 50 : 51;
                case CHAR -> ag.elementType().nullable() ? 50 : 52;
                case SHORT -> ag.elementType().nullable() ? 50 : 53;
                default -> 50;
            };
            if (ag.elementType().nullable()) {
                out.op(50);
            } else {
                out.op(loadOp);
            }
            if (ag.elementType().isReference() && ag.elementType().className() != null
                    && !"java.lang.Object".equals(ag.elementType().className())) {
                out.classRef(192, resolveInternal(ag.elementType().className()));
            }
        }
        emitStore(out, ag.elementType(), ag.dstSlot());
    }

    private void emitArrayPut(JvmClassEmitter.Code out, JvmLir.ArrayPut ap) {
        if (ap.genericSignature() != null) {
            // ListLiteral element initialization (Список<T> or Массив<T>)
            boolean arrayLiteral = ap.genericSignature().startsWith("Массив<");
            String listClass = arrayLiteral ? "иркут/коллекции/Массив" : "иркут/коллекции/Список";
            emitLoad(out, IrType.OBJECT, ap.arraySlot());
            if (arrayLiteral) {
                emitLoad(out, IrType.INT, ap.indexSlot());
                int primitiveKind = primitiveArrayKind(ap.genericSignature());
                if (primitiveKind != 0) {
                    IrType primType = PrimitiveCollectionTypes.type(primitiveKind);
                    emitLoad(out, ap.elementType(), ap.valueSlot());
                    emitConvert(out, ap.elementType(), primType, false);
                    out.invoke(182, listClass, primitiveSetterName(primitiveKind), "(I" + primType.descriptor() + ")V");
                } else {
                    emitLoad(out, ap.elementType(), ap.valueSlot());
                    if (ap.elementType().isPrimitive()) convertToBoxedIfNeeded(out, ap.elementType());
                    out.invoke(182, listClass, "установить", "(ILjava/lang/Object;)V");
                }
            } else {
                int kind = resolver.primitiveLists() ? PrimitiveCollectionTypes.kind(ap.genericSignature(), "Список") : 0;
                emitLoad(out, ap.elementType(), ap.valueSlot());
                if (kind != 0 && ap.elementType().isPrimitive()) {
                    IrType prim = PrimitiveCollectionTypes.type(kind);
                    emitConvert(out, ap.elementType(), prim, false);
                    out.invoke(182, listClass, "добавить_" + MemoryIterationPlan.suffix(prim), "(" + prim.descriptor() + ")V");
                } else {
                    if (ap.elementType().isPrimitive()) convertToBoxedIfNeeded(out, ap.elementType());
                    out.invoke(182, listClass, "добавить", "(Ljava/lang/Object;)V");
                }
            }
            return;
        }
        emitLoad(out, IrType.OBJECT, ap.arraySlot());
        if (ap.arrayClassName() != null && !ap.arrayClassName().isEmpty() && !"java.lang.Object".equals(ap.arrayClassName())) {
            out.classRef(192, resolveInternal(ap.arrayClassName()));
        }
        emitLoad(out, IrType.INT, ap.indexSlot());
        emitLoad(out, ap.elementType(), ap.valueSlot());
        if (ap.javaComponent() != null) {
            convertToJava(out, ap.elementType(), ap.javaComponent());
            out.op(javaArrayStoreOpcode(ap.javaComponent()));
        } else {
            if (ap.elementType().nullable() || ap.elementType().isReference()) {
                if (ap.elementType().isPrimitive()) convertToBoxedIfNeeded(out, ap.elementType());
                out.op(83);
            } else {
                int storeOp = switch (ap.elementType().kind()) {
                    case INT -> 79;
                    case LONG -> 80;
                    case FLOAT -> 81;
                    case DOUBLE -> 82;
                    case BYTE, BOOL -> 84;
                    case CHAR -> 85;
                    case SHORT -> 86;
                    default -> 83;
                };
                out.op(storeOp);
            }
        }
    }

    private void emitNewArrOp(JvmClassEmitter.Code out, JvmLir.NewArrOp na) {
        if (na.rawList() != null) {
            Ast.ListLiteral lit = na.rawList();
            boolean arrayLiteral = lit.genericType != null && lit.genericType.startsWith("Массив<");
            String listClass = arrayLiteral ? "иркут/коллекции/Массив" : "иркут/коллекции/Список";
            out.classRef(187, listClass);
            out.op(89);
            if (arrayLiteral) {
                emitLoad(out, IrType.INT, na.lengthSlot());
                out.number(primitiveArrayKind(lit.genericType));
                out.invoke(183, listClass, "<init>", "(II)V");
            } else if (resolver.primitiveLists() && PrimitiveCollectionTypes.kind(lit.genericType, "Список") != 0) {
                out.number(PrimitiveCollectionTypes.kind(lit.genericType, "Список"));
                emitLoad(out, IrType.INT, na.lengthSlot());
                out.invoke(183, listClass, "<init>", "(II)V");
            } else {
                out.invoke(183, listClass, "<init>", "()V");
            }
            emitStore(out, IrType.OBJECT, na.dstSlot());
            return;
        }
        emitLoad(out, IrType.INT, na.lengthSlot());
        if (na.rawNewArray() != null) {
            Ast.NewObject obj = na.rawNewArray();
            if (obj.irkutArrayElementClass != null) {
                out.classRef(189, resolver.classInternal(obj.irkutArrayElementClass));
            } else if (obj.javaArrayComponent != null) {
                JavaInterop.JavaType comp = obj.javaArrayComponent;
                if (!comp.isPrimitive()) out.classRef(189, comp.internalName());
                else { out.op(188); out.u1(javaPrimitiveAtype(comp)); }
            } else {
                out.classRef(189, "java/lang/Object");
            }
            emitStore(out, IrType.OBJECT, na.dstSlot());
            return;
        }
        String elemType = na.elementType();
        if ("[B".equals(elemType)) { out.op(188); out.u1(8); }
        else if ("[S".equals(elemType)) { out.op(188); out.u1(9); }
        else if ("[C".equals(elemType)) { out.op(188); out.u1(5); }
        else if ("[I".equals(elemType)) { out.op(188); out.u1(10); }
        else if ("[J".equals(elemType)) { out.op(188); out.u1(11); }
        else if ("[F".equals(elemType)) { out.op(188); out.u1(6); }
        else if ("[D".equals(elemType)) { out.op(188); out.u1(7); }
        else if ("[Z".equals(elemType)) { out.op(188); out.u1(4); }
        else if ("[Ljava/lang/Object;".equals(elemType)) { out.classRef(189, "java/lang/Object"); }
        else { out.classRef(189, resolveInternal(elemType)); }
        emitStore(out, IrType.OBJECT, na.dstSlot());
    }

    private void emitNativeCall(JvmClassEmitter.Code out,JvmLir.NativeCallOp nc) {
        StringBuilder descriptor=new StringBuilder("(");
        for(IrType type:nc.argTypes())descriptor.append(resolveJvmDescriptor(type.descriptor()));
        String desc=descriptor.append(')').append(resolveJvmDescriptor(nc.returnType().descriptor())).toString();
        String owner="иркут/память/Нативные";
        out.loadConstantDynamic(owner,"связать",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;I)Ljava/lang/invoke/MethodHandle;",
            "$irk$native","Ljava/lang/invoke/MethodHandle;",nc.spec().library(),nc.spec().symbol(),desc,(nc.spec().critical()?1:0)|(nc.spec().globalPointer()?2:0)|((nc.spec().pointerSource()+1)<<2));
        for(int i=0;i<nc.argSlots().size();i++)emitLoad(out,nc.argTypes().get(i),nc.argSlots().get(i));
        out.invoke(182,"java/lang/invoke/MethodHandle","invokeExact",desc);
        for(int i=0;i<nc.argSlots().size();i++)if(nc.argTypes().get(i).descriptor().equals("Lиркут/память/Колбэк;")) {
            emitLoad(out,nc.argTypes().get(i),nc.argSlots().get(i));
            out.invoke(182,"иркут/память/Колбэк","проверить","()V");
        }
        if(nc.dstSlot()>=0)emitStore(out,nc.returnType(),nc.dstSlot());
    }

    private void emitInvokeOp(JvmClassEmitter.Code out, JvmLir.InvokeOp inv) {
        if ("java/io/PrintStream".equals(inv.owner()) && "print".equals(inv.name()) && inv.receiverSlot() < 0) {
            if (inv.argSlots().isEmpty()) {
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.invoke(182, "java/io/PrintStream", "println", "()V");
            } else {
                emitLoad(out, inv.argTypes().getFirst(), inv.argSlots().getFirst());
                emitAsString(out, inv.argTypes().getFirst());
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.op(95);
                out.invoke(182, "java/io/PrintStream", "print", "(Ljava/lang/String;)V");
                if (inv.argSlots().size() < 2) {
                    out.text("\n");
                } else {
                    emitLoad(out, inv.argTypes().get(1), inv.argSlots().get(1));
                }
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.op(95);
                out.invoke(182, "java/io/PrintStream", "print", "(Ljava/lang/String;)V");
            }
            return;
        }
        if ("иркут/консоль/Консоль".equals(inv.owner()) && "прочитать_строку".equals(inv.name())) {
            out.invoke(184, "иркут/консоль/Консоль", "прочитать_строку", "()Ljava/lang/String;");
            emitStore(out, inv.returnType(), inv.dstSlot());
            return;
        }
        if (inv.rawCall() != null && inv.rawCall().callee != null) {
            SemanticAnalyzer.Symbol callee = inv.rawCall().callee;
            emitLoad(out, IrType.OBJECT, inv.receiverSlot());
            String receiver = callee.type == Type.FUNCTION ? "java/util/function/IntUnaryOperator" : callee.className.replace('.', '/');
            out.classRef(192, receiver);
            for (int i = 0; i < inv.argSlots().size(); i++) {
                emitLoad(out, inv.argTypes().get(i), inv.argSlots().get(i));
            }
            String method = switch (receiver) {
                case "java/lang/Runnable" -> "run";
                case "java/util/function/IntSupplier" -> "getAsInt";
                case "java/util/function/IntConsumer" -> "accept";
                default -> "applyAsInt";
            };
            String desc = "(" + "I".repeat(inv.argSlots().size()) + ")" + inv.returnType().descriptor();
            out.invokeInterface(receiver, method, desc, 1 + inv.argSlots().size());
            if (inv.dstSlot() >= 0 && inv.returnType().kind() != IrType.Kind.VOID) {
                emitStore(out, inv.returnType(), inv.dstSlot());
            }
            return;
        }
        if (inv.javaMethod() != null) {
            JavaInterop.ResolvedMethod jm = inv.javaMethod();
            Ast.MethodCall rawMc = inv.rawMethodCall();
            // Primitive Массив<T> specialization
            if (rawMc != null && !rawMc.safe && !jm.isStatic()
                    && "иркут/коллекции/Массив".equals(jm.owner())
                    && "установить".equals(jm.name())
                    && "(ILjava/lang/Object;)V".equals(jm.descriptor())
                    && inv.argSlots().size() == 2 && rawMc.object.genericType != null) {
                int kind = primitiveArrayKind(rawMc.object.genericType);
                if (kind != 0) {
                    IrType prim = PrimitiveCollectionTypes.type(kind);
                    emitLoad(out, IrType.OBJECT, inv.receiverSlot());
                    out.classRef(192, "иркут/коллекции/Массив");
                    emitLoad(out, inv.argTypes().get(0), inv.argSlots().get(0));
                    emitConvert(out, inv.argTypes().get(0), IrType.INT, false);
                    emitLoad(out, inv.argTypes().get(1), inv.argSlots().get(1));
                    emitConvert(out, inv.argTypes().get(1), prim, false);
                    out.invoke(182, "иркут/коллекции/Массив", primitiveSetterName(kind), "(I" + prim.descriptor() + ")V");
                    return;
                }
            }
            if (rawMc != null && !rawMc.safe && !jm.isStatic()
                    && "иркут/коллекции/Массив".equals(jm.owner())
                    && "получить".equals(jm.name())
                    && "(I)Ljava/lang/Object;".equals(jm.descriptor())
                    && inv.argSlots().size() == 1 && rawMc.object.genericType != null) {
                int kind = primitiveArrayKind(rawMc.object.genericType);
                if (kind != 0) {
                    IrType prim = PrimitiveCollectionTypes.type(kind);
                    if (inv.returnType().kind() == prim.kind() && !inv.returnType().nullable()) {
                        emitLoad(out, IrType.OBJECT, inv.receiverSlot());
                        out.classRef(192, "иркут/коллекции/Массив");
                        emitLoad(out, inv.argTypes().get(0), inv.argSlots().get(0));
                        emitConvert(out, inv.argTypes().get(0), IrType.INT, false);
                        out.invoke(182, "иркут/коллекции/Массив", primitiveGetterName(kind), "(I)" + prim.descriptor());
                        emitStore(out, inv.returnType(), inv.dstSlot());
                        return;
                    }
                }
            }

            boolean isSuperCall = rawMc != null && rawMc.object instanceof Ast.Name n && "родитель".equals(n.name);
            if (!jm.isStatic() && inv.receiverSlot() >= 0) {
                emitLoad(out, IrType.OBJECT, inv.receiverSlot());
                if (!isSuperCall) out.classRef(192, jm.owner());
            }
            JavaInterop.BinaryCallPlan binary=rawMc==null?null:rawMc.binaryMethodPlan;
            String invokeName= binary==null?jm.name():binary.invokedName();
            String invokeDesc= binary==null?jm.descriptor():binary.invokedDescriptor();
            if(binary!=null)emitBinaryArguments(out,binary,jm.parameters(),inv.argSlots(),inv.argTypes());
            else {
            int fixedCount = jm.expandedVarargs() ? jm.parameters().size() - 1 : inv.argSlots().size();
            for (int i = 0; i < fixedCount; i++) {
                emitLoad(out, inv.argTypes().get(i), inv.argSlots().get(i));
                convertToJava(out, inv.argTypes().get(i), jm.argumentType(i));
            }
            if (jm.expandedVarargs()) {
                emitJavaVarargsFromSlots(out, inv.argSlots(), inv.argTypes(), fixedCount, jm.parameters().getLast().getComponentType());
            }
            }
            if (jm.isStatic()) {
                if (jm.isInterface()) out.invokeStaticInterface(jm.owner(), invokeName, invokeDesc);
                else out.invoke(184, jm.owner(), invokeName, invokeDesc);
            } else if (jm.isInterface()) {
                int count = 1 + jm.parameters().stream().mapToInt(c -> c == JavaInterop.JavaType.LONG || c == JavaInterop.JavaType.DOUBLE ? 2 : 1).sum();
                out.invokeInterface(jm.owner(), invokeName, invokeDesc, count+(binary==null?0:binary.masks().size()));
            } else if (isSuperCall) {
                out.invoke(183, jm.owner(), invokeName, invokeDesc);
            } else {
                out.invoke(182, jm.owner(), invokeName, invokeDesc);
            }
            if (inv.dstSlot() >= 0 && inv.returnType().kind() != IrType.Kind.VOID) {
                if (!jm.result().isPrimitive() && annotationCompiler != null
                        && annotationCompiler.returnNullness(jm) == JavaInterop.Nullness.NONNULL
                        && (rawMc == null || !rawMc.safe)) {
                    out.invoke(184, "иркут/основа/Проверки", "проверить_не_пусто", "(Ljava/lang/Object;)Ljava/lang/Object;");
                    out.classRef(192, jm.result().internalName());
                }
                if (jm.result() != JavaInterop.JavaType.VOID && jm.result().isPrimitive() && inv.returnType().isReference()) {
                    convertToBoxedIfNeeded(out, IrType.fromJavaType(jm.result()));
                } else if (jm.result() != JavaInterop.JavaType.VOID && !jm.result().isPrimitive() && inv.returnType().isPrimitive()) {
                    emitUnbox(out, inv.returnType());
                } else if (inv.returnType().className() != null && !"java.lang.Object".equals(inv.returnType().className())) {
                    out.classRef(192, resolveInternal(inv.returnType().className()));
                }
                emitStore(out, inv.returnType(), inv.dstSlot());
            }
            return;
        }
        if (inv.irkutTarget() != null) {
            SemanticAnalyzer.FunctionSymbol fn = inv.irkutTarget();
            Ast.MethodCall rawMc = inv.rawMethodCall();
            boolean isSuperCall = rawMc != null && rawMc.object instanceof Ast.Name n && "родитель".equals(n.name);
            boolean isStaticCall = fn.staticMember || fn.ownerClass == null;
            String targetOwner = fn.ownerClass != null ? resolver.classInternal(fn.ownerClass)
                    : resolver.topLevelOwner() != null ? resolver.topLevelOwner() : currentOwnerInternal;
            if (!isStaticCall && inv.receiverSlot() >= 0) {
                emitLoad(out, IrType.OBJECT, inv.receiverSlot());
                if (!isSuperCall) out.classRef(192, targetOwner);
            }
            InvocationPlan plan = inv.invocationPlan();
            if (plan != null) {
                emitPlanFromSlots(out, plan, inv.argSlots(), inv.argTypes());
            } else {
                for (int i = 0; i < inv.argSlots().size(); i++) {
                    emitLoad(out, inv.argTypes().get(i), inv.argSlots().get(i));
                }
            }
            boolean hasOmissions = plan != null && plan.hasOmissions();
            String invokedName = hasOmissions ? fn.defaultName() : fn.syntax.name;
            String invokedDesc = hasOmissions ? defaultDescriptor(fn) : functionDescriptor(fn);
            if (isStaticCall) {
                out.invoke(184, targetOwner, invokedName, invokedDesc);
            } else if (isSuperCall || (!fn.publicAccess && !fn.protectedAccess && !hasOmissions)) {
                out.invoke(183, targetOwner, invokedName, invokedDesc);
            } else if (fn.ownerClass != null && resolver.isInterface(fn.ownerClass)) {
                out.invokeInterface(targetOwner, invokedName, invokedDesc,
                    1 + fn.parameterSlots() + (hasOmissions ? fn.maskCount() : 0));
            } else {
                out.invoke(182, targetOwner, invokedName, invokedDesc);
            }
            if (inv.dstSlot() >= 0 && inv.returnType().kind() != IrType.Kind.VOID) {
                if (!fn.returnType.reference() && fn.returnType != Type.VOID && inv.returnType().isReference()) {
                    convertToBoxedIfNeeded(out, IrType.fromSemantic(fn.returnType, null));
                } else if (fn.returnType == Type.OBJECT && inv.returnType().kind() != IrType.Kind.OBJECT) {
                    unpackFromObject(out, inv.returnType());
                } else if (!inv.returnType().isPrimitive() && inv.returnType().className() != null
                        && !"java.lang.Object".equals(inv.returnType().className())) {
                    out.classRef(192, resolveInternal(inv.returnType().className()));
                }
                emitStore(out, inv.returnType(), inv.dstSlot());
            }
            return;
        }
        // Generic / Iterable / Iterator call fallback
        if (inv.receiverSlot() >= 0) {
            emitLoad(out, IrType.OBJECT, inv.receiverSlot());
            out.classRef(192, resolveInternal(inv.owner()));
        }
        for (int i = 0; i < inv.argSlots().size(); i++) {
            emitLoad(out, inv.argTypes().get(i), inv.argSlots().get(i));
        }
        String desc = "("+String.join("",inv.argTypes().stream().map(t->resolveJvmDescriptor(t.descriptor())).toList())+")" + resolveJvmDescriptor(inv.returnType().descriptor());
        if ("java/lang/Iterable".equals(inv.owner()) || "java/util/Iterator".equals(inv.owner())) {
            out.invokeInterface(inv.owner(), inv.name(), desc, 1);
        } else {
            out.invoke(inv.isVirtual() ? 182 : 184, resolveInternal(inv.owner()), inv.name(), desc);
        }
        if (inv.dstSlot() >= 0 && inv.returnType().kind() != IrType.Kind.VOID) {
            emitStore(out, inv.returnType(), inv.dstSlot());
        }
    }

    private void emitBinaryArguments(JvmClassEmitter.Code out, JavaInterop.BinaryCallPlan plan,
                                     List<JavaInterop.JavaType> parameters,List<Integer> slots,List<IrType> types) {
        for(int i=0;i<parameters.size();i++) {
            int source=plan.sourceForParameter().get(i);
            if(source<0)emitDefaultConst(out,IrType.fromJavaType(parameters.get(i)));
            else { emitLoad(out,types.get(source),slots.get(source)); convertToJava(out,types.get(source),parameters.get(i)); }
        }
        for(int mask:plan.masks())out.number(mask);
    }

    private void emitPlanFromSlots(JvmClassEmitter.Code out, InvocationPlan plan, List<Integer> argSlots, List<IrType> argTypes) {
        SemanticAnalyzer.FunctionSymbol target = plan.target();
        for (int i = 0; i < target.parameters.size(); i++) {
            int sourceIdx = plan.argumentForParameter(i);
            Type paramSemType = target.parameters.get(i);
            Ast.Parameter paramSyntax = target.syntax.parameters.get(i);
            String paramClass = paramSyntax.resolvedTypeName != null ? paramSyntax.resolvedTypeName : paramSyntax.typeName;
            IrType paramIrType = IrType.fromSemantic(paramSemType, paramClass);
            if (sourceIdx >= 0 && sourceIdx < argSlots.size()) {
                emitLoad(out, argTypes.get(sourceIdx), argSlots.get(sourceIdx));
                emitConvert(out, argTypes.get(sourceIdx), paramIrType, false);
            } else {
                emitDefaultConst(out, paramIrType);
            }
            if (paramSemType.base() == Type.OBJECT && paramClass != null) {
                String clean = paramClass.endsWith("?") ? paramClass.substring(0, paramClass.length() - 1) : paramClass;
                String raw = GenericTypes.raw(clean);
                if (!raw.isEmpty() && !"java.lang.Object".equals(raw) && !"Object".equals(raw)) {
                    out.classRef(192, resolveInternal(raw));
                }
            }
        }
        if (plan.hasOmissions()) {
            for (int mask : plan.masks()) out.number(mask);
        }
    }

    private void emitJavaVarargsFromSlots(JvmClassEmitter.Code out, List<Integer> argSlots, List<IrType> argTypes,
                                          int start, JavaInterop.JavaType component) {
        out.number(argSlots.size() - start);
        if (component.isPrimitive()) {
            out.op(188);
            out.u1(javaPrimitiveAtype(component));
        } else {
            out.classRef(189, component.internalName());
        }
        int storeOp = javaArrayStoreOpcode(component);
        for (int i = start; i < argSlots.size(); i++) {
            out.op(89);
            out.number(i - start);
            emitLoad(out, argTypes.get(i), argSlots.get(i));
            convertToJava(out, argTypes.get(i), component);
            out.op(storeOp);
        }
    }

    private void emitForwardCtor(JvmClassEmitter.Code out, JvmLir.ForwardCtorOp ci) {
        out.local(25, ci.receiverSlot());
        for (int i = 0; i < ci.argSlots().size(); i++) {
            IrType type = ci.argTypes().get(i); emitLoad(out, type, ci.argSlots().get(i));
            if (type.isReference() && type.className() != null && !"java.lang.Object".equals(type.className()))
                out.classRef(192, resolveInternal(type.className()));
        }
        String desc = ci.javaConstructor() != null ? ci.javaConstructor().descriptor() : ci.target() != null
            ? (ci.useDefaults() ? defaultDescriptor(ci.target()) : functionDescriptor(ci.target())) : "()V";
        if (ci.enumPrefix()) desc = "(Ljava/lang/String;I" + desc.substring(1);
        out.invoke(183, resolveInternal(ci.owner()), "<init>", desc);
    }

    private void emitConstructorInit(JvmClassEmitter.Code out, JvmLir.ConstructorInitOp ci) {
        // The JVM receiver is uninitialized until invokespecial: never checkcast it.
        out.local(25, ci.receiverSlot());
        int prefix = ci.enumPrefix() ? 2 : 0;
        for (int i = 0; i < prefix; i++) emitLoad(out, ci.argTypes().get(i), ci.argSlots().get(i));
        List<Integer> slots = ci.argSlots().subList(prefix, ci.argSlots().size());
        List<IrType> types = ci.argTypes().subList(prefix, ci.argTypes().size());
        String desc;
        if (ci.enumSuper()) desc = "(Ljava/lang/String;I)V";
        else if (ci.javaConstructor() != null) {
            var jc = ci.javaConstructor();
            int fixed = jc.expandedVarargs() ? jc.parameters().size() - 1 : slots.size();
            for (int i = 0; i < fixed; i++) {
                emitLoad(out, types.get(i), slots.get(i)); convertToJava(out, types.get(i), jc.argumentType(i));
            }
            if (jc.expandedVarargs()) emitJavaVarargsFromSlots(out, slots, types, fixed, jc.parameters().getLast().getComponentType());
            desc = jc.descriptor();
        } else if (ci.target() != null) {
            if (ci.plan() != null) emitPlanFromSlots(out, ci.plan(), slots, types);
            else for (int i = 0; i < slots.size(); i++) {
                emitLoad(out, types.get(i), slots.get(i));
                emitConvert(out, types.get(i), IrType.fromSemantic(ci.target().parameters.get(i),
                    ci.target().syntax.parameters.get(i).resolvedTypeName), false);
            }
            desc = ci.plan() != null && ci.plan().hasOmissions() ? defaultDescriptor(ci.target()) : functionDescriptor(ci.target());
            if (ci.enumPrefix()) desc = "(Ljava/lang/String;I" + desc.substring(1);
        } else desc = "()V";
        out.invoke(183, resolveInternal(ci.owner()), "<init>", desc);
    }

    private void emitNewObjOp(JvmClassEmitter.Code out, JvmLir.NewObjOp no) {
        Ast.NewObject raw = no.rawNewObj();
        if (raw != null && raw.javaConstructor != null) {
            JavaInterop.ResolvedConstructor jc = raw.javaConstructor;
            out.classRef(187, jc.owner());
            out.op(89);
            var binary=raw.binaryConstructorPlan;
            if(binary!=null)emitBinaryArguments(out,binary,jc.parameters(),no.argSlots(),no.argTypes());
            else {
            int fixedCount = jc.expandedVarargs() ? jc.parameters().size() - 1 : no.argSlots().size();
            for (int i = 0; i < fixedCount; i++) {
                emitLoad(out, no.argTypes().get(i), no.argSlots().get(i));
                convertToJava(out, no.argTypes().get(i), jc.argumentType(i));
            }
            if (jc.expandedVarargs()) {
                emitJavaVarargsFromSlots(out, no.argSlots(), no.argTypes(), fixedCount, jc.parameters().getLast().getComponentType());
            }
            }
            if ("иркут/коллекции/Массив".equals(jc.owner()) && "(I)V".equals(jc.descriptor()) && raw.genericType != null) {
                out.number(primitiveArrayKind(raw.genericType));
                out.invoke(183, "иркут/коллекции/Массив", "<init>", "(II)V");
            } else if (resolver.primitiveLists() && "иркут/коллекции/Список".equals(jc.owner()) && "()V".equals(jc.descriptor())
                    && PrimitiveCollectionTypes.kind(raw.genericType, "Список") != 0) {
                out.number(PrimitiveCollectionTypes.kind(raw.genericType, "Список"));
                out.number(0);
                out.invoke(183, jc.owner(), "<init>", "(II)V");
            } else if (resolver.primitiveHashes() && "()V".equals(jc.descriptor())
                    && "иркут/коллекции/Словарь".equals(jc.owner()) && PrimitiveCollectionTypes.mapKinds(raw.genericType) != null) {
                int[] kinds = PrimitiveCollectionTypes.mapKinds(raw.genericType);
                out.number(kinds[0]); out.number(kinds[1]);
                out.invoke(183, jc.owner(), "<init>", "(II)V");
            } else if (resolver.primitiveHashes() && "()V".equals(jc.descriptor())
                    && "иркут/коллекции/Множество".equals(jc.owner()) && PrimitiveCollectionTypes.kind(raw.genericType, "Множество") != 0) {
                out.number(PrimitiveCollectionTypes.kind(raw.genericType, "Множество"));
                out.invoke(183, jc.owner(), "<init>", "(I)V");
            } else {
                out.invoke(183, jc.owner(), "<init>", binary==null?jc.descriptor():binary.invokedDescriptor());
            }
            emitStore(out, IrType.OBJECT, no.dstSlot());
            return;
        }
        String internal = resolveInternal(raw != null && raw.resolvedClass != null ? raw.resolvedClass : no.className());
        out.classRef(187, internal);
        out.op(89);
        if (raw != null && raw.target != null && raw.invocation != null) {
            emitPlanFromSlots(out, raw.invocation, no.argSlots(), no.argTypes());
            String desc = raw.invocation.hasOmissions() ? defaultDescriptor(raw.target) : functionDescriptor(raw.target);
            out.invoke(183, internal, "<init>", desc);
        } else {
            for (int i = 0; i < no.argSlots().size(); i++) {
                emitLoad(out, no.argTypes().get(i), no.argSlots().get(i));
            }
            StringBuilder desc = new StringBuilder("(");
            for (IrType t : no.argTypes()) desc.append(t.descriptor());
            desc.append(")V");
            out.invoke(183, internal, "<init>", desc.toString());
        }
        emitStore(out, IrType.OBJECT, no.dstSlot());
    }

    private void emitCastOp(JvmClassEmitter.Code out, JvmLir.CastOp co) {
        emitLoad(out, co.srcType(), co.srcSlot());
        if (co.safe()) {
            if (co.srcType().isPrimitive()) convertToBoxedIfNeeded(out, co.srcType());
            JvmClassEmitter.Label fail = out.label();
            JvmClassEmitter.Label end = out.label();
            String resolved = resolveInternal(co.jvmInternal());
            out.op(89);
            out.classRef(193, resolved);
            out.branch(153, fail);
            out.classRef(192, resolved);
            out.branch(167, end);
            out.mark(fail);
            out.op(87);
            out.op(1);
            out.mark(end);
            emitStore(out, co.dstType(), co.dstSlot());
            return;
        }
        if (co.srcType().isPrimitive() && co.dstType().isPrimitive()) {
            emitConvert(out, co.srcType(), co.dstType(), true);
        } else if (co.srcType().isPrimitive()) {
            convertToBoxedIfNeeded(out, co.srcType());
            String resolved = resolveInternal(co.jvmInternal());
            if (!"java/lang/Object".equals(resolved)) out.classRef(192, resolved);
        } else if (co.dstType().isPrimitive()) {
            out.invoke(184, "иркут/основа/Проверки", "проверить_не_пусто", "(Ljava/lang/Object;)Ljava/lang/Object;");
            emitUnbox(out, co.dstType());
        } else {
            if (!co.dstType().nullable() && (co.srcType().nullable() || co.srcType().kind() == IrType.Kind.NULL)) {
                out.invoke(184, "иркут/основа/Проверки", "проверить_не_пусто", "(Ljava/lang/Object;)Ljava/lang/Object;");
            }
            String resolved = resolveInternal(co.jvmInternal());
            if (!"java/lang/Object".equals(resolved)) out.classRef(192, resolved);
        }
        emitStore(out, co.dstType(), co.dstSlot());
    }

    private void emitConcatOp(JvmClassEmitter.Code out, JvmLir.ConcatOp cc) {
        StringBuilder sig = new StringBuilder();
        StringBuilder recipe = new StringBuilder();
        for (int i = 0; i < cc.partSlots().size(); i++) {
            IrType pt = cc.partTypes().get(i);
            emitLoad(out, pt, cc.partSlots().get(i));
            if (cc.strictString() && pt.kind() == IrType.Kind.STRING && !pt.nullable()) {
                out.invoke(184, "java/util/Objects", "requireNonNull", "(Ljava/lang/Object;)Ljava/lang/Object;");
                out.classRef(192, "java/lang/String");
                sig.append("Ljava/lang/String;");
            } else if (pt.isReference()) {
                out.invoke(184, "java/lang/String", "valueOf", "(Ljava/lang/Object;)Ljava/lang/String;");
                sig.append("Ljava/lang/String;");
            } else {
                sig.append(pt.descriptor());
            }
            recipe.append('\u0001');
        }
        out.invokeConcatWithConstants(recipe.toString(), sig.toString());
        emitStore(out, IrType.STRING, cc.dstSlot());
    }

    private void emitLambdaOp(JvmClassEmitter.Code out, JvmLir.LambdaOp lo) {
        var lam = lo.lambdaSyntax();
        if (lam == null) {
            out.op(1);
            emitStore(out, IrType.OBJECT, lo.dstSlot());
            return;
        }
        StringBuilder capDesc = new StringBuilder();
        for (int i = 0; i < lam.captures.size(); i++) {
            var cap = lam.captures.get(i);
            int slot = i < lo.captureSlots().size() ? lo.captureSlots().get(i) : cap.slot;
            if (cap.mutableCapture) {
                String cellDesc = mutableCellDescriptor(cap.type);
                out.local(25, slot);
                out.classRef(192, cellDesc);
                capDesc.append(cellDesc);
            } else {
                IrType ct = IrType.fromSemantic(cap.type, cap.className);
                emitLoad(out, ct, slot);
                String desc = lambdaLocalJvmDescriptor(cap.type);
                if (!ct.isPrimitive() && desc.startsWith("L") && !"Ljava/lang/Object;".equals(desc)) {
                    out.classRef(192, desc.substring(1, desc.length() - 1));
                }
                capDesc.append(desc);
            }
        }
        StringBuilder implDesc = new StringBuilder("(").append(capDesc);
        for (var p : lam.parameters) {
            implDesc.append(p.symbol != null ? lambdaLocalJvmDescriptor(p.symbol.type) : "I");
        }
        String retDesc = lam.resultType == Type.VOID ? "V"
            : (!lam.resultType.reference() ? lam.resultType.descriptor
                : (lam.samReturnDescriptor != null ? resolveJvmDescriptor(lam.samReturnDescriptor) : "Ljava/lang/Object;"));
        implDesc.append(')').append(retDesc);
        String samInterface = resolveInternal(lam.samInterface);
        String samDesc = lam.samDescriptor != null ? resolveJvmDescriptor(lam.samDescriptor)
            : "(" + "I".repeat(lam.parameters.size()) + ")" + lam.resultType.descriptor;
        String instDesc = lam.instantiatedDescriptor != null ? resolveJvmDescriptor(lam.instantiatedDescriptor) : samDesc;
        out.invokeLambda(currentOwnerInternal, lam.generatedName, implDesc.toString(), capDesc.toString(),
            samInterface, lam.samMethod, samDesc, instDesc);
        emitStore(out, IrType.OBJECT, lo.dstSlot());
    }

    private void emitAnonClassOp(JvmClassEmitter.Code out, JvmLir.AnonClassOp ac) {
        var syn = ac.anonSyntax();
        SemanticAnalyzer.ClassSymbol cls = syn.resolvedClass;
        String anonInternal = resolver.classInternal(cls.syntax.name);
        out.classRef(187, anonInternal);
        out.op(89);

        StringBuilder desc = new StringBuilder("(");
        if (cls.anonymousSuperCtor != null) {
            if (syn.superInvocation != null) {
                List<IrType> sTypes = new ArrayList<>();
                for (var arg : syn.superInvocation.supplied()) {
                    sTypes.add(IrType.fromSemantic(arg.expression().type, arg.expression().className));
                }
                emitPlanFromSlots(out, syn.superInvocation, ac.superArgSlots(), sTypes);
            }
            String raw = cls.anonymousSuperHasOmissions
                ? defaultDescriptor(cls.anonymousSuperCtor) : functionDescriptor(cls.anonymousSuperCtor);
            desc.append(raw, 1, raw.indexOf(')'));
        } else if (cls.anonymousJavaSuperCtor != null) {
            var jctor = cls.anonymousJavaSuperCtor;
            int fixedCount = jctor.expandedVarargs() ? jctor.parameters().size() - 1 : ac.superArgSlots().size();
            List<IrType> sTypes = new ArrayList<>();
            for (var arg : syn.superArguments) {
                sTypes.add(IrType.fromSemantic(arg.value().type, arg.value().className));
            }
            for (int i = 0; i < fixedCount; i++) {
                emitLoad(out, sTypes.get(i), ac.superArgSlots().get(i));
                convertToJava(out, sTypes.get(i), jctor.argumentType(i));
            }
            if (jctor.expandedVarargs()) {
                emitJavaVarargsFromSlots(out, ac.superArgSlots(), sTypes, fixedCount, jctor.parameters().getLast().getComponentType());
            }
            String raw = jctor.descriptor();
            desc.append(raw, 1, raw.indexOf(')'));
        }

        for (int i = 0; i < cls.anonymousCaptures.size(); i++) {
            SemanticAnalyzer.Symbol cap = cls.anonymousCaptures.get(i);
            int slot = ac.captureSlots().get(i);
            if (cap.mutableCapture) {
                String cellDesc = mutableCellDescriptor(cap.type);
                out.local(25, slot);
                out.classRef(192, cellDesc);
                desc.append(cellDesc);
            } else {
                IrType ct = IrType.fromSemantic(cap.type, cap.className);
                emitLoad(out, ct, slot);
                String fDesc = lambdaLocalJvmDescriptor(cap.type);
                if (!ct.isPrimitive() && fDesc.startsWith("L") && !"Ljava/lang/Object;".equals(fDesc)) {
                    out.classRef(192, fDesc.substring(1, fDesc.length() - 1));
                }
                desc.append(fDesc);
            }
        }
        desc.append(")V");
        out.invoke(183, anonInternal, "<init>", desc.toString());
        emitStore(out, IrType.OBJECT, ac.dstSlot());
    }

    private void emitConvert(JvmClassEmitter.Code out, IrType src, IrType dst, boolean numericCast) {
        if (src == null || dst == null || src.equals(dst)) return;
        if (numericCast && src.kind() == IrType.Kind.STRING) {
            String method = switch (dst.kind()) {
                case BYTE -> "байт";
                case SHORT -> "целое16";
                case CHAR -> "символ";
                case INT -> "целое32";
                case LONG -> "целое64";
                case FLOAT -> "дробное32";
                case DOUBLE -> "дробное64";
                default -> throw new IllegalStateException("Неподдерживаемое преобразование из строки: " + dst);
            };
            out.invoke(184, "иркут/числа/Преобразования", method, "(Ljava/lang/String;)" + dst.descriptor());
            return;
        }
        if (numericCast && src.isPrimitive() && dst.isPrimitive()) {
            String helper = "иркут/числа/Преобразования";
            if (dst.kind() == IrType.Kind.BYTE && (src.kind() == IrType.Kind.LONG || src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE)) {
                out.invoke(184, helper, "байт", "(" + src.descriptor() + ")B");
                return;
            }
            if (dst.kind() == IrType.Kind.SHORT && (src.kind() == IrType.Kind.LONG || src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE)) {
                out.invoke(184, helper, "целое16", "(" + src.descriptor() + ")S");
                return;
            }
            if (dst.kind() == IrType.Kind.CHAR && (src.kind() == IrType.Kind.LONG || src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE)) {
                out.invoke(184, helper, "символ", "(" + src.descriptor() + ")C");
                return;
            }
            if (dst.kind() == IrType.Kind.INT && (src.kind() == IrType.Kind.LONG || src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE)) {
                out.invoke(184, helper, "целое32", "(" + src.descriptor() + ")I");
                return;
            }
            if (dst.kind() == IrType.Kind.LONG && (src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE)) {
                out.invoke(184, helper, "целое64", "(" + src.descriptor() + ")J");
                return;
            }
        }
        if (src.isPrimitive() && dst.isPrimitive()) {
            if (src.kind() == dst.kind()) return;
            if (dst.kind() == IrType.Kind.LONG) {
                if (src.kind() == IrType.Kind.FLOAT || src.kind() == IrType.Kind.DOUBLE) out.op(src.kind() == IrType.Kind.FLOAT ? 140 : 143);
                else out.op(133);
            } else if (dst.kind() == IrType.Kind.FLOAT) {
                if (src.kind() == IrType.Kind.LONG) out.op(137);
                else if (src.kind() == IrType.Kind.DOUBLE) out.op(144);
                else out.op(134);
            } else if (dst.kind() == IrType.Kind.DOUBLE) {
                if (src.kind() == IrType.Kind.LONG) out.op(138);
                else if (src.kind() == IrType.Kind.FLOAT) out.op(141);
                else out.op(135);
            } else if (dst.kind() == IrType.Kind.INT || dst.kind() == IrType.Kind.BYTE || dst.kind() == IrType.Kind.SHORT || dst.kind() == IrType.Kind.CHAR) {
                if (src.kind() == IrType.Kind.LONG) out.op(136);
                else if (src.kind() == IrType.Kind.FLOAT) out.op(139);
                else if (src.kind() == IrType.Kind.DOUBLE) out.op(142);
                if (dst.kind() == IrType.Kind.BYTE) out.op(145);
                else if (dst.kind() == IrType.Kind.SHORT) out.op(147);
                else if (dst.kind() == IrType.Kind.CHAR) out.op(146);
            }
        } else if (src.isPrimitive() && dst.isReference()) {
            convertToBoxedIfNeeded(out, src);
        } else if (src.isReference() && dst.isPrimitive()) {
            emitUnbox(out, dst);
        } else if (src.isReference() && dst.isReference()) {
            if (dst.kind() == IrType.Kind.STRING && src.kind() != IrType.Kind.STRING && src.kind() != IrType.Kind.NULL) {
                out.classRef(192, "java/lang/String");
            } else if (dst.className() != null && !"java.lang.Object".equals(dst.className()) && src.kind() != IrType.Kind.NULL) {
                out.classRef(192, resolveInternal(dst.className()));
            }
        }
    }

    private void unpackFromObject(JvmClassEmitter.Code out, IrType target) {
        if (target.isPrimitive()) {
            emitUnbox(out, target);
        } else if (target.kind() == IrType.Kind.STRING) {
            out.classRef(192, "java/lang/String");
        } else if (target.className() != null && !"java.lang.Object".equals(target.className())) {
            out.classRef(192, resolveInternal(target.className()));
        }
    }

    private void convertToBoxedIfNeeded(JvmClassEmitter.Code out, IrType t) {
        if (!t.isPrimitive()) return;
        switch (t.kind()) {
            case BYTE -> out.invoke(184, "java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;");
            case SHORT -> out.invoke(184, "java/lang/Short", "valueOf", "(S)Ljava/lang/Short;");
            case CHAR -> out.invoke(184, "java/lang/Character", "valueOf", "(C)Ljava/lang/Character;");
            case INT -> out.invoke(184, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;");
            case LONG -> out.invoke(184, "java/lang/Long", "valueOf", "(J)Ljava/lang/Long;");
            case FLOAT -> out.invoke(184, "java/lang/Float", "valueOf", "(F)Ljava/lang/Float;");
            case DOUBLE -> out.invoke(184, "java/lang/Double", "valueOf", "(D)Ljava/lang/Double;");
            case BOOL -> out.invoke(184, "java/lang/Boolean", "valueOf", "(Z)Ljava/lang/Boolean;");
            default -> {}
        }
    }

    private void emitUnbox(JvmClassEmitter.Code out, IrType target) {
        switch (target.kind()) {
            case BYTE -> { out.classRef(192, "java/lang/Byte"); out.invoke(182, "java/lang/Byte", "byteValue", "()B"); }
            case SHORT -> { out.classRef(192, "java/lang/Short"); out.invoke(182, "java/lang/Short", "shortValue", "()S"); }
            case CHAR -> { out.classRef(192, "java/lang/Character"); out.invoke(182, "java/lang/Character", "charValue", "()C"); }
            case INT -> { out.classRef(192, "java/lang/Integer"); out.invoke(182, "java/lang/Integer", "intValue", "()I"); }
            case LONG -> { out.classRef(192, "java/lang/Long"); out.invoke(182, "java/lang/Long", "longValue", "()J"); }
            case FLOAT -> { out.classRef(192, "java/lang/Float"); out.invoke(182, "java/lang/Float", "floatValue", "()F"); }
            case DOUBLE -> { out.classRef(192, "java/lang/Double"); out.invoke(182, "java/lang/Double", "doubleValue", "()D"); }
            case BOOL -> { out.classRef(192, "java/lang/Boolean"); out.invoke(182, "java/lang/Boolean", "booleanValue", "()Z"); }
            default -> {}
        }
    }

    private void convertToJava(JvmClassEmitter.Code out, IrType src, JavaInterop.JavaType target) {
        if (target == null) return;
        if (!target.isPrimitive() && src.isPrimitive()) {
            if ("java.lang.Byte".equals(target.getName())) { out.op(145); out.invoke(184, "java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;"); return; }
            if ("java.lang.Short".equals(target.getName())) { out.op(147); out.invoke(184, "java/lang/Short", "valueOf", "(S)Ljava/lang/Short;"); return; }
            if ("java.lang.Character".equals(target.getName())) { out.op(146); out.invoke(184, "java/lang/Character", "valueOf", "(C)Ljava/lang/Character;"); return; }
            if ("java.lang.Float".equals(target.getName()) && src.kind() == IrType.Kind.DOUBLE) { out.op(144); out.invoke(184, "java/lang/Float", "valueOf", "(F)Ljava/lang/Float;"); return; }
            convertToBoxedIfNeeded(out, src);
        } else if (target.isPrimitive() && src.isPrimitive()) {
            emitConvert(out, src, IrType.fromJavaType(target), false);
        } else if (!target.isPrimitive() && !"java.lang.Object".equals(target.getName()) && src.kind() != IrType.Kind.NULL) {
            out.classRef(192, target.internalName());
        }
    }

    private void emitAsString(JvmClassEmitter.Code out, IrType type) {
        if (type.kind() == IrType.Kind.STRING && !type.nullable()) return;
        if (type.isReference()) out.invoke(184, "java/lang/String", "valueOf", "(Ljava/lang/Object;)Ljava/lang/String;");
        else if (type.kind() == IrType.Kind.BYTE || type.kind() == IrType.Kind.SHORT) out.invoke(184, "java/lang/String", "valueOf", "(I)Ljava/lang/String;");
        else out.invoke(184, "java/lang/String", "valueOf", "(" + type.descriptor() + ")Ljava/lang/String;");
    }

    private String functionDescriptor(SemanticAnalyzer.FunctionSymbol f) {
        StringBuilder out = new StringBuilder("(");
        for (int i = 0; i < f.parameters.size(); i++) {
            Type pt = f.parameters.get(i);
            if (pt.base() == Type.OBJECT) {
                Ast.Parameter param = f.syntax.parameters.get(i);
                String raw = param.resolvedTypeName == null ? param.typeName : param.resolvedTypeName;
                String clean = raw.endsWith("?") ? raw.substring(0, raw.length() - 1) : raw;
                String base = GenericTypes.raw(clean);
                out.append(base.startsWith("[") ? resolveInternal(base) : "L" + resolveInternal(base) + ";");
            } else {
                out.append(pt.descriptor);
            }
        }
        out.append(')');
        if (f.returnType.base() == Type.OBJECT && f.returnClass != null) {
            out.append(f.returnClass.startsWith("[") ? resolveInternal(f.returnClass) : "L" + resolveInternal(f.returnClass) + ";");
        } else {
            out.append(f.returnType.descriptor);
        }
        return out.toString();
    }

    private String defaultDescriptor(SemanticAnalyzer.FunctionSymbol f) {
        String raw = functionDescriptor(f);
        int at = raw.indexOf(')');
        return raw.substring(0, at) + "I".repeat(f.maskCount()) + raw.substring(at);
    }

    private static String accessorName(String prefix, String fieldName) {
        int first = fieldName.codePointAt(0);
        return prefix + new String(Character.toChars(Character.toUpperCase(first)))
            + fieldName.substring(Character.charCount(first));
    }

    private static String mutableCellDescriptor(Type type) {
        return switch (type) {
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

    private static String lambdaLocalJvmDescriptor(Type type) {
        return switch (type) {
            case BYTE -> "B";
            case SHORT -> "S";
            case CHAR -> "C";
            case INT -> "I";
            case LONG -> "J";
            case FLOAT -> "F";
            case DOUBLE -> "D";
            case BOOL -> "Z";
            case STRING, NSTRING -> "Ljava/lang/String;";
            case FUNCTION, NFUNCTION -> "Ljava/util/function/IntUnaryOperator;";
            default -> "Ljava/lang/Object;";
        };
    }

    private static int primitiveArrayKind(String signature) { return PrimitiveCollectionTypes.kind(signature, "Массив"); }

    private static String primitiveSetterName(int kind) {
        return switch (kind) {
            case 1 -> "установить_целое32";
            case 2 -> "установить_целое64";
            case 3 -> "установить_дробное64";
            case 4 -> "установить_логическое";
            case 5 -> "установить_дробное32";
            case 6 -> "установить_байт";
            case 7 -> "установить_целое16";
            case 8 -> "установить_символ";
            default -> "установить";
        };
    }

    private static String primitiveGetterName(int kind) {
        return switch (kind) {
            case 1 -> "получить_целое32";
            case 2 -> "получить_целое64";
            case 3 -> "получить_дробное64";
            case 4 -> "получить_логическое";
            case 5 -> "получить_дробное32";
            case 6 -> "получить_байт";
            case 7 -> "получить_целое16";
            case 8 -> "получить_символ";
            default -> "получить";
        };
    }

    private static IrType widerNumeric(IrType a, IrType b) {
        if (a.kind() == IrType.Kind.DOUBLE || b.kind() == IrType.Kind.DOUBLE) return IrType.DOUBLE;
        if (a.kind() == IrType.Kind.FLOAT || b.kind() == IrType.Kind.FLOAT) return IrType.FLOAT;
        if (a.kind() == IrType.Kind.LONG || b.kind() == IrType.Kind.LONG) return IrType.LONG;
        return IrType.INT;
    }

    private static int javaPrimitiveAtype(JavaInterop.JavaType comp) {
        if (comp == JavaInterop.JavaType.BOOLEAN) return 4;
        if (comp == JavaInterop.JavaType.CHAR) return 5;
        if (comp == JavaInterop.JavaType.FLOAT) return 6;
        if (comp == JavaInterop.JavaType.DOUBLE) return 7;
        if (comp == JavaInterop.JavaType.BYTE) return 8;
        if (comp == JavaInterop.JavaType.SHORT) return 9;
        if (comp == JavaInterop.JavaType.INT) return 10;
        if (comp == JavaInterop.JavaType.LONG) return 11;
        return 10;
    }

    private static int javaArrayLoadOpcode(JavaInterop.JavaType comp) {
        if (!comp.isPrimitive()) return 50;
        if (comp == JavaInterop.JavaType.LONG) return 47;
        if (comp == JavaInterop.JavaType.FLOAT) return 48;
        if (comp == JavaInterop.JavaType.DOUBLE) return 49;
        if (comp == JavaInterop.JavaType.BOOLEAN || comp == JavaInterop.JavaType.BYTE) return 51;
        if (comp == JavaInterop.JavaType.CHAR) return 52;
        if (comp == JavaInterop.JavaType.SHORT) return 53;
        return 46;
    }

    private static int javaArrayStoreOpcode(JavaInterop.JavaType comp) {
        return javaArrayLoadOpcode(comp) + 33;
    }
}
