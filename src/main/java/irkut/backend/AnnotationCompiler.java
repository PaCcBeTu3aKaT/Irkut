package irkut.backend;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.lexer.Token;
import irkut.source.DiagnosticException;
import java.lang.annotation.ElementType;
import java.lang.annotation.RetentionPolicy;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attribute;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.attribute.AnnotationDefaultAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Компилятор Java-аннотаций поверх JDK 27 ClassModel (без динамической загрузки классов и reflection).
 */
public final class AnnotationCompiler {
    private final JavaInterop interop;

    public AnnotationCompiler(ClassLoader loader) {
        this.interop = new JavaInterop(loader);
    }

    public JavaInterop.Nullness returnNullness(JavaInterop.ResolvedMethod method) {
        return interop.returnNullness(method);
    }

    public JavaInterop.Nullness fieldNullness(JavaInterop.ResolvedField field) {
        return interop.fieldNullness(field);
    }

    public List<JvmClassEmitter.AnnotationInfo> compile(List<Ast.AnnotationUse> syntax, List<String> imports,
                                                    String file, ElementType placement) {
        Map<JavaInterop.JavaType, List<JvmClassEmitter.AnnotationInfo>> grouped = new LinkedHashMap<>();
        Map<JavaInterop.JavaType, Token> firstTokens = new LinkedHashMap<>();
        for (Ast.AnnotationUse annotation : syntax) {
            Token token = annotation.token();
            JavaInterop.JavaType type;
            try {
                type = interop.resolve(annotation.typeName(), imports);
            } catch (IllegalArgumentException exception) {
                throw fail(token, file, exception.getMessage());
            }
            if (type == null || !type.isAnnotation() || type.model() == null) {
                throw fail(token, file, "Неизвестная Java-аннотация: " + annotation.typeName());
            }
            ClassModel model = type.model();
            Set<ElementType> allowedTargets = readTarget(model);
            if (allowedTargets != null && !allowedTargets.contains(placement)) {
                throw fail(token, file, "Аннотация " + type.getName() + " неприменима к " + placement);
            }
            Map<String, MethodModel> elementMethods = new LinkedHashMap<>();
            for (MethodModel mm : model.methods()) {
                if ((mm.flags().flagsMask() & 0x0001) != 0 && (mm.flags().flagsMask() & 0x0008) == 0) {
                    elementMethods.put(mm.methodName().stringValue(), mm);
                }
            }
            Map<String, Object> values = new LinkedHashMap<>();
            for (Map.Entry<String, Object> element : annotation.values().entrySet()) {
                MethodModel mm = elementMethods.get(element.getKey());
                if (mm == null) {
                    throw fail(token, file, "Неизвестный элемент аннотации: " + element.getKey());
                }
                JavaInterop.JavaType returnType = interop.loadDescriptor(mm.methodTypeSymbol().returnType().descriptorString());
                values.put(element.getKey(), constant(element.getValue(), returnType, imports, token, file));
            }
            for (MethodModel mm : elementMethods.values()) {
                String elemName = mm.methodName().stringValue();
                if (!values.containsKey(elemName) && !hasAnnotationDefault(mm)) {
                    throw fail(token, file, "Отсутствует обязательный элемент аннотации: " + elemName);
                }
            }
            RetentionPolicy policy = readRetention(model);
            JvmClassEmitter.AnnotationInfo info = new JvmClassEmitter.AnnotationInfo(
                type.descriptor(), Map.copyOf(values), policy == RetentionPolicy.RUNTIME);
            firstTokens.putIfAbsent(type, token);
            grouped.computeIfAbsent(type, k -> new ArrayList<>()).add(info);
        }
        List<JvmClassEmitter.AnnotationInfo> result = new ArrayList<>();
        for (Map.Entry<JavaInterop.JavaType, List<JvmClassEmitter.AnnotationInfo>> entry : grouped.entrySet()) {
            JavaInterop.JavaType type = entry.getKey();
            List<JvmClassEmitter.AnnotationInfo> items = entry.getValue();
            if (items.size() == 1) {
                RetentionPolicy policy = readRetention(type.model());
                if (policy != RetentionPolicy.SOURCE) result.add(items.getFirst());
            } else {
                Token token = firstTokens.get(type);
                String containerDescriptor = readRepeatableContainer(type.model());
                if (containerDescriptor == null) {
                    throw fail(token, file, "Аннотация не поддерживает повторение (@Repeatable): " + type.getName());
                }
                JavaInterop.JavaType container = interop.loadDescriptor(containerDescriptor);
                if (container == null || container.model() == null) {
                    throw fail(token, file, "Не найдена контейнерная аннотация: " + containerDescriptor);
                }
                Set<ElementType> containerTargets = readTarget(container.model());
                if (containerTargets != null && !containerTargets.contains(placement)) {
                    throw fail(token, file, "Контейнерная аннотация " + container.getName() + " неприменима к " + placement);
                }
                RetentionPolicy containerPolicy = readRetention(container.model());
                if (containerPolicy != RetentionPolicy.SOURCE) {
                    result.add(new JvmClassEmitter.AnnotationInfo(
                        container.descriptor(),
                        Map.of("value", List.copyOf(items)),
                        containerPolicy == RetentionPolicy.RUNTIME));
                }
            }
        }
        return List.copyOf(result);
    }

