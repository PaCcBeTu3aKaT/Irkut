package irkut.interop;

import irkut.semantic.SemanticAnalyzer.Type;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

public final class JavaInterop {
    public record ResolvedConstructor(String owner, String descriptor, List<Class<?>> parameters,boolean expandedVarargs) {
        public Class<?> argumentType(int index) {
            return expandedVarargs && index >= parameters.size()-1 ? parameters.getLast().getComponentType() : parameters.get(index);
        }
        public boolean supportedArguments() {
            return expandedVarargs ? parameters.subList(0,parameters.size()-1).stream().allMatch(JavaInterop::supported)
                && JavaInterop.supported(parameters.getLast().getComponentType()) : JavaInterop.supported(parameters);
        }
    }
    public record ResolvedMethod(String owner, String name, String descriptor, boolean isStatic,
                                 boolean isInterface, List<Class<?>> parameters, Class<?> result,
                                 List<java.lang.reflect.Type> genericParameters,
                                 java.lang.reflect.Type genericResult,boolean expandedVarargs) {
        public Class<?> argumentType(int index) {
            return expandedVarargs && index >= parameters.size()-1 ? parameters.getLast().getComponentType() : parameters.get(index);
        }
        public java.lang.reflect.Type genericArgumentType(int index) {
            if(!expandedVarargs || index < parameters.size()-1)return genericParameters.get(index);
            java.lang.reflect.Type genericArray=genericParameters.getLast();
            if(genericArray instanceof java.lang.reflect.GenericArrayType array)return array.getGenericComponentType();
            if(genericArray instanceof Class<?> cls && cls.isArray())return cls.getComponentType();
            return Object.class;
        }
        public boolean supportedArguments() {
            return expandedVarargs ? parameters.subList(0,parameters.size()-1).stream().allMatch(JavaInterop::supported)
                && JavaInterop.supported(parameters.getLast().getComponentType()) : JavaInterop.supported(parameters);
        }
    }
    public record ResolvedField(String owner, String name, String descriptor, boolean isStatic, Class<?> result,
                                boolean isFinal) {}
    public enum Nullness { PLATFORM, NULLABLE, NONNULL, UNMARKED }
    public Nullness returnNullness(ResolvedMethod target) {
        if(target.result().isPrimitive())return Nullness.NONNULL;
        Class<?> owner=load(target.owner().replace('/','.'));
        if(owner==null)return Nullness.PLATFORM;
        Method found=null;
        for(Method candidate:owner.getDeclaredMethods())if(candidate.getName().equals(target.name()) &&
                methodDescriptor(candidate.getReturnType(),candidate.getParameterTypes()).equals(target.descriptor())) {
            found=candidate;break;
        }
        if(found==null)return Nullness.PLATFORM;
        Nullness explicit=explicitNullness(found.getAnnotatedReturnType().getAnnotations());
        if(explicit!=Nullness.PLATFORM)return explicit;
        for(Class<?> cls=found.getDeclaringClass();cls!=null;cls=cls.getEnclosingClass()) {
            Nullness scoped=scopeNullness(cls.getAnnotations());
            if(cls==found.getDeclaringClass()) {
                Nullness methodScoped=scopeNullness(found.getAnnotations());
                if(methodScoped!=Nullness.PLATFORM)return methodScoped==Nullness.UNMARKED?Nullness.PLATFORM:methodScoped;
            }
            if(scoped!=Nullness.PLATFORM)return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
        }
        Package pkg=found.getDeclaringClass().getPackage();
        if(pkg==null)return Nullness.PLATFORM;
        Nullness scoped=scopeNullness(pkg.getAnnotations());
        return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
    }
    public Nullness parameterNullness(ResolvedMethod target,int index) {
        Class<?> owner=load(target.owner().replace('/','.'));
        if(owner==null)return Nullness.PLATFORM;
        for(Method candidate:owner.getDeclaredMethods()) {
            if(!candidate.getName().equals(target.name()) ||
               !methodDescriptor(candidate.getReturnType(),candidate.getParameterTypes()).equals(target.descriptor()))continue;
            Class<?>[] params=candidate.getParameterTypes();
            int actualIndex=target.expandedVarargs()?Math.min(index,params.length-1):index;
            if(actualIndex<0 || actualIndex>=params.length)return Nullness.PLATFORM;
            if(params[actualIndex].isPrimitive())return Nullness.NONNULL;
            Nullness explicit=explicitNullness(candidate.getAnnotatedParameterTypes()[actualIndex].getAnnotations());
            if(explicit!=Nullness.PLATFORM)return explicit;
            return memberScopeNullness(candidate.getAnnotations(),candidate.getDeclaringClass());
        }
        return Nullness.PLATFORM;
    }
    public Nullness constructorParameterNullness(ResolvedConstructor target,int index) {
        Class<?> owner=load(target.owner().replace('/','.'));
        if(owner==null)return Nullness.PLATFORM;
        for(Constructor<?> candidate:owner.getDeclaredConstructors()) {
            if(!methodDescriptor(void.class,candidate.getParameterTypes()).equals(target.descriptor()))continue;
            Class<?>[] params=candidate.getParameterTypes();
            int actualIndex=target.expandedVarargs()?Math.min(index,params.length-1):index;
            if(actualIndex<0 || actualIndex>=params.length)return Nullness.PLATFORM;
            if(params[actualIndex].isPrimitive())return Nullness.NONNULL;
            Nullness explicit=explicitNullness(candidate.getAnnotatedParameterTypes()[actualIndex].getAnnotations());
            if(explicit!=Nullness.PLATFORM)return explicit;
            return memberScopeNullness(candidate.getAnnotations(),candidate.getDeclaringClass());
        }
        return Nullness.PLATFORM;
    }
    private Nullness memberScopeNullness(java.lang.annotation.Annotation[] memberAnnotations,Class<?> owner) {
        Nullness local=scopeNullness(memberAnnotations);
        if(local!=Nullness.PLATFORM)return local==Nullness.UNMARKED?Nullness.PLATFORM:local;
        for(Class<?> cls=owner;cls!=null;cls=cls.getEnclosingClass()) {
            Nullness scoped=scopeNullness(cls.getAnnotations());
            if(scoped!=Nullness.PLATFORM)return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
        }
        Package pkg=owner.getPackage();
        if(pkg==null)return Nullness.PLATFORM;
        Nullness scoped=scopeNullness(pkg.getAnnotations());
        return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
    }
    public Nullness fieldNullness(ResolvedField target) {
        if(target.result().isPrimitive())return Nullness.NONNULL;
        Class<?> owner=load(target.owner().replace('/','.'));
        if(owner==null)return Nullness.PLATFORM;
        Field field;
        try {field=owner.getDeclaredField(target.name());}
        catch(NoSuchFieldException exception){return Nullness.PLATFORM;}
        Nullness explicit=explicitNullness(field.getAnnotatedType().getAnnotations());
        if(explicit!=Nullness.PLATFORM)return explicit;
        for(Class<?> cls=owner;cls!=null;cls=cls.getEnclosingClass()) {
            Nullness scoped=scopeNullness(cls.getAnnotations());
            if(scoped!=Nullness.PLATFORM)return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
        }
        Package pkg=owner.getPackage();
        if(pkg==null)return Nullness.PLATFORM;
        Nullness scoped=scopeNullness(pkg.getAnnotations());
        return scoped==Nullness.UNMARKED?Nullness.PLATFORM:scoped;
    }
    private Nullness explicitNullness(java.lang.annotation.Annotation[] annotations) {
        for(var ann:annotations) {
            String name=ann.annotationType().getName();
            if(name.equals("org.jspecify.annotations.Nullable"))return Nullness.NULLABLE;
            if(name.equals("org.jspecify.annotations.NonNull"))return Nullness.NONNULL;
        }
        return Nullness.PLATFORM;
    }
    private Nullness scopeNullness(java.lang.annotation.Annotation[] annotations) {
        for(var ann:annotations) {
            String name=ann.annotationType().getName();
            if(name.equals("org.jspecify.annotations.NullUnmarked"))return Nullness.UNMARKED;
            if(name.equals("org.jspecify.annotations.NullMarked"))return Nullness.NONNULL;
        }
        return Nullness.PLATFORM;
    }

