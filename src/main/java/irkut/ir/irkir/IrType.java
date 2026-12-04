package irkut.ir.irkir;

import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer;
import java.util.Objects;

/**
 * Единая система типов ИРК-IR (HIR / MIR / JVM-LIR).
 */
public record IrType(Kind kind, String descriptor, String className, boolean nullable, int slots,
                     SemanticAnalyzer.Type semanticType) {
    public enum Kind {
        VOID, BOOL, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE, STRING, OBJECT, FUNCTION, ARRAY, NULL
    }

    public static final IrType VOID = new IrType(Kind.VOID, "V", null, false, 0, SemanticAnalyzer.Type.VOID);
    public static final IrType BOOL = new IrType(Kind.BOOL, "Z", null, false, 1, SemanticAnalyzer.Type.BOOL);
    public static final IrType BYTE = new IrType(Kind.BYTE, "B", null, false, 1, SemanticAnalyzer.Type.BYTE);
    public static final IrType SHORT = new IrType(Kind.SHORT, "S", null, false, 1, SemanticAnalyzer.Type.SHORT);
    public static final IrType CHAR = new IrType(Kind.CHAR, "C", null, false, 1, SemanticAnalyzer.Type.CHAR);
    public static final IrType INT = new IrType(Kind.INT, "I", null, false, 1, SemanticAnalyzer.Type.INT);
    public static final IrType LONG = new IrType(Kind.LONG, "J", null, false, 2, SemanticAnalyzer.Type.LONG);
    public static final IrType FLOAT = new IrType(Kind.FLOAT, "F", null, false, 1, SemanticAnalyzer.Type.FLOAT);
    public static final IrType DOUBLE = new IrType(Kind.DOUBLE, "D", null, false, 2, SemanticAnalyzer.Type.DOUBLE);
    public static final IrType STRING = new IrType(Kind.STRING, "Ljava/lang/String;", "java.lang.String", false, 1, SemanticAnalyzer.Type.STRING);
    public static final IrType OBJECT = new IrType(Kind.OBJECT, "Ljava/lang/Object;", "java.lang.Object", false, 1, SemanticAnalyzer.Type.OBJECT);
    public static final IrType NULL = new IrType(Kind.NULL, "Ljava/lang/Object;", "java.lang.Object", true, 1, SemanticAnalyzer.Type.NULL);

    public IrType {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(descriptor);
    }

    public boolean isPrimitive() {
        return switch (kind) {
            case BOOL, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE -> !nullable;
            default -> false;
        };
    }

    public boolean isIntegral() {
        return !nullable && (kind == Kind.BYTE || kind == Kind.SHORT || kind == Kind.CHAR || kind == Kind.INT || kind == Kind.LONG);
    }

    public boolean isFloatingPoint() {
        return !nullable && (kind == Kind.FLOAT || kind == Kind.DOUBLE);
    }

    public boolean isReference() {
        return !isPrimitive() && kind != Kind.VOID;
    }

    public IrType asNullable() {
        if (nullable || kind == Kind.VOID || kind == Kind.NULL) return this;
        return switch (kind) {
            case BOOL -> new IrType(Kind.OBJECT, "Ljava/lang/Boolean;", "java.lang.Boolean", true, 1, SemanticAnalyzer.Type.NBOOL);
            case BYTE -> new IrType(Kind.OBJECT, "Ljava/lang/Byte;", "java.lang.Byte", true, 1, SemanticAnalyzer.Type.NBYTE);
            case SHORT -> new IrType(Kind.OBJECT, "Ljava/lang/Short;", "java.lang.Short", true, 1, SemanticAnalyzer.Type.NSHORT);
            case CHAR -> new IrType(Kind.OBJECT, "Ljava/lang/Character;", "java.lang.Character", true, 1, SemanticAnalyzer.Type.NCHAR);
            case INT -> new IrType(Kind.OBJECT, "Ljava/lang/Integer;", "java.lang.Integer", true, 1, SemanticAnalyzer.Type.NINT);
            case LONG -> new IrType(Kind.OBJECT, "Ljava/lang/Long;", "java.lang.Long", true, 1, SemanticAnalyzer.Type.NLONG);
            case FLOAT -> new IrType(Kind.OBJECT, "Ljava/lang/Float;", "java.lang.Float", true, 1, SemanticAnalyzer.Type.NFLOAT);
            case DOUBLE -> new IrType(Kind.OBJECT, "Ljava/lang/Double;", "java.lang.Double", true, 1, SemanticAnalyzer.Type.NDOUBLE);
            case STRING -> new IrType(Kind.STRING, "Ljava/lang/String;", "java.lang.String", true, 1, SemanticAnalyzer.Type.NSTRING);
            case FUNCTION -> new IrType(Kind.FUNCTION, descriptor, className, true, 1, SemanticAnalyzer.Type.NFUNCTION);
            default -> new IrType(kind, descriptor, className, true, 1, SemanticAnalyzer.Type.NOBJECT);
        };
    }

    public static IrType ofObject(String className, boolean nullable) {
        SemanticAnalyzer.Type st = nullable ? SemanticAnalyzer.Type.NOBJECT : SemanticAnalyzer.Type.OBJECT;
        if (className == null || className.isEmpty() || "java.lang.Object".equals(className)) {
            return new IrType(Kind.OBJECT, "Ljava/lang/Object;", "java.lang.Object", nullable, 1, st);
        }
        if (className.startsWith("[")) {
            return new IrType(Kind.ARRAY, className.replace('.', '/'), className, nullable, 1, st);
        }
        return new IrType(Kind.OBJECT, "L" + className.replace('.', '/') + ";", className, nullable, 1, st);
    }

    public static IrType fromJavaType(JavaInterop.JavaType jt) {
        if (jt == null || jt == JavaInterop.JavaType.VOID) return VOID;
        if (jt == JavaInterop.JavaType.BOOLEAN) return BOOL;
        if (jt == JavaInterop.JavaType.BYTE) return BYTE;
        if (jt == JavaInterop.JavaType.SHORT) return SHORT;
        if (jt == JavaInterop.JavaType.CHAR) return CHAR;
        if (jt == JavaInterop.JavaType.INT) return INT;
        if (jt == JavaInterop.JavaType.LONG) return LONG;
        if (jt == JavaInterop.JavaType.FLOAT) return FLOAT;
        if (jt == JavaInterop.JavaType.DOUBLE) return DOUBLE;
        if ("java.lang.String".equals(jt.getName())) return STRING;
        return ofObject(jt.getName(), false);
    }

    public static IrType fromSemantic(SemanticAnalyzer.Type type, String className) {
        if (type == null) return VOID;
        return switch (type) {
            case VOID -> VOID;
            case BOOL -> BOOL;
            case BYTE -> BYTE;
            case SHORT -> SHORT;
            case CHAR -> CHAR;
            case INT -> INT;
            case LONG -> LONG;
            case FLOAT -> FLOAT;
            case DOUBLE -> DOUBLE;
            case STRING -> STRING;
            case NSTRING -> new IrType(Kind.STRING, "Ljava/lang/String;", "java.lang.String", true, 1, type);
            case NULL -> NULL;
            case FUNCTION -> new IrType(Kind.FUNCTION, "Ljava/util/function/IntUnaryOperator;", "java.util.function.IntUnaryOperator", false, 1, type);
            case NFUNCTION -> new IrType(Kind.FUNCTION, "Ljava/util/function/IntUnaryOperator;", "java.util.function.IntUnaryOperator", true, 1, type);
            case NBOOL -> new IrType(Kind.OBJECT, "Ljava/lang/Boolean;", "java.lang.Boolean", true, 1, type);
            case NBYTE -> new IrType(Kind.OBJECT, "Ljava/lang/Byte;", "java.lang.Byte", true, 1, type);
            case NSHORT -> new IrType(Kind.OBJECT, "Ljava/lang/Short;", "java.lang.Short", true, 1, type);
            case NCHAR -> new IrType(Kind.OBJECT, "Ljava/lang/Character;", "java.lang.Character", true, 1, type);
            case NINT -> new IrType(Kind.OBJECT, "Ljava/lang/Integer;", "java.lang.Integer", true, 1, type);
            case NLONG -> new IrType(Kind.OBJECT, "Ljava/lang/Long;", "java.lang.Long", true, 1, type);
            case NFLOAT -> new IrType(Kind.OBJECT, "Ljava/lang/Float;", "java.lang.Float", true, 1, type);
            case NDOUBLE -> new IrType(Kind.OBJECT, "Ljava/lang/Double;", "java.lang.Double", true, 1, type);
            case OBJECT -> ofObject(className, false);
            case NOBJECT -> ofObject(className, true);
        };
    }

    @Override
    public String toString() {
        return switch (kind) {
            case VOID -> "void";
            case BOOL -> nullable ? "bool?" : "bool";
            case BYTE -> nullable ? "i8?" : "i8";
            case SHORT -> nullable ? "i16?" : "i16";
            case CHAR -> nullable ? "u16?" : "u16";
            case INT -> nullable ? "i32?" : "i32";
            case LONG -> nullable ? "i64?" : "i64";
            case FLOAT -> nullable ? "f32?" : "f32";
            case DOUBLE -> nullable ? "f64?" : "f64";
            case STRING -> nullable ? "str?" : "str";
            case NULL -> "null";
            case FUNCTION -> nullable ? "fn?" : "fn";
            case ARRAY -> (className != null ? className : descriptor) + (nullable ? "?" : "");
            case OBJECT -> (className != null ? className : "Object") + (nullable ? "?" : "");
        };
    }
}
