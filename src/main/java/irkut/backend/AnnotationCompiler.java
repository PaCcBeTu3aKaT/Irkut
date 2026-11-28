package irkut.backend;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.source.DiagnosticException;
import irkut.lexer.Token;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AnnotationCompiler {
    private final JavaInterop interop;
    public AnnotationCompiler(ClassLoader loader){this.interop=new JavaInterop(loader);}
    public JavaInterop.Nullness returnNullness(JavaInterop.ResolvedMethod method) {
        return interop.returnNullness(method);
    }
    public JavaInterop.Nullness fieldNullness(JavaInterop.ResolvedField field) {
        return interop.fieldNullness(field);
    }

    public List<ClassFile.AnnotationInfo> compile(List<Ast.AnnotationUse> syntax,List<String> imports,
                                                    String file,ElementType placement) {
        List<ClassFile.AnnotationInfo> result=new ArrayList<>();
        java.util.Set<String> used=new java.util.HashSet<>();
        for(Ast.AnnotationUse annotation:syntax) {
            Token token=annotation.token();
            Class<?> type;
            try {type=interop.resolve(annotation.typeName(),imports);}
            catch(IllegalArgumentException exception) {throw fail(token,file,exception.getMessage());}
            if(type==null || !type.isAnnotation())throw fail(token,file,"Неизвестная Java-аннотация: "+annotation.typeName());
            if(!used.add(type.getName()))throw fail(token,file,"Повторение Java-аннотации пока не поддерживается: "+type.getName());
            Target target=type.getAnnotation(Target.class);
            if(target!=null) {
                boolean valid=false;
                for(ElementType expected:target.value())if(expected==placement)valid=true;
                if(!valid)throw fail(token,file,"Аннотация "+type.getName()+" неприменима к "+placement);
            }
            Map<String,Object> values=new LinkedHashMap<>();
            for(Map.Entry<String,Object> element:annotation.values().entrySet()) {
                Method method;
                try {method=type.getDeclaredMethod(element.getKey());}
                catch(NoSuchMethodException exception) {throw fail(token,file,"Неизвестный элемент аннотации: "+element.getKey());}
                values.put(element.getKey(),constant(element.getValue(),method.getReturnType(),token,file));
            }
            for(Method method:type.getDeclaredMethods())if(!values.containsKey(method.getName()) &&
                    method.getDefaultValue()==null)throw fail(token,file,"Отсутствует обязательный элемент аннотации: "+method.getName());
            Retention retention=type.getAnnotation(Retention.class);
            RetentionPolicy policy=retention==null?RetentionPolicy.CLASS:retention.value();
            if(policy!=RetentionPolicy.SOURCE)result.add(new ClassFile.AnnotationInfo(
                    JavaInterop.descriptor(type),Map.copyOf(values),policy==RetentionPolicy.RUNTIME));
        }
        return List.copyOf(result);
    }

    private Object constant(Object input,Class<?> expected,Token at,String file) {
        if(expected.isArray()) {
            List<?> items=input instanceof List<?> list?list:List.of(input);
            List<Object> converted=new ArrayList<>();
            for(Object item:items)converted.add(constant(item,expected.getComponentType(),at,file));
            return List.copyOf(converted);
        }
        if(expected==Class.class) {
            String className=qualified(input);
            if(className==null || !className.endsWith(".class"))throw fail(at,file,"Ожидается литерал класса Имя.class");
            Class<?> cls=interop.resolve(className.substring(0,className.length()-6),List.of());
            if(cls==null)throw fail(at,file,"Java-класс для аннотации не найден: "+className);
            return cls;
        }
        if(expected.isEnum()) {
            String enumConstant=qualified(input);
            if(enumConstant==null)throw fail(at,file,"Ожидается константа Java enum");
            String constant=enumConstant.substring(enumConstant.lastIndexOf('.')+1);
            try {
                @SuppressWarnings({"unchecked", "rawtypes"})
                Enum<?> value=Enum.valueOf((Class)expected,constant);
                return value;
            } catch(IllegalArgumentException exception) {
                throw fail(at,file,"Нет такой enum-константы: "+constant);
            }
        }
        if(!(input instanceof Ast.Expr expression))throw fail(at,file,"Недопустимое значение аннотации");
        Object value;
        if(expression instanceof Ast.Literal literal)value=literal.value;
        else if(expression instanceof Ast.Unary unary && unary.operator.equals("-") && unary.value instanceof Ast.Literal literal &&
                (literal.value instanceof BigInteger || literal.value instanceof Double)) {
            value=literal.value instanceof BigInteger integer?integer.negate():-((Double)literal.value);
        } else throw fail(at,file,"Значение аннотации должно быть константой");
        if(expected==String.class && value instanceof String)return value;
        if(expected==boolean.class && value instanceof Boolean)return value;
        if(value instanceof BigInteger number) {
            try {
                if(expected==int.class)return number.intValueExact();
                if(expected==long.class)return number.longValueExact();
                if(expected==short.class)return number.shortValueExact();
                if(expected==byte.class)return number.byteValueExact();
                if(expected==char.class && number.signum()>=0 && number.compareTo(BigInteger.valueOf(65535))<=0)
                    return (char)number.intValue();
                if(expected==float.class)return number.floatValue();
                if(expected==double.class)return number.doubleValue();
            }catch(ArithmeticException exception){throw fail(at,file,"Число выходит за пределы типа аннотации");}
        }
        if(value instanceof Double number) {
            if(expected==double.class)return number;
            if(expected==float.class)return number.floatValue();
        }
        throw fail(at,file,"Недопустимый тип значения аннотации: требуется "+expected.getTypeName());
    }
    private String qualified(Object expression) {
        if(expression instanceof Ast.Name name)return name.name;
        if(expression instanceof Ast.Member member) {
            String prefix=qualified(member.object);
            return prefix==null?null:prefix+"."+member.name;
        }
        return null;
    }
    private DiagnosticException fail(Token token,String file,String message) {
        return new DiagnosticException("ИРК-АНН-0001",file,token.startByte(),token.endByte(),token.line(),token.column(),message);
    }
}