    private final ClassLoader loader;
    // Repeated calls to the same Java overload family otherwise rescan the
    // complete reflection method table. The cache belongs to one compilation.
    private record MethodKey(Class<?> owner,String name,boolean isStatic) {}
    private final java.util.Map<MethodKey,java.util.List<Method>> methodCandidates=new java.util.HashMap<>();
    private java.util.List<Method> candidates(Class<?> owner,String name,boolean requireStatic) {
        return methodCandidates.computeIfAbsent(new MethodKey(owner,name,requireStatic),key -> {
            java.util.List<Method> found=new java.util.ArrayList<>();
            for(Method candidate:key.owner().getMethods())
                if(candidate.getName().equals(key.name()) &&
                   Modifier.isStatic(candidate.getModifiers())==key.isStatic() &&
                   !candidate.isBridge() && !candidate.isSynthetic())found.add(candidate);
            return java.util.List.copyOf(found);
        });
    }
    public JavaInterop(ClassLoader loader) { this.loader = loader; }

    private static String stdlibAlias(String written) {
        String type=written;
        if(type.startsWith("иркут.мат."))type="иркут.математика."+type.substring("иркут.мат.".length());
        if(type.equals("иркут.математика.Мат"))type="иркут.математика.Математика";
        if(type.equals("иркут.время.Длит"))type="иркут.время.Длительность";
        if(type.equals("иркут.время.Давр"))type="иркут.время.ДатаВремя";
        return type;
    }
    public Class<?> resolve(String written, List<String> imports) {
        List<String> candidates = new ArrayList<>();
        if (written.indexOf('.') >= 0) candidates.add(written);
        else {
            for (String imp : imports) {
                if (imp.equals(written) || imp.endsWith("." + written)) candidates.add(imp);
                else if (imp.endsWith(".*")) candidates.add(imp.substring(0, imp.length() - 1) + written);
            }
            candidates.add("java.lang." + written);
        }
        Class<?> found = null;
        for (String candidate : candidates) {
            Class<?> type = load(stdlibAlias(candidate));
            if (type == null) continue;
            if (found != null && found != type)
                throw new IllegalArgumentException("Неоднозначное имя Java-класса: " + written + " (" + found.getName() + ", " + type.getName() + ")");
            found = type;
        }
        return found;
    }
    public Class<?> load(String name) {
        try { return Class.forName(name, false, loader); }
        catch (ClassNotFoundException | LinkageError exception) { return null; }
    }
    public ResolvedConstructor subclassConstructor(Class<?> target, List<Type> args, List<String> argClasses) {
        Constructor<?> chosen=null;int best=Integer.MAX_VALUE;boolean ambiguous=false;
        for(Constructor<?> ctor:target.getDeclaredConstructors()) {
            int modifier=ctor.getModifiers();
            if(!Modifier.isPublic(modifier) && !Modifier.isProtected(modifier))continue;
            int cost=score(ctor.getParameterTypes(),args,argClasses);
            if(cost<best){chosen=ctor;best=cost;ambiguous=false;}
            else if(cost!=Integer.MAX_VALUE && cost==best)ambiguous=true;
        }
        if(ambiguous)throw new IllegalArgumentException("Неоднозначный конструктор Java-родителя: "+target.getName());
        return chosen==null?null:new ResolvedConstructor(target.getName().replace('.','/'),
                methodDescriptor(void.class,chosen.getParameterTypes()),List.of(chosen.getParameterTypes()),false);
    }
    public ResolvedField inheritedProtectedField(Class<?> target,String name,boolean requireStatic) {
        for(Class<?> cls=target;cls!=null;cls=cls.getSuperclass()) {
            try {
                Field field=cls.getDeclaredField(name);
                if(!Modifier.isProtected(field.getModifiers()) || Modifier.isStatic(field.getModifiers())!=requireStatic)continue;
                return new ResolvedField(cls.getName().replace('.','/'),name,descriptor(field.getType()),
                        requireStatic,field.getType(),Modifier.isFinal(field.getModifiers()));
            } catch(NoSuchFieldException ignored) {}
        }
        return null;
    }
    public ResolvedMethod inheritedProtectedMethod(Class<?> target,String name,List<Type> args,List<String> classes) {
        Method chosen=null;int best=Integer.MAX_VALUE;boolean ambiguous=false;
        for(Class<?> cls=target;cls!=null;cls=cls.getSuperclass())for(Method method:cls.getDeclaredMethods()) {
            if(!method.getName().equals(name) || !Modifier.isProtected(method.getModifiers()) ||
                Modifier.isStatic(method.getModifiers()) || method.isBridge() || method.isSynthetic())continue;
            int cost=score(method.getParameterTypes(),args,classes);
            if(cost<best){chosen=method;best=cost;ambiguous=false;}
            else if(cost!=Integer.MAX_VALUE && cost==best)ambiguous=true;
        }
        if(ambiguous)throw new IllegalArgumentException("Неоднозначный защищённый метод Java-родителя: "+name);
        return chosen==null?null:new ResolvedMethod(chosen.getDeclaringClass().getName().replace('.','/'),name,
            methodDescriptor(chosen.getReturnType(),chosen.getParameterTypes()),false,false,
            List.of(chosen.getParameterTypes()),chosen.getReturnType(),List.of(chosen.getGenericParameterTypes()),
            chosen.getGenericReturnType(),false);
    }
    public ResolvedConstructor constructor(Class<?> target, List<Type> args, List<String> argClasses) {
        Constructor<?> chosen=null;
        boolean expanded=false;
        for(int phase=0;phase<3;phase++) {
            List<Constructor<?>> applicable=new ArrayList<>();
            for(Constructor<?> candidate:target.getConstructors()) {
                Class<?>[] formals=candidate.getParameterTypes();
                int score=phase<2?scorePhase(formals,args,argClasses,phase):
                    candidate.isVarArgs()?scoreVarargs(formals,args,argClasses):Integer.MAX_VALUE;
                if(score!=Integer.MAX_VALUE)applicable.add(candidate);
            }
            if(applicable.isEmpty())continue;
            for(Constructor<?> candidate:applicable) {
                boolean mostSpecific=true;
                for(Constructor<?> other:applicable) if(candidate!=other &&
                     compareParameterSpecificity(phase==2?expandedParameters(candidate.getParameterTypes(),args.size()):candidate.getParameterTypes(),
                                                 phase==2?expandedParameters(other.getParameterTypes(),args.size()):other.getParameterTypes())!=1) {
                    mostSpecific=false;break;
                }
                if(mostSpecific){chosen=candidate;break;}
            }
            if(chosen==null && applicable.size()==1)chosen=applicable.getFirst();
            if(chosen==null)throw new IllegalArgumentException("Неоднозначный Java-конструктор: "+target.getName());
            expanded=phase==2;
            break;
        }
        return chosen==null?null:new ResolvedConstructor(target.getName().replace('.','/'),
                methodDescriptor(void.class,chosen.getParameterTypes()),List.of(chosen.getParameterTypes()),expanded);
    }
    public ResolvedMethod method(Class<?> target, String name, boolean requireStatic, List<Type> args, List<String> argClasses) {
        Method chosen=null;
        boolean expanded=false;
        for(int phase=0;phase<3;phase++) {
            List<Method> applicable=new ArrayList<>();
            for(Method candidate:candidates(target,name,requireStatic)) {
                Class<?>[] formals=candidate.getParameterTypes();
                int score=phase<2?scorePhase(formals,args,argClasses,phase):
                    candidate.isVarArgs()?scoreVarargs(formals,args,argClasses):Integer.MAX_VALUE;
                if(score!=Integer.MAX_VALUE)applicable.add(candidate);
            }
            if(applicable.isEmpty())continue;
            for(Method candidate:applicable) {
                boolean mostSpecific=true;
                for(Method other:applicable)if(candidate!=other &&
                    (phase==2?compareParameterSpecificity(expandedParameters(candidate.getParameterTypes(),args.size()),
                             expandedParameters(other.getParameterTypes(),args.size())):compareSpecificity(candidate,other))!=1) {
                    mostSpecific=false;break;
                }
                if(mostSpecific){chosen=candidate;break;}
            }
            if(chosen==null && applicable.size()==1)chosen=applicable.getFirst();
            if(chosen==null)throw new IllegalArgumentException("Неоднозначная Java-перегрузка: "+target.getName()+"."+name);
            expanded=phase==2;
            break;
        }
        if(chosen==null)return null;
        Class<?> declared=chosen.getDeclaringClass();
        return new ResolvedMethod(declared.getName().replace('.','/'),name,
            methodDescriptor(chosen.getReturnType(),chosen.getParameterTypes()),requireStatic,
            declared.isInterface(),List.of(chosen.getParameterTypes()),chosen.getReturnType(),
            List.of(chosen.getGenericParameterTypes()),chosen.getGenericReturnType(),expanded);
    }
    private int scorePhase(Class<?>[] formals,List<Type> actuals,List<String> classes,int phase) {
        if(formals.length!=actuals.size())return Integer.MAX_VALUE;
        int cost=0;
        for(int i=0;i<formals.length;i++) {
            Type actual=actuals.get(i);
            if(phase==0 && (actual.base()==Type.INT || actual.base()==Type.LONG || actual.base()==Type.FLOAT ||
                    actual.base()==Type.DOUBLE || actual.base()==Type.BOOL) && !actual.nullable() &&
                    !formals[i].isPrimitive())return Integer.MAX_VALUE;
            int c=parameterScore(formals[i],actual,classes.get(i));
            if(c==Integer.MAX_VALUE)return c;
            cost+=c;
        }
        return cost;
    }
    private Class<?>[] expandedParameters(Class<?>[] formals,int arity) {
        if(formals.length==0 || !formals[formals.length-1].isArray())return formals;
        Class<?>[] result=new Class<?>[Math.max(formals.length,arity)];
        for(int i=0;i<result.length;i++)result[i]=i<formals.length-1?formals[i]:formals[formals.length-1].getComponentType();
        return result;
    }
    private int scoreVarargs(Class<?>[] params,List<Type> args,List<String> classes) {
        if(params.length==0 || !params[params.length-1].isArray() || args.size()<params.length-1)return Integer.MAX_VALUE;
        int total=0;
        for(int i=0;i<args.size();i++) {
            Class<?> formal=i<params.length-1?params[i]:params[params.length-1].getComponentType();
            int value=parameterScore(formal,args.get(i),classes.get(i));
            if(value==Integer.MAX_VALUE)return value;
            total+=value;
        }
        return total;
    }
    private int compareParameterSpecificity(Class<?>[] a,Class<?>[] b) {
        if(a.length!=b.length)return 0;
        boolean aBetter=false,bBetter=false;
        for(int i=0;i<a.length;i++) {
            if(a[i]==b[i])continue;
            if(a[i].isPrimitive() && b[i].isPrimitive()) {
                if(widens(a[i],b[i]))aBetter=true;
                else if(widens(b[i],a[i]))bBetter=true;
                else return 0;
            } else if(!a[i].isPrimitive() && !b[i].isPrimitive()) {
                if(b[i].isAssignableFrom(a[i]))aBetter=true;
                else if(a[i].isAssignableFrom(b[i]))bBetter=true;
                else return 0;
            } else return 0;
        }
        return aBetter && !bBetter?1:bBetter && !aBetter?-1:0;
    }
    private boolean widens(Class<?> from,Class<?> to) {
        if(from==to)return true;
        if(from==int.class)return to==long.class || to==float.class || to==double.class;
        if(from==long.class)return to==float.class || to==double.class;
        if(from==short.class)return to==int.class || to==long.class || to==float.class || to==double.class;
        if(from==byte.class)return to==short.class || to==int.class || to==long.class || to==float.class || to==double.class;
        if(from==float.class)return to==double.class;
        return false;
    }
    private int compareSpecificity(Method a,Method b) {
        if(b==null)return 1;
        int compared=compareParameterSpecificity(a.getParameterTypes(),b.getParameterTypes());
        if(compared!=0)return compared;
        if(b.getDeclaringClass().isAssignableFrom(a.getDeclaringClass()) && a.getDeclaringClass()!=b.getDeclaringClass())return 1;
        if(a.getDeclaringClass().isAssignableFrom(b.getDeclaringClass()) && a.getDeclaringClass()!=b.getDeclaringClass())return -1;
        return 0;
    }
    public ResolvedField field(Class<?> target, String name, boolean requireStatic) {
        try {
            Field field = target.getField(name);
            if (Modifier.isStatic(field.getModifiers()) != requireStatic) return null;
            return new ResolvedField(field.getDeclaringClass().getName().replace('.', '/'), name,
                    descriptor(field.getType()), requireStatic, field.getType(), Modifier.isFinal(field.getModifiers()));
        } catch (NoSuchFieldException exception) { return null; }
    }
    private int score(Class<?>[] params, List<Type> args, List<String> classes) {
        if (params.length != args.size()) return Integer.MAX_VALUE;
        int score = 0;
        for (int i = 0; i < params.length; i++) {
            int value = parameterScore(params[i], args.get(i), classes.get(i));
            if (value == Integer.MAX_VALUE) return value;
            score += value;
        }
        return score;
    }
    public int parameterScore(Class<?> dest, Type src, String srcClass) {
        if(src==Type.NULL) return dest.isPrimitive()?Integer.MAX_VALUE:8;
        if(src.nullable()) {
            if(dest.isPrimitive())return Integer.MAX_VALUE;
            Class<?> actual=switch(src.base()) {
                case INT -> Integer.class;
                case LONG -> Long.class;
                case FLOAT -> Float.class;
                case DOUBLE -> Double.class;
                case BOOL -> Boolean.class;
                case STRING -> String.class;
                case OBJECT -> srcClass==null ? Object.class:load(srcClass);
                default -> Object.class;
            };
            if(actual==null)return dest==Object.class?8:Integer.MAX_VALUE;
            return dest==actual?2:dest.isAssignableFrom(actual)?6:Integer.MAX_VALUE;
        }
        if (src == Type.INT) {
            if (dest == int.class) return 0;
            if (dest == long.class) return 1;
            if (dest == float.class) return 2;
            if (dest == double.class) return 2;
            if (dest == Integer.class) return 3;
            if (dest == Object.class || dest == Number.class) return 6;
            if(!dest.isPrimitive() && dest.isAssignableFrom(Integer.class))return 6;
        } else if (src == Type.LONG) {
            if (dest == long.class) return 0;
            if (dest == Long.class) return 3;
            if (dest == double.class) return 1;
            if (dest == float.class) return 1;
            if (dest == Object.class || dest == Number.class) return 6;
            if(!dest.isPrimitive() && dest.isAssignableFrom(Long.class))return 6;
        } else if (src == Type.FLOAT) {
            if (dest == float.class) return 0;
            if (dest == double.class) return 1;
            if (dest == Float.class) return 3;
            if (dest == Object.class || dest == Number.class) return 6;
            if (!dest.isPrimitive() && dest.isAssignableFrom(Float.class)) return 6;
        } else if (src == Type.DOUBLE) {
            if (dest == double.class) return 0;
            if (dest == Double.class) return 3;
            if (dest == Object.class || dest == Number.class) return 6;
            if(!dest.isPrimitive() && dest.isAssignableFrom(Double.class))return 6;
        } else if (src == Type.BOOL) {
            if (dest == boolean.class) return 0;
            if (dest == Boolean.class) return 3;
            if (dest == Object.class) return 6;
            if(!dest.isPrimitive() && dest.isAssignableFrom(Boolean.class))return 6;
        } else if (src == Type.STRING) {
            if (dest == String.class) return 0;
            if (!dest.isPrimitive() && dest.isAssignableFrom(String.class)) return 4;
        } else if (src == Type.OBJECT) {
            if (dest.isPrimitive()) return Integer.MAX_VALUE;
            Class<?> actual = srcClass == null ? null : load(srcClass);
            if (actual != null) return dest == actual ? 0 : dest.isAssignableFrom(actual) ? 4 : Integer.MAX_VALUE;
            if (dest == Object.class) return 4;
        }
        return Integer.MAX_VALUE;
    }
    public static Type type(Class<?> cls) {
        if (cls == void.class) return Type.VOID;
        if (cls == int.class || cls == byte.class || cls == short.class || cls == char.class) return Type.INT;
        if (cls == long.class) return Type.LONG;
        if (cls == double.class) return Type.DOUBLE;
        if (cls == float.class) return Type.FLOAT;
        if (cls == boolean.class) return Type.BOOL;
        if (cls == String.class) return Type.STRING;
        if (!cls.isPrimitive()) return Type.OBJECT;
        return null;
    }
    public static boolean supported(Class<?> cls) {return cls.isArray()?supported(cls.getComponentType()):type(cls)!=null;}
    public static boolean supported(List<Class<?>> params) {
        return params.stream().allMatch(JavaInterop::supported);
    }
    public static String descriptor(Class<?> cls) {
        if (cls == void.class) return "V";
        if (cls == boolean.class) return "Z";
        if (cls == byte.class) return "B";
        if (cls == short.class) return "S";
        if (cls == char.class) return "C";
        if (cls == int.class) return "I";
        if (cls == long.class) return "J";
        if (cls == float.class) return "F";
        if (cls == double.class) return "D";
        if (cls.isArray()) return cls.getName().replace('.', '/');
        return "L" + cls.getName().replace('.', '/') + ";";
    }
    public static String methodDescriptor(Class<?> result, Class<?>[] params) {
        StringBuilder out = new StringBuilder("(");
        for (Class<?> param : params) out.append(descriptor(param));
        return out.append(')').append(descriptor(result)).toString();
    }
}