    private static boolean hasAnnotationDefault(MethodModel mm) {
        for (Attribute<?> attr : mm.attributes()) {
            if (attr instanceof AnnotationDefaultAttribute) return true;
        }
        return false;
    }

    private static List<Annotation> allAnnotations(ClassModel model) {
        List<Annotation> list = new ArrayList<>();
        for (Attribute<?> attr : model.attributes()) {
            if (attr instanceof RuntimeVisibleAnnotationsAttribute rva) list.addAll(rva.annotations());
            else if (attr instanceof RuntimeInvisibleAnnotationsAttribute ria) list.addAll(ria.annotations());
        }
        return list;
    }

    private static Set<ElementType> readTarget(ClassModel model) {
        for (Annotation ann : allAnnotations(model)) {
            if ("Ljava/lang/annotation/Target;".equals(ann.className().stringValue())) {
                Set<ElementType> targets = new LinkedHashSet<>();
                for (AnnotationElement el : ann.elements()) {
                    if ("value".equals(el.name().stringValue()) && el.value() instanceof AnnotationValue.OfArray arr) {
                        for (AnnotationValue item : arr.values()) {
                            if (item instanceof AnnotationValue.OfEnum en) {
                                targets.add(ElementType.valueOf(en.constantName().stringValue()));
                            }
                        }
                    }
                }
                return targets;
            }
        }
        return null;
    }

    private static RetentionPolicy readRetention(ClassModel model) {
        for (Annotation ann : allAnnotations(model)) {
            if ("Ljava/lang/annotation/Retention;".equals(ann.className().stringValue())) {
                for (AnnotationElement el : ann.elements()) {
                    if ("value".equals(el.name().stringValue()) && el.value() instanceof AnnotationValue.OfEnum en) {
                        return RetentionPolicy.valueOf(en.constantName().stringValue());
                    }
                }
            }
        }
        return RetentionPolicy.CLASS;
    }

    private static String readRepeatableContainer(ClassModel model) {
        for (Annotation ann : allAnnotations(model)) {
            if ("Ljava/lang/annotation/Repeatable;".equals(ann.className().stringValue())) {
                for (AnnotationElement el : ann.elements()) {
                    if ("value".equals(el.name().stringValue()) && el.value() instanceof AnnotationValue.OfClass cls) {
                        return cls.className().stringValue();
                    }
                }
            }
        }
        return null;
    }

    private Object constant(Object input, JavaInterop.JavaType expected, List<String> imports, Token at, String file) {
        if (expected == null) throw fail(at, file, "Неизвестный тип элемента аннотации");
        if (expected.isArray()) {
            List<?> items = input instanceof List<?> list ? list : List.of(input);
            List<Object> converted = new ArrayList<>();
            for (Object item : items) converted.add(constant(item, expected.getComponentType(), imports, at, file));
            return List.copyOf(converted);
        }
        if ("java.lang.Class".equals(expected.getName())) {
            String rawName;
            if (input instanceof Ast.ClassLiteral lit) rawName = lit.typeName;
            else {
                String className = qualified(input);
                if (className == null || (!className.endsWith(".class") && !className.endsWith(".класс")))
                    throw fail(at, file, "Ожидается литерал класса Имя.class");
                rawName = className.substring(0, className.lastIndexOf('.'));
            }
            JavaInterop.JavaType cls = resolveAnnotationClass(rawName, imports);
            if (cls == null) throw fail(at, file, "Java-класс для аннотации не найден: " + rawName);
            return new JvmClassEmitter.ClassRefValue(cls.descriptor());
        }
        if (expected.isEnum()) {
            String enumConstant = qualified(input);
            if (enumConstant == null) throw fail(at, file, "Ожидается константа Java enum");
            String constantName = enumConstant.substring(enumConstant.lastIndexOf('.') + 1);
            if (!interop.hasEnumConstant(expected, constantName)) {
                throw fail(at, file, "Нет такой enum-константы: " + constantName);
            }
            return new JvmClassEmitter.EnumRefValue(expected.descriptor(), constantName);
        }
        if (!(input instanceof Ast.Expr expression)) throw fail(at, file, "Недопустимое значение аннотации");
        Object value;
        if (expression instanceof Ast.Literal literal) value = literal.value;
        else if (expression instanceof Ast.Unary unary && unary.operator.equals("-") && unary.value instanceof Ast.Literal literal &&
                (literal.value instanceof BigInteger || literal.value instanceof Double || literal.value instanceof Float)) {
            value = literal.value instanceof BigInteger integer ? integer.negate() :
                    literal.value instanceof Float f ? -f : -((Double) literal.value);
        } else throw fail(at, file, "Значение аннотации должно быть константой");

        if ("java.lang.String".equals(expected.getName()) && value instanceof String) return value;
        if (expected == JavaInterop.JavaType.BOOLEAN && value instanceof Boolean) return value;
        if (expected == JavaInterop.JavaType.CHAR && value instanceof Character) return value;
        if (value instanceof BigInteger number) {
            try {
                if (expected == JavaInterop.JavaType.INT) return number.intValueExact();
                if (expected == JavaInterop.JavaType.LONG) return number.longValueExact();
                if (expected == JavaInterop.JavaType.SHORT) return number.shortValueExact();
                if (expected == JavaInterop.JavaType.BYTE) return number.byteValueExact();
                if (expected == JavaInterop.JavaType.CHAR && number.signum() >= 0 && number.compareTo(BigInteger.valueOf(65535)) <= 0)
                    return (char) number.intValue();
                if (expected == JavaInterop.JavaType.FLOAT) return number.floatValue();
                if (expected == JavaInterop.JavaType.DOUBLE) return number.doubleValue();
            } catch (ArithmeticException exception) {
                throw fail(at, file, "Число выходит за пределы типа аннотации");
            }
        }
        if (value instanceof Float number) {
            if (expected == JavaInterop.JavaType.FLOAT) return number;
            if (expected == JavaInterop.JavaType.DOUBLE) return number.doubleValue();
        }
        if (value instanceof Double number) {
            if (expected == JavaInterop.JavaType.DOUBLE) return number;
            if (expected == JavaInterop.JavaType.FLOAT) return number.floatValue();
        }
        throw fail(at, file, "Недопустимый тип значения аннотации: требуется " + expected.getName());
    }

    private JavaInterop.JavaType resolveAnnotationClass(String rawName, List<String> imports) {
        int dims = 0;
        String base = rawName;
        while (base.endsWith("[]")) {
            dims++;
            base = base.substring(0, base.length() - 2);
        }
        JavaInterop.JavaType cls = switch (base) {
            case "байт" -> JavaInterop.JavaType.BYTE;
            case "целое16" -> JavaInterop.JavaType.SHORT;
            case "символ" -> JavaInterop.JavaType.CHAR;
            case "целое32" -> JavaInterop.JavaType.INT;
            case "целое64" -> JavaInterop.JavaType.LONG;
            case "дробное32" -> JavaInterop.JavaType.FLOAT;
            case "дробное64" -> JavaInterop.JavaType.DOUBLE;
            case "логическое" -> JavaInterop.JavaType.BOOLEAN;
            case "ничего" -> JavaInterop.JavaType.VOID;
            case "строка" -> interop.load("java.lang.String");
            default -> interop.resolve(base, imports);
        };
        if (cls == null) return null;
        while (dims-- > 0) {
            if (cls == JavaInterop.JavaType.VOID) return null;
            cls = cls.arrayType();
        }
        return cls;
    }

    private String qualified(Object expression) {
        if (expression instanceof Ast.Name name) return name.name;
        if (expression instanceof Ast.Member member) {
            String prefix = qualified(member.object);
            return prefix == null ? null : prefix + "." + member.name;
        }
        return null;
    }

    private DiagnosticException fail(Token token, String file, String message) {
        return new DiagnosticException("ИРК-АНН-0001", file, token.startByte(), token.endByte(), token.line(), token.column(), message);
    }
}
