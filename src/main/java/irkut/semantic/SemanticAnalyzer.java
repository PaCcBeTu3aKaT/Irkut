package irkut.semantic;

import irkut.ast.Ast;
import irkut.lexer.Token;
import irkut.interop.JavaInterop;
import irkut.source.DiagnosticException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.LinkedHashMap;

public final class SemanticAnalyzer {
    public enum Type {
        BYTE("B", 1), SHORT("S", 1), CHAR("C", 1), INT("I", 1), LONG("J", 2), FLOAT("F", 1), DOUBLE("D", 2), STRING("Ljava/lang/String;", 1), BOOL("Z", 1), FUNCTION("Ljava/util/function/IntUnaryOperator;", 1), OBJECT("Ljava/lang/Object;", 1), VOID("V", 0),
        NULL("Ljava/lang/Object;", 1), NBYTE("Ljava/lang/Byte;", 1), NSHORT("Ljava/lang/Short;", 1), NCHAR("Ljava/lang/Character;", 1),
        NINT("Ljava/lang/Integer;",1), NLONG("Ljava/lang/Long;",1), NFLOAT("Ljava/lang/Float;",1),
        NDOUBLE("Ljava/lang/Double;",1), NBOOL("Ljava/lang/Boolean;",1),
        NSTRING("Ljava/lang/String;",1), NOBJECT("Ljava/lang/Object;",1), NFUNCTION("Ljava/util/function/IntUnaryOperator;",1);
        public final String descriptor;
        public final int slots;
        Type(String descriptor, int slots) { this.descriptor = descriptor; this.slots = slots; }
        public boolean numeric() { return this == BYTE || this == SHORT || this == INT || this == LONG || this == FLOAT || this == DOUBLE; }
        public boolean integral() { return this == BYTE || this == SHORT || this == CHAR || this == INT || this == LONG; }
        public boolean nullable() { return this==NBYTE||this==NSHORT||this==NCHAR||this==NINT||this==NLONG||this==NFLOAT||this==NDOUBLE||this==NBOOL||this==NSTRING||this==NOBJECT||this==NFUNCTION; }
        public boolean reference() {return this==STRING||this==OBJECT||this==FUNCTION||nullable()||this==NULL;}
        public Type base() {return switch(this) {case NBYTE->BYTE;case NSHORT->SHORT;case NCHAR->CHAR;case NINT->INT;case NLONG->LONG;case NFLOAT->FLOAT;case NDOUBLE->DOUBLE;case NBOOL->BOOL;case NSTRING->STRING;case NOBJECT->OBJECT;case NFUNCTION->FUNCTION;default->this;};}
        public Type asNullable() {return switch(this) {case BYTE->NBYTE;case SHORT->NSHORT;case CHAR->NCHAR;case INT->NINT;case LONG->NLONG;case FLOAT->NFLOAT;case DOUBLE->NDOUBLE;case BOOL->NBOOL;case STRING->NSTRING;case OBJECT->NOBJECT;case FUNCTION->NFUNCTION;default->this;};}
    }

    public static final class Symbol {
        public final String name;
        public final Type type;
        public final boolean mutable;
        public final int slot;
        public final String className;
        public String genericType;
        public boolean narrowedFromNullable;
        public boolean narrowedCast;
        public boolean mutableCapture;
        public boolean declaredUninitialized;
        int[] scienceDimension;
        public Symbol flowSource;
        public Symbol(String name, Type type, boolean mutable, int slot) {
            this(name, type, mutable, slot, null);
        }
        public Symbol(String name, Type type, boolean mutable, int slot, String className) {
            this.name = name; this.type = type; this.mutable = mutable;
            this.slot = slot; this.className = className;
        }
    }

    public static final class FunctionSymbol {
        public final Ast.Function syntax;
        public final List<Type> parameters;
        public String ownerClass;
        public boolean publicAccess;
        public boolean protectedAccess;
        public boolean staticMember;
        public String returnClass;
        public String genericReturn;
        public String resolvedReturnName;
        public Type returnType;
        public List<Symbol> locals = List.of();
        public int maxLocals;
        public Symbol returnTemp;
        public String regionContract="";
        public String defaultRegionContract="";
        public String defaultRegionMasks="";
        public boolean hasDefaults() {
            return syntax.parameters.stream().anyMatch(param -> param.defaultValue != null);
        }
        public int maskCount() { return (parameters.size() + 31) / 32; }
        public String defaultName() { return "$irk$default$" + syntax.name; }
        public String defaultDescriptor() {
            StringBuilder desc = new StringBuilder("(");
            for (Type type : parameters) desc.append(type.descriptor);
            desc.append("I".repeat(maskCount()));
            return desc.append(')').append(returnType.descriptor).toString();
        }
        public int parameterSlots() { return parameters.stream().mapToInt(p -> p.slots).sum(); }
        public boolean analyzing;
        public boolean analyzed;
        public FunctionSymbol(Ast.Function syntax, List<Type> parameters, Type returnType) {
            this.syntax = syntax;
            this.publicAccess = syntax.publicAccess;
            this.protectedAccess=syntax.protectedAccess;this.staticMember=syntax.staticMember;
            this.parameters = List.copyOf(parameters);
            this.returnType = returnType;
        }
        public String descriptor() {
            StringBuilder desc = new StringBuilder("(");
            for (Type type : parameters) desc.append(type.descriptor);
            return desc.append(')').append(returnType.descriptor).toString();
        }
    }

    public static final class FieldSymbol {
        public final String ownerClass;
        public final String name;
        public final Type type;
        public final String className;
        public String genericType;
        public String resolvedTypeName;
        public final boolean property;
        public final boolean mutable;
        public final boolean publicAccess;
        public final boolean protectedAccess;
        public final boolean staticMember;
        public final Ast.Field syntax;
        public FunctionSymbol getter;
        public FunctionSymbol setter;
        public FieldSymbol(String ownerClass, Ast.Field syntax, Type type, String className) {
            this.ownerClass = ownerClass; this.syntax = syntax; this.name = syntax.name;
            this.type = type; this.className = className; this.genericType = null; this.property = syntax.property;
            this.mutable = syntax.mutable;
            this.publicAccess = syntax.publicAccess;
            this.protectedAccess=syntax.protectedAccess;this.staticMember=syntax.staticMember;
        }
    }
    public record EnumEntryInit(Ast.EnumEntry entry, FunctionSymbol constructor, irkut.ir.InvocationPlan invocation) {}
    public static final class ClassSymbol {
        public final Ast.Klass syntax;
        public final java.util.Map<String, FieldSymbol> fields = new java.util.LinkedHashMap<>();
        public final java.util.Map<String, List<FunctionSymbol>> methods = new java.util.LinkedHashMap<>();
        public FunctionSymbol constructor;
        public final List<FunctionSymbol> constructors = new ArrayList<>();
        public final List<EnumEntryInit> enumEntryInits = new ArrayList<>();
        public ClassSymbol parent;
        public JavaInterop.JavaType externalParent;
        public JavaInterop.ResolvedConstructor externalSuperConstructor;
        public final List<JavaInterop.JavaType> externalInterfaces = new ArrayList<>();
        public final List<ClassSymbol> interfaces = new ArrayList<>();
        public final List<Bridge> bridges = new ArrayList<>();
        public final List<Ast.Lambda> lambdas = new ArrayList<>();
        public final List<Symbol> instanceInitializerTemps = new ArrayList<>();
        public final List<Symbol> staticInitializerTemps = new ArrayList<>();
        public List<Symbol> anonymousCaptures = List.of();
        public FunctionSymbol anonymousSuperCtor;
        public boolean anonymousSuperHasOmissions;
        public JavaInterop.ResolvedConstructor anonymousJavaSuperCtor;
        public ClassSymbol(Ast.Klass syntax) { this.syntax = syntax; }
    }
    public record Bridge(FunctionSymbol implementation,FunctionSymbol erased) {}
    public record Result(Ast.Program program, List<Symbol> symbols, int maxLocals,
                         List<FunctionSymbol> functions, List<Ast.Lambda> lambdas,
                         List<ClassSymbol> classes) {}

    private final String file;
    private final JavaInterop interop;
    private String entryModule = "";
    private List<String> entryImports = List.of();
    private java.util.List<String> importsNow() {
        if (currentClass != null) return currentClass.syntax.imports;
        if (currentFunction != null) return currentFunction.syntax.imports;
        return entryImports;
    }
    private String sourceNow() {
        if(currentClass!=null && currentClass.syntax.sourceFile!=null) return currentClass.syntax.sourceFile;
        if(currentFunction!=null && currentFunction.syntax.sourceFile!=null)return currentFunction.syntax.sourceFile;
        return file;
    }
    private String moduleNow() {
        if (currentClass != null) return currentClass.syntax.module;
        if (currentFunction != null) return currentFunction.syntax.module;
        return entryModule;
    }
    private String canonicalClass(String name,Token token) {
        if(name==null)return null;
        String sam=switch(name){
            case "()->ничего" -> "java.lang.Runnable";
            case "()->целое32" -> "java.util.function.IntSupplier";
            case "(целое32)->ничего" -> "java.util.function.IntConsumer";
            case "(целое32,целое32)->целое32" -> "java.util.function.IntBinaryOperator";
            default -> null;
        };
        if(sam!=null)return sam;
        if(name.endsWith("?"))name=name.substring(0,name.length()-1);
        if(name.endsWith("[]")) {
            String element=canonicalClass(name.substring(0,name.length()-2),token);
            if(element==null)return null;
            if(element.startsWith("["))return "["+element;
            return switch(element) {
                case "байт" -> "[B";case "целое16" -> "[S";case "символ" -> "[C";
                case "целое32" -> "[I";case "целое64" -> "[J";
                case "дробное32" -> "[F";case "дробное64" -> "[D";
                case "логическое" -> "[Z";
                default -> "[L"+element+";";
            };
        }
        if(name.startsWith("["))return name;
        if(java.util.Set.of("байт","целое16","символ","целое32","целое64","дробное32","дробное64","логическое").contains(name))return name;
        if(name.equals("строка"))return "java.lang.String";
        name=GenericTypes.raw(name);
        if(typeVariable(name))return erasedBound(name,token);
        ClassSymbol cls=ownClass(name,token);
        if(cls!=null)return cls.syntax.name;
        JavaInterop.JavaType external=javaClass(name,token);
        return external==null?name:external.getName();
    }
    private ClassSymbol ownClass(String name, Token token) {
        ClassSymbol cls = classes.get(name);
        if(cls==null)for(ClassSymbol candidate:classes.values())
            if(candidate.syntax.enclosingName!=null && (candidate.syntax.name.replace('$','.').equals(name) ||
                 (candidate.syntax.module+"."+candidate.syntax.name.replace('$','.')).equals(name))) {cls=candidate;break;}
        if (cls == null && name.indexOf('.')>=0) for (ClassSymbol test : classes.values())
            if ((test.syntax.module.isEmpty() ? test.syntax.name : test.syntax.module+"."+test.syntax.name).equals(name)) {cls=test;break;}
        if (cls == null) return null;
        if(cls.syntax.enclosingName!=null && !cls.syntax.publicAccess &&
                (currentClass==null || !(currentClass.syntax.name.equals(cls.syntax.enclosingName) ||
                 currentClass.syntax.name.startsWith(cls.syntax.enclosingName+"$"))))
            fail(token,"ИРК-ДОСТ-0001","Вложенный класс приватный: "+name);
        if(cls.syntax.moduleInternal && !cls.syntax.module.equals(moduleNow()))
            fail(token,"ИРК-ДОСТ-0002","Внутренний тип недоступен из другого модуля: "+name);
        if(!cls.syntax.module.equals(moduleNow())) {
            String moduleName=cls.syntax.module;
            String nested=cls.syntax.name.replace('$','.');
            String outer=nested.split("\\.")[0];
            if(!name.equals(moduleName+"."+nested) &&
               !importsNow().contains(moduleName+"."+nested) &&
               !importsNow().contains(moduleName+"."+outer) &&
               !importsNow().contains(moduleName+"."+cls.syntax.name) &&
               !importsNow().contains(moduleName+".*"))
                fail(token,"ИРК-ИМЯ-0001","Класс другого модуля требует подключить: "+moduleName+"."+nested);
        }
        return cls;
    }
    private JavaInterop.JavaType javaClass(String name, Token token) {
        try {
            JavaInterop.JavaType found=interop.resolve(GenericTypes.raw(name), importsNow());
            if(found!=null && (found.getModifiers() & 0x0001) == 0 &&
                    !found.getPackageName().equals(moduleNow()))
                fail(token,"ИРК-ДОСТ-0002","Недоступный из другого JVM-пакета класс: "+found.getName());
            if (found != null) {
                var metadata = interop.readIrkutMetadata(found.getName());
                if (metadata.isPresent() && metadata.get().moduleInternal() && !metadata.get().module().equals(moduleNow()))
                    fail(token,"ИРК-ДОСТ-0002","Внутренний класс другого модуля: "+found.getName());
            }
            return found;
        } catch (IllegalArgumentException exc) { fail(token, "ИРК-ИМЯ-0003", exc.getMessage()); return null; }
    }
    private <T> T resolveJava(Token token, java.util.function.Supplier<T> supplier) {
        try { return supplier.get(); }
        catch (IllegalArgumentException exc) {fail(token,"ИРК-JVM-0002",exc.getMessage());return null;}
    }

    private List<Map<String, Symbol>> scopes = new ArrayList<>();
    private List<Symbol> symbols = new ArrayList<>();
    private final Map<String, List<FunctionSymbol>> functions = new HashMap<>();
    private final List<FunctionSymbol> functionOrder = new ArrayList<>();
    private final List<Ast.Lambda> lambdaOrder = new ArrayList<>();
    private FunctionSymbol currentFunction;
    private ClassSymbol currentClass;
    private final Map<String, ClassSymbol> classes = new java.util.LinkedHashMap<>();
    private int anonClassSeq;
    private List<Type> returnTypes;
    private boolean hasCleanup;
    private java.util.List<String> returnClasses;
    private java.util.List<String> returnGenerics;
    private java.util.Set<String> activeTypeParameters() {
        java.util.Set<String> params=new java.util.LinkedHashSet<>();
        if(currentClass!=null)params.addAll(currentClass.syntax.typeParameters);
        if(currentFunction!=null)params.addAll(currentFunction.syntax.typeParameters);
        return params;
    }
    private boolean typeVariable(String name) { return activeTypeParameters().contains(name); }
    private String boundOf(String name) {
        if(currentFunction!=null && currentFunction.syntax.typeBounds.containsKey(name))
            return currentFunction.syntax.typeBounds.get(name);
        if(currentClass!=null) return currentClass.syntax.typeBounds.get(name);
        return null;
    }
    private String erasedBound(String name,Token token) {
        String declared=boundOf(name);
        if(declared==null)return "java.lang.Object";
        ClassSymbol own=ownClassSilent(declared);
        if(own!=null)return own.syntax.name;
        JavaInterop.JavaType external=javaClass(declared,token);
        if(external==null)fail(token,"ИРК-ОБОБ-0004","Неизвестная граница типа: "+declared);
        return external.getName();
    }
    private java.util.Map<String,String> validateBounds(List<String> parameters,java.util.Map<String,String> bounds,Token token) {
        java.util.Map<String,String> resolved=new java.util.LinkedHashMap<>();
        for(String name:parameters) {
            String bound=bounds.get(name);
            if(bound==null)continue;
            GenericTypes.Reference ref=GenericTypes.parse(bound);
            if(ref.nullable() || !ref.args().isEmpty() || parameters.contains(ref.name())
                    || java.util.Set.of("байт","целое16","символ","целое32","целое64","дробное32","дробное64","логическое","ничего").contains(ref.name()))
                fail(token,"ИРК-ОБОБ-0004","Граница должна быть именем ссылочного класса или интерфейса: "+bound);
            ClassSymbol own=ownClassSilent(ref.name());
            JavaInterop.JavaType java=javaClass(ref.name(),token);
            if(own==null && java==null)
                fail(token,"ИРК-ОБОБ-0004","Неизвестная граница типа: "+bound);
            resolved.put(name,own==null?java.getName():own.syntax.name);
        }
        return java.util.Map.copyOf(resolved);
    }
    private JavaInterop.JavaType boxedArgument(String canonical,Token token) {
        return switch(canonical) {
            case "байт" -> interop.load("java.lang.Byte");
            case "целое16" -> interop.load("java.lang.Short");
            case "символ" -> interop.load("java.lang.Character");
            case "целое32" -> interop.load("java.lang.Integer");
            case "целое64" -> interop.load("java.lang.Long");
            case "дробное64" -> interop.load("java.lang.Double");
            case "дробное32" -> interop.load("java.lang.Float");
            case "логическое" -> interop.load("java.lang.Boolean");
            case "строка" -> interop.load("java.lang.String");
            default -> javaClass(GenericTypes.raw(canonical),token);
        };
    }
    private boolean boundAccepts(String supplied,String expected,Token token) {
        if(supplied==null || supplied.endsWith("?"))return false;
        String source=GenericTypes.raw(supplied);
        String bound=GenericTypes.raw(expected);
        if(typeVariable(source)) {
            String sourceBound=boundOf(source);
            return sourceBound==null ? bound.equals("java.lang.Object") || bound.equals("Object")
                : boundAccepts(sourceBound,expected,token);
        }
        ClassSymbol ownBound=ownClassSilent(bound);
        ClassSymbol ownValue=ownClassSilent(source);
        if(ownBound!=null) {
            return ownValue!=null && isSubclass(ownValue,ownBound.syntax.name,new java.util.HashSet<>());
        }
        JavaInterop.JavaType expectedClass=javaClass(bound,token);
        JavaInterop.JavaType actualClass=boxedArgument(source,token);
        return expectedClass!=null && actualClass!=null && interop.isAssignable(expectedClass,actualClass);
    }
    private boolean satisfiesBounds(List<String> params,java.util.Map<String,String> constraints,
                                    java.util.Map<String,String> bindings,Token token) {
        for(String name:params) {
            String concrete=bindings.get(name);
            if(concrete==null)return false;
            String bound=constraints.get(name);
            if(bound!=null && !boundAccepts(concrete,bound,token))return false;
        }
        return true;
    }
    private final java.util.Map<Ast.Parameter,String> resolvedParameterNames = new java.util.IdentityHashMap<>();
    private String parameterName(Ast.Parameter parameter) {
        return resolvedParameterNames.getOrDefault(parameter, parameter.typeName);
    }
    private String returnName(FunctionSymbol function) {
        return function.resolvedReturnName != null ? function.resolvedReturnName : function.syntax.declaredReturnType;
    }
    private String fieldName(FieldSymbol field) {
        return field.resolvedTypeName != null ? field.resolvedTypeName : field.syntax.declaredType;
    }
    private String resolveSignatureName(String declared, Token token) {
        if (declared == null) return null;
        if (declared.endsWith("?")) return resolveSignatureName(declared.substring(0,declared.length()-1),token)+"?";
        if (declared.endsWith("[]")) return resolveSignatureName(declared.substring(0,declared.length()-2),token)+"[]";
        if (declared.startsWith("(") || declared.startsWith("[") || typeVariable(declared) ||
            java.util.Set.of("байт","целое16","символ","целое32","целое64","дробное32","дробное64","логическое","строка","ничего").contains(declared)) return declared;
        GenericTypes.Reference ref = GenericTypes.parse(declared);
        String name = ref.name();
        if (!typeVariable(name)) {
            ClassSymbol own = ownClass(name,token);
            if (own != null) name = own.syntax.module.isEmpty() ? own.syntax.name : own.syntax.module+"."+own.syntax.name;
            else {
                JavaInterop.JavaType external = javaClass(name,token);
                if (external != null) name = external.getName();
            }
        }
        if (ref.args().isEmpty()) return name;
        return name+"<"+String.join(",",ref.args().stream().map(a -> resolveSignatureName(a.canonical(),token)).toList())+">";
    }
    private String typeSignature(String declared) {
        if(declared==null)return null;
        GenericTypes.Reference parsed=GenericTypes.parse(declared);
        if(typeVariable(parsed.name()) && parsed.args().isEmpty())return declared;
        return GenericTypes.collectionSignature(declared);
    }
    private String substitute(String declared, java.util.Map<String,String> bindings) {
        if(declared==null || bindings.isEmpty())return declared;
        GenericTypes.Reference ref=GenericTypes.parse(declared);
        String base=bindings.get(ref.name());
        if(base!=null && ref.args().isEmpty())return base+(ref.nullable()?"?":"");
        if(ref.args().isEmpty())return declared;
        return ref.name()+"<"+String.join(",",ref.args().stream().map(a->substitute(a.canonical(),bindings)).toList())+">"+(ref.nullable()?"?":"");
    }
    private java.util.Map<String,String> classBindings(String genericType,ClassSymbol cls,Token token) {
        java.util.Map<String,String> bindings=new java.util.LinkedHashMap<>();
        if(cls==null || cls.syntax.typeParameters.isEmpty())return bindings;
        GenericTypes.Reference ref=genericType==null?null:GenericTypes.parse(genericType);
        if(ref==null || ref.args().size()!=cls.syntax.typeParameters.size()) {
            if(currentClass==cls) {
                for(String param:cls.syntax.typeParameters)bindings.put(param,param);
                return bindings;
            }
            fail(token,"ИРК-ОБОБ-0001","Обобщённый класс требует параметры типа: "+cls.syntax.name);
        }
        for(int i=0;i<cls.syntax.typeParameters.size();i++)bindings.put(cls.syntax.typeParameters.get(i),ref.args().get(i).canonical());
        return bindings;
    }
    private java.util.Map<String,String> inheritedBindings(String receiverGeneric,ClassSymbol receiver,
                                                               ClassSymbol declared,Token token) {
        if(declared==null || receiver==null)return java.util.Map.of();
        return inheritedBindingsRec(receiver,declared,classBindings(receiverGeneric,receiver,token),
                token,new java.util.HashSet<>());
    }
    private java.util.Map<String,String> inheritedBindingsRec(ClassSymbol receiver,ClassSymbol declared,
                    java.util.Map<String,String> bindings,Token token,java.util.Set<String> seen) {
        if(receiver==declared)return bindings;
        if(!seen.add(receiver.syntax.name))return java.util.Map.of();
        if(receiver.parent!=null) {
            var next=classBindings(substitute(receiver.syntax.parent,bindings),receiver.parent,token);
            var found=inheritedBindingsRec(receiver.parent,declared,next,token,new java.util.HashSet<>(seen));
            if(!found.isEmpty() || receiver.parent==declared)return found;
        }
        for(int i=0;i<receiver.interfaces.size();i++) {
            ClassSymbol it=receiver.interfaces.get(i);
            var next=classBindings(substitute(receiver.syntax.interfaces.get(i),bindings),it,token);
            var found=inheritedBindingsRec(it,declared,next,token,new java.util.HashSet<>(seen));
            if(!found.isEmpty() || it==declared)return found;
        }
        return java.util.Map.of();
    }
    private String specializedSignature(FunctionSymbol method,ClassSymbol owner,Token token) {
        java.util.Map<String,String> bindings=inheritedBindings(null,owner,classes.get(method.ownerClass),token);
        StringBuilder result=new StringBuilder(method.syntax.name).append('(');
        for(Ast.Parameter p:method.syntax.parameters)result.append(substitute(p.typeName,bindings)).append(';');
        return result.append(')').toString();
    }
    private void registerBridge(ClassSymbol cls,FunctionSymbol concrete,FunctionSymbol erased) {
        if(concrete.staticMember || erased.staticMember)return;
        for(Bridge b:cls.bridges)if(b.erased().syntax.name.equals(erased.syntax.name) && exactMethodDescriptor(b.erased()).equals(exactMethodDescriptor(erased)))return;
        cls.bridges.add(new Bridge(concrete,erased));
    }
    private int nextSlot = 1;
    private FieldSymbol initializingStaticField;
    private void checkStaticInitializationOrder(FieldSymbol target,Token location) {
        if(initializingStaticField==null || target==null || !target.staticMember ||
           !target.ownerClass.equals(initializingStaticField.ownerClass))return;
        ClassSymbol cls=classes.get(target.ownerClass);
        java.util.List<String> ordered=new java.util.ArrayList<>(cls.fields.keySet());
        if(ordered.indexOf(target.name)>=ordered.indexOf(initializingStaticField.name))
            fail(location,"ИРК-ИНИЦ-0801","Общее поле читается до инициализации: "+target.name);
    }
    private boolean canAccess(String declaringClass,boolean publicly,boolean protectedAccess,Ast.Expr receiver) {
        if(publicly)return true;
        ClassSymbol declared=classes.get(declaringClass);
        if(protectedAccess && declared!=null && moduleNow().equals(declared.syntax.module))return true;
        if(currentClass==null)return false;
        if(currentClass.syntax.name.equals(declaringClass))return true;
        if(currentClass.syntax.name.startsWith(declaringClass+"$"))return true;
        if(declaringClass.startsWith(currentClass.syntax.name+"$"))return true;
        if(!protectedAccess || declared==null)return false;
        if(!isSubclass(currentClass,declaringClass,new java.util.HashSet<>()))return false;
        if(receiver==null || receiver instanceof Ast.Name n && (n.name.equals("это")||n.name.equals("родитель")))return true;
        if(receiver instanceof Ast.Name n && n.staticClass!=null)return true;
        return receiver.className!=null && isSubclass(ownClassSilent(receiver.className),currentClass.syntax.name,new java.util.HashSet<>());
    }
    private String classReceiverText(Ast.Expr receiver) {
        if(receiver instanceof Ast.Name name)return name.name;
        if(receiver instanceof Ast.Member member && !member.safe) {
            String parent=classReceiverText(member.object);
            return parent==null?null:parent+"."+member.name;
        }
        return null;
    }
    private Ast.Name classReceiverRoot(Ast.Expr receiver) {
        if(receiver instanceof Ast.Name name)return name;
        if(receiver instanceof Ast.Member member)return classReceiverRoot(member.object);
        return null;
    }
    private ClassSymbol classReceiver(Ast.Expr receiver) {
        Ast.Name root=classReceiverRoot(receiver);
        if(root==null || lookupIfPresent(root.name)!=null ||
           (currentClass!=null && resolveField(currentClass,root.name)!=null))return null;
        String text=classReceiverText(receiver);
        ClassSymbol found=text==null?null:ownClass(text,receiver.token);
        if(found!=null) {
            receiver.type=Type.OBJECT;receiver.className=found.syntax.name;
            if(receiver instanceof Ast.Name name)name.staticClass=found.syntax.name;
        }
        return found;
    }
    private JavaInterop.JavaType javaClassReceiver(Ast.Expr receiver) {
        Ast.Name root=classReceiverRoot(receiver);
        if(root==null || lookupIfPresent(root.name)!=null ||
           (currentClass!=null && resolveField(currentClass,root.name)!=null))return null;
        String text=classReceiverText(receiver);
        if(text==null)return null;
        JavaInterop.JavaType found=javaClass(text,receiver.token);
        if(found!=null) {
            receiver.type=Type.OBJECT;receiver.className=found.getName();
            if(receiver instanceof Ast.Name name)name.javaClass=found.getName();
        }
        return found;
    }
    private String arrayClassInternal(String typeName, Token token) {
        if (typeName.endsWith("[]")) {
            String elem = typeName.substring(0, typeName.length() - 2);
            if (elem.endsWith("[]")) return "[" + arrayClassInternal(elem, token);
            return switch (elem) {
                case "байт" -> "[B";
                case "целое16" -> "[S";
                case "символ" -> "[C";
                case "целое32" -> "[I";
                case "целое64" -> "[J";
                case "дробное32" -> "[F";
                case "дробное64" -> "[D";
                case "логическое" -> "[Z";
                case "строка" -> "[Ljava/lang/String;";
                default -> {
                    ClassSymbol own = ownClass(elem, token);
                    if (own != null) {
                        String internal = (own.syntax.module.isEmpty() ? "" : own.syntax.module.replace('.', '/') + "/") + own.syntax.name;
                        yield "[L" + internal + ";";
                    }
                    JavaInterop.JavaType ext = javaClass(elem, token);
                    if (ext == null) fail(token, "ИРК-ТИП-0601", "Неизвестный тип в литерале класса: " + typeName);
                    yield "[L" + ext.getName().replace('.', '/') + ";";
                }
            };
        }
        return null;
    }
    private Type resolveClassLiteral(String typeName, Token token, Ast.Expr target) {
        String primOwner = switch (typeName) {
            case "байт" -> "java/lang/Byte";
            case "целое16" -> "java/lang/Short";
            case "символ" -> "java/lang/Character";
            case "целое32" -> "java/lang/Integer";
            case "целое64" -> "java/lang/Long";
            case "дробное32" -> "java/lang/Float";
            case "дробное64" -> "java/lang/Double";
            case "логическое" -> "java/lang/Boolean";
            case "ничего" -> "java/lang/Void";
            default -> null;
        };
        String jvmInternal = null;
        String genericArg = null;
        if (primOwner != null) {
            genericArg = primOwner.replace('/', '.');
        } else if (typeName.equals("строка")) {
            jvmInternal = "java/lang/String";
            genericArg = "java.lang.String";
        } else if (typeName.endsWith("[]")) {
            jvmInternal = arrayClassInternal(typeName, token);
            genericArg = jvmInternal.replace('/', '.');
        } else {
            ClassSymbol own = ownClass(typeName, token);
            if (own != null) {
                jvmInternal = (own.syntax.module.isEmpty() ? "" : own.syntax.module.replace('.', '/') + "/") + own.syntax.name;
                genericArg = own.syntax.name;
            } else {
                JavaInterop.JavaType ext = javaClass(typeName, token);
                if (ext == null) fail(token, "ИРК-ТИП-0601", "Неизвестный тип в литерале класса: " + typeName);
                jvmInternal = ext.getName().replace('.', '/');
                genericArg = ext.getName();
            }
        }
        if (target instanceof Ast.ClassLiteral cls) {
            cls.jvmInternal = jvmInternal;
            cls.primitiveOwner = primOwner;
        } else if (target instanceof Ast.Member mem) {
            mem.classLiteralJvm = jvmInternal;
            mem.primitiveClassOwner = primOwner;
        }
        target.type = Type.OBJECT;
        target.className = "java.lang.Class";
        target.genericType = genericArg == null ? null : "java.lang.Class<" + genericArg + ">";
        target.platformNullable = false;
        return Type.OBJECT;
    }

    private int loopDepth;

    public SemanticAnalyzer(String file) { this(file, Thread.currentThread().getContextClassLoader()); }
    public SemanticAnalyzer(String file, ClassLoader loader) { this(file, loader, false); }
    public SemanticAnalyzer(String file, ClassLoader loader, boolean strictMetadata) {
        this.file = file;
        this.interop = new JavaInterop(loader, strictMetadata);
        this.interop.setSourceSubtypeChecker((javaParam, irkutClassName) -> isSourceAssignableToJava(irkutClassName, javaParam));
    }
    private boolean isSourceAssignableToJava(String irkutClassName, JavaInterop.JavaType javaParam) {
        if (irkutClassName == null) return false;
        ClassSymbol cls = ownClassSilent(irkutClassName);
        while (cls != null) {
            if (cls.externalParent != null && interop.isAssignable(javaParam, cls.externalParent)) return true;
            for (JavaInterop.JavaType extIface : cls.externalInterfaces) {
                if (interop.isAssignable(javaParam, extIface)) return true;
            }
            for (ClassSymbol iface : cls.interfaces) {
                if (isSourceAssignableToJava(iface.syntax.name, javaParam)) return true;
            }
            cls = cls.parent;
        }
        return false;
    }

    public Result analyze(Ast.Program program) {
        entryModule = program.module();
        entryImports = program.imports();
        scopes.add(new HashMap<>());
        for (Ast.Stmt stmt : program.statements()) {
            if (stmt instanceof Ast.Klass klass) {
                if (classes.putIfAbsent(klass.name, new ClassSymbol(klass)) != null)
                    fail(klass.token, "ИРК-ИМЯ-0002", "Повторное объявление класса: " + klass.name);
            }
        }
        resolveHierarchy();
        for (ClassSymbol cls : classes.values()) {
            currentClass = cls;
            cls.syntax.resolvedBounds=validateBounds(cls.syntax.typeParameters,cls.syntax.typeBounds,cls.syntax.token);
        }
        for (ClassSymbol cls : classes.values()) {
            currentClass = cls;
            if (cls.syntax.interfaceType && cls.syntax.methods.stream().anyMatch(m->m.staticMember))
                fail(cls.syntax.token,"ИРК-РЕАЛ-0001","Общие методы интерфейса пока не поддерживаются");
            if (cls.syntax.interfaceType && (!cls.syntax.fields.isEmpty() || !cls.syntax.constructors.isEmpty()))
                fail(cls.syntax.token,"ИРК-ООП-0001","Интерфейс не может содержать поля или конструкторы в текущем профиле");
            if (cls.syntax.enumType) {
                cls.externalParent = interop.load("java.lang.Enum");
                for (Ast.EnumEntry entry : cls.syntax.enumEntries) {
                    Ast.Field synthField = new Ast.Field(entry.token(), entry.name(), false, false, cls.syntax.name, null);
                    synthField.publicAccess = true;
                    synthField.staticMember = true;
                    FieldSymbol sym = new FieldSymbol(cls.syntax.name, synthField, Type.OBJECT, cls.syntax.name);
                    if (cls.fields.putIfAbsent(entry.name(), sym) != null)
                        fail(entry.token(), "ИРК-ИМЯ-0002", "Повторная константа перечисления: " + entry.name());
                    synthField.symbol = sym;
                }
            }
            for (Ast.Field field : cls.syntax.fields) {
                if(field.staticMember && field.init==null && !field.computed())
                    fail(field.token,"ИРК-ИНИЦ-0801","Общее поле требует инициализатор: "+field.name);
                Type type = field.declaredType == null ? literalOrNewType(field.init) : typeOf(field.declaredType, field.token);
                String className = type.base() == Type.OBJECT ? canonicalClass(field.declaredType == null && field.init instanceof Ast.NewObject obj ? obj.name : field.declaredType,field.token) : null;
                if (type == Type.VOID || type==Type.NULL) fail(field.token, "ИРК-ТИП-0601", "Тип поля требует конкретное объявление");
                FieldSymbol sym = new FieldSymbol(cls.syntax.name, field, type, className);
                sym.resolvedTypeName=resolveSignatureName(field.declaredType,field.token);
                sym.genericType=typeSignature(sym.resolvedTypeName);
                if (cls.fields.putIfAbsent(field.name, sym) != null)
                    fail(field.token, "ИРК-ИМЯ-0002", "Повторное поле: " + field.name);
                field.symbol = sym;
            }
        }
        for (ClassSymbol cls : classes.values()) {
            currentClass=cls;
            for(var annotation:cls.syntax.annotations) {
                if(!annotation.typeName().equals("ФиксированныйМассив") && !annotation.typeName().equals("иркут.память.ФиксированныйМассив"))continue;
                var type=interop.resolve(annotation.typeName(),cls.syntax.imports);
                if(type==null || !type.getName().equals("иркут.память.ФиксированныйМассив"))continue;
                if(!cls.syntax.denseType)fail(annotation.token(),"ИРК-ПАМ-0003","ФиксированныйМассив применяется только к структуре");
                FieldSymbol first=null;
                for(var field:cls.fields.values())if(field.syntax.denseComponent) {
                    if(first==null)first=field;
                    else if(first.type!=field.type || !java.util.Objects.equals(first.className,field.className))
                        fail(field.syntax.token,"ИРК-ПАМ-0003","Фиксированный массив требует одинаковые типы элементов");
                }
            }
            if(cls.syntax.denseType)validateDenseLayout(cls,new java.util.LinkedHashSet<>());
        }
        for (ClassSymbol cls : classes.values()) {
            currentClass = cls;
            for (Ast.Function method : cls.syntax.methods) {
                method.ownerClass = cls.syntax.name;
                register(method, cls.methods);
            }
            if (cls.syntax.enumType) {
                registerEnumSyntheticMethods(cls);
            }
            for (Ast.Function ctor : cls.syntax.constructors) {
                ctor.ownerClass = cls.syntax.name;
                FunctionSymbol ctorSym = register(ctor, cls.methods);
                cls.constructors.add(ctorSym);
                if (cls.constructor == null) cls.constructor = ctorSym;
            }
            checkConstructorInitialization(cls);
            checkAccessorCollisions(cls);
            if(cls.parent!=null)for(FieldSymbol own:cls.fields.values())if(resolveField(cls.parent,own.name)!=null)
                fail(own.syntax.token,"ИРК-ООП-0002","Повторное имя унаследованного поля или свойства: "+own.name);
            for (FieldSymbol field : cls.fields.values()) if (field.syntax.computed()) {
                if (field.syntax.getter != null) {
                    Ast.Function fn=field.syntax.getter; fn.ownerClass=cls.syntax.name;
                    field.getter=register(fn,new java.util.LinkedHashMap<>());
                    if (field.getter.returnType!=field.type) fail(fn.token,"ИРК-ТИП-0601","Тип получить не совпадает с типом свойства");
                }
                if (field.syntax.setter != null) {
                    Ast.Function fn=field.syntax.setter; fn.ownerClass=cls.syntax.name;
                    field.setter=register(fn,new java.util.LinkedHashMap<>());
                    if(field.setter.parameters.size()!=1 || field.setter.parameters.get(0)!=field.type ||
                            field.setter.returnType!=Type.VOID)
                        fail(fn.token,"ИРК-ТИП-0601","Тип установить не совпадает с типом свойства");
                }
            }
        }
        currentClass = null;
        for (Ast.Stmt stmt : program.statements()) {
            if (stmt instanceof Ast.Function function) {currentFunction = new FunctionSymbol(function,List.of(),null); register(function, functions); currentFunction=null;}
        }
        for (int i = 0; i < functionOrder.size(); i++) ensureAnalyzed(functionOrder.get(i));
        validateOverridesAndContracts();
        for (ClassSymbol cls : new ArrayList<>(classes.values())) {
            if (cls.syntax.anonymousType) continue;
            currentClass = cls;
            if (cls.syntax.enumType) {
                analyzeEnumEntries(cls);
            }
            for (Ast.Field field : cls.syntax.fields) {
                if (field.init == null) continue;
                initializingStaticField=field.staticMember?field.symbol:null;
                if(field.init instanceof Ast.ListLiteral list)list.expectedType=field.declaredType;
                int symbolCountBefore=symbols.size();
                if (!field.staticMember) {
                    Map<String, Symbol> initScope = new HashMap<>();
                    initScope.put("это", new Symbol("это", Type.OBJECT, false, 0, cls.syntax.name));
                    scopes.add(initScope);
                }
                try {
                    Type from = analyzeWithTarget(field.init, field.declaredType, field.token);
                    (field.staticMember?cls.staticInitializerTemps:cls.instanceInitializerTemps)
                            .addAll(symbols.subList(symbolCountBefore,symbols.size()));
                    from=contextualFloatLiteral(field.init,from,field.symbol.type,field.token);
                    checkPlatform(field.init, field.symbol.type);
                    if (!assignable(from, field.symbol.type) || !classesCompatible(field.init.className, field.symbol.className) || !genericAssignable(field.init,field.symbol.genericType,field.token))
                        fail(field.token, "ИРК-ТИП-0601", "Несовместимая инициализация поля: " + field.name);
                } finally {
                    if (!field.staticMember) scopes.removeLast();
                    initializingStaticField=null;
                }
            }
            currentClass = null;
        }
        checkStaticInitializerCycles();
        for (Ast.Stmt stmt : program.statements()) if (!(stmt instanceof Ast.Function) && !(stmt instanceof Ast.Klass)) analyze(stmt);
        new DefiniteAssignment(file).verify(new Ast.Block(program.statements()),symbols);
        ControlFlow.Result entryFlow=new ControlFlow().analyze(new Ast.Block(program.statements()));
        if(entryFlow.unreachable()!=null)
            fail(entryFlow.unreachable(),"ИРК-ПОТОК-0001","Недостижимая инструкция после безусловного выхода");
        return new Result(program, List.copyOf(symbols), nextSlot, List.copyOf(functionOrder), List.copyOf(lambdaOrder), List.copyOf(classes.values()));
    }

    private record DenseSize(long size,long alignment) {}

    private DenseSize validateDenseLayout(ClassSymbol cls,java.util.Set<ClassSymbol> active) {
        if(cls.syntax.denseLayout!=null) return denseSize(cls.syntax.denseLayout);
        if(!active.add(cls)) {
            fail(cls.syntax.token,"ИРК-ПАМ-0001","Циклическое вложение структур по значению: "+cls.syntax.name);
        }
        long offset=0, alignment=1;
        java.util.List<String> offsets=new java.util.ArrayList<>();
        for(FieldSymbol f:cls.fields.values()) {
            if(!f.syntax.denseComponent) continue;
            DenseSize part=switch(f.type) {
                case BYTE,BOOL -> new DenseSize(1,1);
                case SHORT,CHAR -> new DenseSize(2,2);
                case INT,FLOAT -> new DenseSize(4,4);
                case LONG,DOUBLE -> new DenseSize(8,8);
                case OBJECT -> {
                    ClassSymbol own=classes.get(f.className);
                    if(own!=null && own.syntax.denseType) yield validateDenseLayout(own,active);
                    if(own==null && f.className!=null) {
                        var metadata=interop.readIrkutMetadata(f.className);
                        if(metadata.isPresent() && metadata.get().layout().startsWith("dense:v1:"))
                            yield denseSize(metadata.get().layout());
                    }
                    fail(f.syntax.token,"ИРК-ПАМ-0002","Поле структуры требует примитив или плотную структуру: "+f.name);
                    yield null;
                }
                default -> {
                    fail(f.syntax.token,"ИРК-ПАМ-0002","Поле структуры не может содержать ссылочный или nullable-тип: "+f.name);
                    yield null;
                }
            };
            offset=alignDense(offset,part.alignment());
            offsets.add(f.name+"="+offset);
            offset=Math.addExact(offset,part.size());
            alignment=Math.max(alignment,part.alignment());
        }
        offset=alignDense(offset,alignment);
        active.remove(cls);
        cls.syntax.denseLayout="dense:v1:"+offset+":"+alignment+":"+String.join(",",offsets);
        return new DenseSize(offset,alignment);
    }

    private static long alignDense(long value,long align) {
        return Math.addExact(value,align-1)&-align;
    }

    private static DenseSize denseSize(String metadata) {
        String[] parts=metadata.split(":",5);
        long size=Long.parseLong(parts[2]),align=Long.parseLong(parts[3]);
        if(size<=0 || align<=0 || (align&(align-1))!=0 || size%align!=0)
            throw new IllegalArgumentException("Некорректная бинарная раскладка структуры: "+metadata);
        return new DenseSize(size,align);
    }

    private record StaticUse(FieldSymbol field,String className) {
        static StaticUse field(FieldSymbol field) {return new StaticUse(field,null);}
        static StaticUse initialize(String className) {return new StaticUse(null,className);}
    }

    private void checkStaticInitializerCycles() {
        java.util.Map<FieldSymbol,java.util.List<StaticUse>> directUses=new java.util.LinkedHashMap<>();
        for(ClassSymbol cls:classes.values())for(FieldSymbol field:cls.fields.values())
            if(field.staticMember && field.syntax.init!=null) {
                java.util.List<StaticUse> uses=new java.util.ArrayList<>();
                collectStaticUses(field.syntax.init,uses);
                directUses.put(field,List.copyOf(uses));
            }
        for(ClassSymbol root:classes.values()) {
            java.util.Map<String,Integer> states=new java.util.HashMap<>();
            java.util.Set<FieldSymbol> ready=new java.util.HashSet<>();
            java.util.List<String> path=new java.util.ArrayList<>();
            simulateInitialization(root.syntax.name,states,ready,path,directUses);
        }
    }

    private void simulateInitialization(String name,java.util.Map<String,Integer> states,
                    java.util.Set<FieldSymbol> ready,java.util.List<String> path,
                    java.util.Map<FieldSymbol,java.util.List<StaticUse>> directUses) {
        ClassSymbol cls=classes.get(name);
        if(cls==null || states.getOrDefault(name,0)!=0)return;
        states.put(name,1);path.add(name);
        for(FieldSymbol field:cls.fields.values()) if(directUses.containsKey(field)) {
            for(StaticUse use:directUses.get(field)) {
                String dependency=use.field()==null?use.className():use.field().ownerClass;
                simulateInitialization(dependency,states,ready,path,directUses);
                if(use.field()!=null && !ready.contains(use.field())) {
                    ClassSymbol saved=currentClass;currentClass=cls;
                    String route=String.join(" -> ",path);
                    try { fail(field.syntax.token,"ИРК-ИНИЦ-0802",
                        "Чтение общего поля до завершения инициализации: "+
                        use.field().ownerClass+"."+use.field().name+" (путь "+route+")"); }
                    finally {currentClass=saved;}
                }
            }
            ready.add(field);
        }
        path.removeLast();states.put(name,2);
    }

    private void collectStaticUses(Ast.Expr expression,java.util.List<StaticUse> uses) {
        if(expression==null)return;
        if(expression instanceof Ast.Name name) {
            if(name.field!=null && name.field.staticMember)uses.add(StaticUse.field(name.field));
        } else if(expression instanceof Ast.Member member) {
            if(member.field!=null && member.field.staticMember)
                uses.add(StaticUse.field(member.field));
            else collectStaticUses(member.object,uses);
        } else if(expression instanceof Ast.MethodCall call) {
            if(call.target==null || !call.target.staticMember)collectStaticUses(call.object,uses);
            for(Ast.Argument arg:call.arguments)collectStaticUses(arg.value(),uses);
            if(call.target!=null && call.target.staticMember)
                uses.add(StaticUse.initialize(call.target.ownerClass));
        } else if(expression instanceof Ast.Call call) {
            for(Ast.Argument arg:call.arguments)collectStaticUses(arg.value(),uses);
        } else if(expression instanceof Ast.NewObject obj) {
            if(obj.resolvedClass!=null)uses.add(StaticUse.initialize(obj.resolvedClass));
            for(Ast.Argument arg:obj.arguments)collectStaticUses(arg.value(),uses);
        } else if(expression instanceof Ast.Binary bin) {
            collectStaticUses(bin.left,uses);
            boolean skipRight=bin.left instanceof Ast.Literal literal && (
                Boolean.FALSE.equals(literal.value) && (bin.operator.equals("и")||bin.operator.equals("&&")) ||
                Boolean.TRUE.equals(literal.value) && (bin.operator.equals("или")||bin.operator.equals("||")));
            if(!skipRight)collectStaticUses(bin.right,uses);
        } else if(expression instanceof Ast.Unary unary) {
            collectStaticUses(unary.value,uses);
        } else if(expression instanceof Ast.TypeTest test) {
            collectStaticUses(test.value,uses);
        } else if(expression instanceof Ast.TypeCast cast) {
            collectStaticUses(cast.value,uses);
        } else if(expression instanceof Ast.Interpolated formatted) {
            for(Ast.Expr child:formatted.parts)collectStaticUses(child,uses);
        } else if(expression instanceof Ast.ListLiteral list) {
            for(Ast.Expr child:list.items)collectStaticUses(child,uses);
        } else if(expression instanceof Ast.WhenExpr when) {
            collectStaticUses(when.subject, uses);
            for (Ast.WhenCase c : when.cases) {
                for (Ast.WhenPattern p : c.patterns) collectStaticUses(p.value, uses);
                collectStaticUses(c.exprBody, uses);
            }
        } else if(expression instanceof Ast.AnonymousClass anon) {
            for (Ast.Argument arg : anon.superArguments) collectStaticUses(arg.value(), uses);
        } else if(expression instanceof Ast.MethodRef mref) {
            collectStaticUses(mref.boundReceiverExpr != null ? mref.boundReceiverExpr : mref.receiver, uses);
        }
    }

    private String accessorSuffix(String name) {
        int point=name.codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(point)))+
                name.substring(Character.charCount(point));
    }
    private void checkAccessorCollisions(ClassSymbol cls) {
        java.util.Set<String> generated=new java.util.HashSet<>();
        for(FieldSymbol field:cls.fields.values())if(field.property) {
            String suffix=accessorSuffix(field.name);
            for(String accessor:List.of("get"+suffix,"set"+suffix)) {
                if(accessor.startsWith("set") && !field.mutable)continue;
                String erased=accessor.startsWith("get")?"()":
                        "("+field.type.descriptor+")";
                if(!generated.add(accessor+erased))
                    fail(field.syntax.token,"ИРК-JVM-0401","Конфликт аксессоров после стирания типов: "+accessor);
                for(ClassSymbol target=cls;target!=null;target=target.parent)
                    for(FunctionSymbol method:target.methods.getOrDefault(accessor,List.of())) {
                        if(accessor.startsWith("get") && method.parameters.isEmpty() ||
                           accessor.startsWith("set") && method.parameters.size()==1 &&
                           method.parameters.getFirst()==field.type)
                            fail(field.syntax.token,"ИРК-JVM-0401","Конфликт аксессора свойства с методом: "+accessor);
                    }
            }
        }
    }

    private void checkConstructorInitialization(ClassSymbol cls) {
        java.util.Set<String> required=new java.util.LinkedHashSet<>();
        for(FieldSymbol field:cls.fields.values()) if(!field.staticMember && field.syntax.init==null && !field.syntax.computed()) required.add(field.name);
        if(required.isEmpty()) return;
        boolean mutableInitialization = cls.fields.values().stream().anyMatch(f -> f.mutable && required.contains(f.name));
        if (mutableInitialization && (!cls.syntax.finalType || cls.syntax.parent != null || cls.syntax.anonymousType
                || cls.syntax.interfaceType || cls.syntax.enumType || cls.syntax.valueType || cls.syntax.denseType
                || cls.syntax.fields.stream().anyMatch(f -> !f.staticMember && f.init != null)))
            fail(cls.syntax.token, "ИРК-ИНИЦ-0001", "Свойство перем без инициализатора пока требует окончательный класс без наследования и инициализаторов экземпляра");
        if(cls.syntax.constructors.isEmpty()) fail(cls.syntax.token,"ИРК-ИНИЦ-0001",mutableInitialization
                ? "Свойства перем без начального значения требуют конструктор" : "Неизменяемые свойства без начального значения требуют конструктор");
        for (Ast.Function ctor : cls.syntax.constructors) {
            Ast.ThisCall thisCall = explicitThis(ctor);
            java.util.List<Ast.Stmt> statements = ctor.body.statements();
            if (mutableInitialization && (thisCall != null || ctor.parameters.stream().anyMatch(p -> p.defaultValue != null || p.name.equals("это"))
                    || statements.stream().anyMatch(s -> s instanceof Ast.SuperCall)))
                fail(ctor.token, "ИРК-ИНИЦ-0001", "Свойство перем без инициализатора пока не допускает делегирование, умолчания или параметр это в конструкторе");
            if (thisCall != null) {
                for (Ast.Stmt statement : statements) {
                    if (statement instanceof Ast.ThisCall) continue;
                    String fieldName = null;
                    if (statement instanceof Ast.MemberAssign a && a.member.object instanceof Ast.Name name && name.name.equals("это") && a.operator.equals("=")) fieldName = a.member.name;
                    else if (statement instanceof Ast.Assign a && a.operator.equals("=")) fieldName = a.name;
                    if (required.contains(fieldName) || nestedWritesRequired(statement, required))
                        fail(ctor.token, "ИРК-ИНИЦ-0001", "Делегирующий конструктор с это(...) не может повторно инициализировать свойство пусть");
                }
                continue;
            }
            java.util.Set<String> assigned = new java.util.LinkedHashSet<>();
            boolean initializationPhase = true;
            for (Ast.Stmt statement : statements) {
                if (statement instanceof Ast.SuperCall) continue;
                String fieldName = null;
                if (statement instanceof Ast.MemberAssign a && a.member.object instanceof Ast.Name name && name.name.equals("это") && a.operator.equals("=")) fieldName = a.member.name;
                else if (statement instanceof Ast.Assign a && a.operator.equals("=")) fieldName = a.name;
                if (required.contains(fieldName)) {
                    Ast.Expr value = statement instanceof Ast.MemberAssign a ? a.value : ((Ast.Assign) statement).value;
                    if (mutableInitialization && (!(statement instanceof Ast.MemberAssign) || !(value instanceof Ast.Name n)
                            || ctor.parameters.stream().noneMatch(p -> p.name.equals(n.name))))
                        fail(ctor.token, "ИРК-ИНИЦ-0001", "Начальная запись свойства должна непосредственно использовать параметр конструктора: " + fieldName);
                    if (!initializationPhase || !assigned.add(fieldName))
                        fail(ctor.token, "ИРК-ИНИЦ-0001", (mutableInitialization ? "Свойство инициализируется ровно один раз в начале конструктора: "
                                : "Свойство пусть инициализируется ровно один раз в начале конструктора: ") + fieldName);
                } else initializationPhase = false;
            }
            if (!assigned.containsAll(required)) fail(ctor.token, "ИРК-ИНИЦ-0001", "Конструктор не инициализирует свойства: " + required);
            for (Ast.Stmt statement : statements) {
                if (nestedWritesRequired(statement, required))
                    fail(ctor.token, "ИРК-ИНИЦ-0001", mutableInitialization ? "Повторная или условная инициализация свойства"
                            : "Повторная или условная инициализация неизменяемого свойства");
            }
        }
    }
    private boolean nestedWritesRequired(Ast.Stmt statement,java.util.Set<String> required) {
        if(statement instanceof Ast.If a) return nestedWritesRequired(a.thenBlock(),required)
                || a.elseBlock()!=null && nestedWritesRequired(a.elseBlock(),required);
        if(statement instanceof Ast.While a) return nestedWritesRequired(a.body(),required);
        if(statement instanceof Ast.ForRange a) return nestedWritesRequired(a.body,required);
        if(statement instanceof Ast.ForEach a) return nestedWritesRequired(a.body,required);
        if(statement instanceof Ast.WhenStmt a) {
            for (Ast.WhenCase c : a.cases) if (nestedWritesRequired(c.blockBody, required)) return true;
            return false;
        }
        if(statement instanceof Ast.Block a) {
            for(Ast.Stmt child:a.statements()) {
                if (child instanceof Ast.MemberAssign set && required.contains(set.member.name)) return true;
                if (child instanceof Ast.Assign set && required.contains(set.name)) return true;
                if (nestedWritesRequired(child,required)) return true;
            }
        }
        return false;
    }

    private Type literalOrNewType(Ast.Expr expression) {
        if (expression instanceof Ast.NewObject obj) {
            if(!obj.name.endsWith("[]") && ownClassSilent(obj.name)==null && javaClass(obj.name,obj.token)==null) fail(obj.token, "ИРК-ТИП-0601", "Неизвестный тип: " + obj.name);
            return Type.OBJECT;
        }
        if (expression instanceof Ast.Literal literal) {
            if (literal.value == null) return Type.NULL;
            if (literal.value instanceof String) return Type.STRING;
            if (literal.value instanceof Boolean) return Type.BOOL;
            if (literal.value instanceof Character) return Type.CHAR;
            if (literal.value instanceof Float) return Type.FLOAT;
            if (literal.value instanceof Double) return Type.DOUBLE;
            if (literal.value instanceof BigInteger b) return b.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) <= 0 ? Type.INT : Type.LONG;
        }
        fail(expression.token, "ИРК-РЕАЛ-0001", "Для поля без явного типа ожидается допустимый инициализатор");
        return Type.VOID;
    }

    private FunctionSymbol register(Ast.Function function, Map<String, List<FunctionSymbol>> container) {
        FunctionSymbol savedContext=currentFunction;
        currentFunction=new FunctionSymbol(function,List.of(),null);
        try { return registerInside(function,container); }
        finally {currentFunction=savedContext;}
    }
    private FunctionSymbol registerInside(Ast.Function function, Map<String, List<FunctionSymbol>> container) {
        if(function.ownerClass!=null && currentClass!=null)for(String name:function.typeParameters)
            if(currentClass.syntax.typeParameters.contains(name))
                fail(function.token,"ИРК-ОБОБ-0004","Параметр метода скрывает параметр класса: "+name);
        function.resolvedBounds=validateBounds(function.typeParameters,function.typeBounds,function.token);
        if (function.name.equals("вывести")) fail(function.token, "ИРК-ИМЯ-0002", "Имя 'вывести' зарезервировано для встроенной функции");
        if(function.ownerClass!=null && function.staticMember && currentClass!=null) {
            for(Ast.Parameter param:function.parameters)if(referencesTypeVar(param.typeName,
                new java.util.LinkedHashSet<>(currentClass.syntax.typeParameters)) &&
                !function.typeParameters.contains(GenericTypes.raw(param.typeName)))
                fail(param.token,"ИРК-ОБОБ-0004","Общий метод не может использовать параметр типа класса: "+param.typeName);
            if(function.declaredReturnType!=null && referencesTypeVar(function.declaredReturnType,
                new java.util.LinkedHashSet<>(currentClass.syntax.typeParameters)) &&
                !function.typeParameters.contains(GenericTypes.raw(function.declaredReturnType)))
                fail(function.token,"ИРК-ОБОБ-0004","Общий метод не может возвращать параметр типа класса");
        }
        List<Type> paramTypes = new ArrayList<>();
        for (Ast.Parameter param : function.parameters) {
            Type type = typeOf(param.typeName, param.token);
            resolvedParameterNames.put(param,resolveSignatureName(param.typeName,param.token));
            if (type.base() == Type.OBJECT) param.resolvedTypeName=canonicalClass(param.typeName,param.token);
            if (type == Type.VOID) fail(param.token, "ИРК-ТИП-0601", "Параметр не может иметь тип ничего");
            paramTypes.add(type);
        }
        int slots = paramTypes.stream().mapToInt(t -> t.slots).sum();
        if (slots + (function.ownerClass != null && !function.staticMember ? 1 : 0) > 255) fail(function.token, "ИРК-JVM-0001", "Слишком много параметров");
        Type returnType = function.declaredReturnType == null ? null : typeOf(function.declaredReturnType, function.token);
        if(function.abstractMethod && returnType==null)
            fail(function.token,"ИРК-ООП-0001","Абстрактный метод требует явный возвращаемый тип (ничего если без результата)");
        FunctionSymbol sym = new FunctionSymbol(function, paramTypes, returnType);
        sym.ownerClass = function.ownerClass;
        sym.returnClass = returnType != null && returnType.base() == Type.OBJECT ? canonicalClass(function.declaredReturnType,function.token) : null;
        sym.resolvedReturnName=resolveSignatureName(function.declaredReturnType,function.token);
        sym.genericReturn=typeSignature(sym.resolvedReturnName);
        List<FunctionSymbol> candidates = container.computeIfAbsent(function.name, key -> new ArrayList<>());
        String paramKey = exactParamDescriptor(sym);
        for (FunctionSymbol old : candidates) if (exactParamDescriptor(old).equals(paramKey)) fail(function.token, "ИРК-ИМЯ-0002", "Повторная сигнатура: " + function.name);
        candidates.add(sym); functionOrder.add(sym); function.symbol = sym;
        return sym;
    }
    private String exactParamDescriptor(FunctionSymbol function) {
        StringBuilder b = new StringBuilder("(");
        for (int i = 0; i < function.parameters.size(); i++) {
            Type t = function.parameters.get(i);
            String name = t.base() == Type.OBJECT ? function.syntax.parameters.get(i).resolvedTypeName : null;
            b.append(jvmDescriptor(t, name));
        }
        return b.append(')').toString();
    }

    private boolean classesCompatible(String src, String dest) {
        if (src==null || dest==null || dest.equals(src)) return true;
        JavaInterop.JavaType from=src==null?null:interop.load(src), to=interop.load(dest);
        if(to!=null) {
            if (from!=null) return interop.isAssignable(to, from);
            if ("java.lang.Object".equals(to.getName())) return true;
        }
        ClassSymbol cls=ownClassSilent(src);
        if (cls==null) return false;
        java.util.Set<String> seen=new java.util.HashSet<>();
        return isSubclass(cls,dest,seen);
    }
    private ClassSymbol ownClassSilent(String name) {
        ClassSymbol cls = classes.get(name);
        if (cls != null) return cls;
        for(ClassSymbol other:classes.values())if(other.syntax.enclosingName!=null &&
            (other.syntax.name.replace('$','.').equals(name) ||
             (other.syntax.module+"."+other.syntax.name.replace('$','.')).equals(name)))return other;
        for (ClassSymbol other : classes.values()) if ((other.syntax.module+"."+other.syntax.name).equals(name)) return other;
        return null;
    }
    private boolean isSubclass(ClassSymbol cls,String dest,java.util.Set<String> seen) {
        if(cls==null || !seen.add(cls.syntax.name))return false;
        JavaInterop.JavaType javaDest=interop.load(dest);
        if(javaDest!=null) {
            if(cls.externalParent!=null && interop.isAssignable(javaDest, cls.externalParent))return true;
            for(JavaInterop.JavaType implemented:cls.externalInterfaces)if(interop.isAssignable(javaDest, implemented))return true;
        }
        if(cls.syntax.name.equals(dest) || (cls.syntax.module+"."+cls.syntax.name).equals(dest))return true;
        if(isSubclass(cls.parent,dest,seen))return true;
        for(ClassSymbol i:cls.interfaces) if(isSubclass(i,dest,seen)) return true;
        return false;
    }
    private FieldSymbol resolveField(ClassSymbol cls, String name) {
        for (ClassSymbol current=cls;current!=null;current=current.parent) {
            FieldSymbol field=current.fields.get(name);
            if(field!=null)return field;
        }
        return null;
    }
    private List<FunctionSymbol> resolveMethods(ClassSymbol cls, String name) {
        java.util.LinkedHashMap<String,FunctionSymbol> collected=new java.util.LinkedHashMap<>();
        collectMethods(cls,name,collected,new java.util.HashSet<>());
        return List.copyOf(collected.values());
    }
    private String signature(FunctionSymbol method) {
        StringBuilder key=new StringBuilder(method.syntax.name).append('(');
        for (int i=0;i<method.parameters.size();i++) {
            key.append(method.parameters.get(i)).append(':');
            if (method.parameters.get(i)==Type.OBJECT)key.append(method.syntax.parameters.get(i).typeName);
            key.append(';');
        }
        return key.append(')').toString();
    }
    private void collectMethods(ClassSymbol cls,String name,Map<String,FunctionSymbol> out,java.util.Set<String> seen) {
        if(cls==null || !seen.add(cls.syntax.name)) return;
        for(FunctionSymbol m:cls.methods.getOrDefault(name,List.of()))if(!m.syntax.constructor)
            out.putIfAbsent(signature(m),m);
        collectMethods(cls.parent,name,out,seen);
        for(ClassSymbol it:cls.interfaces)collectMethods(it,name,out,seen);
    }
    private void resolveHierarchy() {
        for (ClassSymbol cls:classes.values()) {
            currentClass=cls;
            if(cls.syntax.parent!=null) {
                cls.parent=ownClass(GenericTypes.raw(cls.syntax.parent),cls.syntax.token);
                if(cls.parent==null) {
                    JavaInterop.JavaType javaParent=javaClass(cls.syntax.parent,cls.syntax.token);
                    if(javaParent==null || javaParent.isInterface() || javaParent.isPrimitive() || javaParent.isArray() ||
                        (javaParent.getModifiers() & 0x0010) != 0 || javaParent.isSealed())
                        fail(cls.syntax.token,"ИРК-ООП-0001","Недопустимый внешний родитель: "+cls.syntax.parent);
                    cls.externalParent=javaParent;
                }
                if(cls.parent!=null && cls.parent.syntax.interfaceType)fail(cls.syntax.token,"ИРК-ООП-0001","Класс должен наследовать класс, а не интерфейс");
                if(cls.parent!=null && cls.parent.syntax.finalType)fail(cls.syntax.token,"ИРК-ООП-0001","Нельзя наследовать окончательный класс");
                typeOf(cls.syntax.parent,cls.syntax.token);
            }
            for(String name:cls.syntax.interfaces) {
                ClassSymbol it=ownClass(GenericTypes.raw(name),cls.syntax.token);
                if(it==null) {
                    JavaInterop.JavaType javaInterface=javaClass(name,cls.syntax.token);
                    if(javaInterface==null || !javaInterface.isInterface())
                        fail(cls.syntax.token,"ИРК-ООП-0001","Неизвестный интерфейс: "+name);
                    cls.externalInterfaces.add(javaInterface);
                } else {
                    if(!it.syntax.interfaceType) fail(cls.syntax.token,"ИРК-ООП-0001","Ожидается интерфейс: "+name);
                    cls.interfaces.add(it);
                }
                typeOf(name,cls.syntax.token);
            }
            if(cls.syntax.interfaceType && (cls.syntax.finalType || cls.parent!=null))
                fail(cls.syntax.token,"ИРК-ООП-0001","Неверное объявление интерфейса");
        }
        currentClass=null;
        for(ClassSymbol cls:classes.values())verifyNoCycle(cls,new java.util.HashSet<>(),new java.util.HashSet<>());
    }
    private void verifyNoCycle(ClassSymbol cls,java.util.Set<String> stack,java.util.Set<String> done) {
        if(done.contains(cls.syntax.name))return;
        if(!stack.add(cls.syntax.name)) fail(cls.syntax.token,"ИРК-ООП-0001","Циклическое наследование: "+cls.syntax.name);
        if(cls.parent!=null)verifyNoCycle(cls.parent,stack,done);
        for(ClassSymbol it:cls.interfaces)verifyNoCycle(it,stack,done);
        stack.remove(cls.syntax.name);done.add(cls.syntax.name);
    }
    private void validateOverridesAndContracts() {
        for(ClassSymbol cls:new ArrayList<>(classes.values())) {
            if (cls.syntax.anonymousType) continue;
            validateSingleClassContracts(cls);
        }
        currentClass=null;
    }
    private void validateSingleClassContracts(ClassSymbol cls) {
        ClassSymbol saved = currentClass;
        currentClass = cls;
        try {
            var javaMethods=externalMethods(cls);
            for(List<FunctionSymbol> methods:cls.methods.values())for(FunctionSymbol method:methods) {
                if(method.syntax.constructor)continue;
                if(method.syntax.abstractMethod && !cls.syntax.abstractType)
                    fail(method.syntax.token,"ИРК-ООП-0001","Абстрактный метод требует абстрактный класс или интерфейс");
                if(cls.syntax.interfaceType && (method.syntax.finalMethod||method.syntax.overrideMethod))
                    fail(method.syntax.token,"ИРК-ООП-0001","Интерфейс не может использовать такой модификатор метода в текущем профиле");
                java.util.ArrayList<FunctionSymbol> inherited=new java.util.ArrayList<>();
                for(ClassSymbol ancestor=cls.parent;ancestor!=null;ancestor=ancestor.parent)
                    for(FunctionSymbol fn:ancestor.methods.getOrDefault(method.syntax.name,List.of()))
                        if((fn.publicAccess || fn.protectedAccess) && specializedSignature(fn,cls,cls.syntax.token).equals(specializedSignature(method,cls,cls.syntax.token))) inherited.add(fn);
                for(ClassSymbol it:allInterfaces(cls)) for(FunctionSymbol fn:it.methods.getOrDefault(method.syntax.name,List.of()))
                    if(specializedSignature(fn,cls,cls.syntax.token).equals(specializedSignature(method,cls,cls.syntax.token))) inherited.add(fn);
                var javaInherited=javaMethods.stream().filter(v->(v.method().flags().flagsMask() & (0x0040|0x1000))==0 && javaParametersMatch(method,v)).toList();
                for(JavaMethodView view:javaInherited) {
                    var candidate=view.method();
                    int flags=candidate.flags().flagsMask();
                    if((flags & 0x0010) != 0 || (flags & 0x0008) != 0 || method.staticMember)
                        fail(method.syntax.token,"ИРК-ООП-0002","Нельзя переопределить final/static Java-метод: "+method.syntax.name);
                    if((flags & 0x0001) != 0 && !method.publicAccess ||
                       (flags & 0x0004) != 0 && !method.publicAccess && !method.protectedAccess)
                        fail(method.syntax.token,"ИРК-ДОСТ-0001","Нельзя сузить доступ Java-метода: "+method.syntax.name);
                    if(!javaReturnCompatible(method,view))
                        fail(method.syntax.token,"ИРК-ООП-0002","Несовместимый результат Java override: "+method.syntax.name);
                    if(!method.syntax.abstractMethod && !cls.syntax.interfaceType)
                        registerBridge(cls,method,erasedJavaMethod(view,method.syntax.token));
                }
                boolean classInherited=inherited.stream().anyMatch(fn->!classes.get(fn.ownerClass).syntax.interfaceType) ||
                    javaInherited.stream().anyMatch(v->!v.owner().isInterface() || (v.method().flags().flagsMask() & 0x0400)==0);
                boolean defaultInherited=inherited.stream().anyMatch(fn->!fn.syntax.abstractMethod);
                if(method.syntax.overrideMethod && inherited.isEmpty() && javaInherited.isEmpty())
                    fail(method.syntax.token,"ИРК-ООП-0002","переопределить без унаследованного метода: "+method.syntax.name);
                if(classInherited && !method.staticMember && !method.syntax.overrideMethod)
                    fail(method.syntax.token,"ИРК-ООП-0002","Для переопределения метода класса требуется переопределить: "+method.syntax.name);
                if(defaultInherited && !classInherited && !method.syntax.overrideMethod)
                    fail(method.syntax.token,"ИРК-ООП-0002","Для замены готового метода интерфейса требуется переопределить: "+method.syntax.name);
                for(FunctionSymbol old:inherited) {
                    if(old.staticMember != method.staticMember)fail(method.syntax.token,"ИРК-ООП-0002","Конфликт общего и виртуального метода: "+method.syntax.name);
                    if(old.protectedAccess && !method.publicAccess && !method.protectedAccess)
                        fail(method.syntax.token,"ИРК-ДОСТ-0001","Нельзя сузить доступ при переопределении: "+method.syntax.name);
                    if(old.publicAccess && !method.publicAccess)
                        fail(method.syntax.token,"ИРК-ДОСТ-0001","Нельзя сузить публичный доступ при переопределении: "+method.syntax.name);
                    if(old.syntax.finalMethod)fail(method.syntax.token,"ИРК-ООП-0002","Переопределение окончательного метода: "+method.syntax.name);
                    if(method.returnType!=null && old.returnType!=null) {
                        java.util.Map<String,String> matching=inheritedBindings(null,cls,classes.get(old.ownerClass),method.syntax.token);
                        String expectedName=substitute(old.syntax.declaredReturnType,matching);
                        Type expected=typeOf(expectedName,method.syntax.token);
                        if(expected!=method.returnType || expected==Type.OBJECT &&
                                !classesCompatible(method.returnClass,canonicalClass(expectedName,method.syntax.token)))
                            fail(method.syntax.token,"ИРК-ООП-0002","Несовместимый результат переопределения: "+method.syntax.name);
                    }
                    registerBridge(cls,method,old);
                }
            }
            if(cls.syntax.interfaceType)return;
            java.util.Map<String,FunctionSymbol> inherited=new java.util.LinkedHashMap<>();
            for(ClassSymbol parent=cls.parent;parent!=null;parent=parent.parent)
                for(List<FunctionSymbol> methods:parent.methods.values())for(FunctionSymbol fn:methods) {
                    if(!fn.syntax.constructor && (fn.publicAccess || fn.protectedAccess) && !fn.staticMember)inherited.putIfAbsent(specializedSignature(fn,cls,cls.syntax.token),fn);
                }
            java.util.Map<String,FunctionSymbol> local=new java.util.LinkedHashMap<>();
            for(List<FunctionSymbol> methods:cls.methods.values())for(FunctionSymbol fn:methods)
                if(!fn.syntax.constructor)local.put(specializedSignature(fn,cls,cls.syntax.token),fn);
            java.util.Map<String,java.util.List<FunctionSymbol>> ifaces=new java.util.LinkedHashMap<>();
            for(ClassSymbol it:allInterfaces(cls)) for(List<FunctionSymbol> methods:it.methods.values())for(FunctionSymbol fn:methods)
                ifaces.computeIfAbsent(specializedSignature(fn,cls,cls.syntax.token),k->new java.util.ArrayList<>()).add(fn);
            for(var entry:ifaces.entrySet()) {
                FunctionSymbol implementation=local.getOrDefault(entry.getKey(),inherited.get(entry.getKey()));
                if(implementation!=null && !implementation.syntax.abstractMethod) {
                    for(FunctionSymbol contract:entry.getValue())registerBridge(cls,implementation,contract);
                    continue;
                }
                long defaults=entry.getValue().stream().filter(f->!f.syntax.abstractMethod).count();
                if(defaults>1 && !cls.syntax.abstractType)
                    fail(cls.syntax.token,"ИРК-ООП-0003","Конфликт готовых методов интерфейсов: "+entry.getKey());
                if(defaults==0 && !cls.syntax.abstractType)
                    fail(cls.syntax.token,"ИРК-ООП-0003","Класс не реализует интерфейс: "+entry.getKey());
            }
            if(!cls.syntax.abstractType)for(FunctionSymbol method:inherited.values()) {
                FunctionSymbol implementation=local.get(specializedSignature(method,cls,cls.syntax.token));
                if(method.syntax.abstractMethod && (implementation==null || implementation.syntax.abstractMethod))
                    fail(cls.syntax.token,"ИРК-ООП-0003","Не реализован абстрактный метод: "+signature(method));
            }
            validateConstructorDelegationCycles(cls);
            if(cls.externalParent!=null && !cls.syntax.enumType && !cls.syntax.anonymousType) validateExternalConstructors(cls);
            if(!cls.syntax.enumType) validateExternalContracts(cls,javaMethods);
            if(cls.parent!=null && !cls.syntax.anonymousType) {
                boolean parentHasZeroArg = cls.parent.constructors.isEmpty() || cls.parent.constructors.stream().anyMatch(
                        c -> c.parameters.isEmpty() && (c.publicAccess || c.protectedAccess));
                if (cls.syntax.constructors.isEmpty()) {
                    if (!parentHasZeroArg)
                        fail(cls.syntax.token,"ИРК-ООП-0004","Требуется явный вызов родитель(...) в конструкторе "+cls.syntax.name);
                } else {
                    for (Ast.Function ctor : cls.syntax.constructors) {
                        if (explicitThis(ctor) != null) continue;
                        Ast.SuperCall supercall = explicitSuper(ctor);
                        if (supercall == null && !parentHasZeroArg)
                            fail(ctor.token,"ИРК-ООП-0004","Требуется явный вызов родитель(...) в конструкторе "+cls.syntax.name);
                    }
                }
            }
        } finally {
            currentClass = saved;
        }
    }
    private void validateConstructorDelegationCycles(ClassSymbol cls) {
        java.util.Map<FunctionSymbol, FunctionSymbol> edges = new java.util.IdentityHashMap<>();
        for (FunctionSymbol ctor : cls.constructors) {
            Ast.ThisCall tc = explicitThis(ctor.syntax);
            if (tc != null && tc.target != null) edges.put(ctor, tc.target);
        }
        for (FunctionSymbol start : edges.keySet()) {
            java.util.Set<FunctionSymbol> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            FunctionSymbol cur = start;
            while (cur != null) {
                if (!seen.add(cur))
                    fail(start.syntax.token, "ИРК-ООП-0004", "Циклическое делегирование конструкторов через это(...) в " + cls.syntax.name);
                cur = edges.get(cur);
            }
        }
    }
    // Each view carries only the type variables declared by that particular Java owner.
    private record JavaTypeView(JavaInterop.JavaType owner, Map<String,String> bindings) {}
    private record JavaMethodView(JavaInterop.JavaType owner, Map<String,String> bindings,
                                  java.lang.classfile.MethodModel method) {}

    private void collectJavaViews(JavaInterop.JavaType owner, List<String> arguments,
                                  List<JavaTypeView> out, Set<String> seen) {
        if(owner==null || owner.model()==null || !seen.add(owner.getName()+arguments))return;
        var signature=JavaInterop.classSignatureOf(owner.model());
        Map<String,String> bindings=new LinkedHashMap<>();
        if(signature!=null && signature.typeParameters().size()==arguments.size())
            for(int i=0;i<arguments.size();i++)bindings.put(signature.typeParameters().get(i).identifier(),arguments.get(i));
        out.add(new JavaTypeView(owner,bindings));
        if(signature==null) {
            collectJavaViews(interop.superclassOf(owner),List.of(),out,seen);
            for(var it:interop.interfacesOf(owner))collectJavaViews(it,List.of(),out,seen);
            return;
        }
        List<java.lang.classfile.Signature.ClassTypeSig> parents=new ArrayList<>();
        parents.add(signature.superclassSignature()); parents.addAll(signature.superinterfaceSignatures());
        for(var parent:parents) {
            if(!(interop.fromClassfileSig(parent) instanceof JavaInterop.ClassSig cs))continue;
            List<String> args=new ArrayList<>();
            for(var arg:cs.typeArgs()) {
                String value=javaViewReference(arg,bindings);
                if(value==null) { args.clear(); break; }
                args.add(value);
            }
            collectJavaViews(interop.load(cs.rawBinaryName()),args,out,seen);
        }
    }
    private List<String> javaArguments(String written, Map<String,String> bindings,Token token) {
        if(written==null)return List.of();
        List<String> args=new ArrayList<>();
        for(var arg:GenericTypes.parse(written).args()) {
            String value=substitute(arg.canonical(),bindings);
            args.add(value);
        }
        return args;
    }
    private void collectOwnJavaViews(ClassSymbol cls,Map<String,String> bindings,List<JavaTypeView> out,
                                     Set<String> javaSeen,Set<String> ownSeen) {
        if(cls==null || !ownSeen.add(cls.syntax.name+bindings))return;
        if(cls.externalParent!=null && !cls.syntax.enumType)
            collectJavaViews(cls.externalParent,javaArguments(cls.syntax.parent,bindings,cls.syntax.token),out,javaSeen);
        if(cls.parent!=null)collectOwnJavaViews(cls.parent,ownParentBindings(cls.syntax.parent,cls.parent,bindings),out,javaSeen,ownSeen);
        int externalIndex=0,ownIndex=0;
        for(String written:cls.syntax.interfaces) {
            ClassSymbol own=ownClassSilent(GenericTypes.raw(written));
            if(own!=null) {
                if(ownIndex<cls.interfaces.size())own=cls.interfaces.get(ownIndex++);
                collectOwnJavaViews(own,ownParentBindings(written,own,bindings),out,javaSeen,ownSeen);
            } else if(externalIndex<cls.externalInterfaces.size()) {
                collectJavaViews(cls.externalInterfaces.get(externalIndex++),javaArguments(written,bindings,cls.syntax.token),out,javaSeen);
            }
        }
        // Anonymous classes retain the external interface on the symbol rather than syntax.
        for(;externalIndex<cls.externalInterfaces.size();externalIndex++)
            collectJavaViews(cls.externalInterfaces.get(externalIndex),List.of(),out,javaSeen);
    }
    private Map<String,String> ownParentBindings(String written,ClassSymbol parent,Map<String,String> bindings) {
        Map<String,String> result=new LinkedHashMap<>();
        if(written!=null) {
            var args=GenericTypes.parse(written).args();
            for(int i=0;i<Math.min(args.size(),parent.syntax.typeParameters.size());i++)
                result.put(parent.syntax.typeParameters.get(i),substitute(args.get(i).canonical(),bindings));
        }
        return result;
    }
    private List<JavaMethodView> externalMethods(ClassSymbol cls) {
        List<JavaTypeView> types=new ArrayList<>();
        collectOwnJavaViews(cls,Map.of(),types,new HashSet<>(),new HashSet<>());
        List<JavaMethodView> result=new ArrayList<>();
        for(var view:types)for(var candidate:view.owner().model().methods()) {
            int flags=candidate.flags().flagsMask();
            if((flags & (0x0001|0x0004))==0 || candidate.methodName().stringValue().startsWith("<") ||
               view.owner().isInterface() && (flags & 0x0008)!=0)continue;
            result.add(new JavaMethodView(view.owner(),view.bindings(),candidate));
        }
        return result;
    }
    private String specializedJavaDescriptor(JavaMethodView view,boolean result,int index,Token token) {
        var method=view.method();
        var erased=method.methodTypeSymbol();
        String fallback=result?erased.returnType().descriptorString():erased.parameterType(index).descriptorString();
        String resolved=specializedJavaReference(view,result,index);
        if(resolved==null)return fallback;
        // Only a substituted generic position may be represented as an Irkut primitive.
        Type t=typeOf(resolved,token);
        return jvmDescriptor(t,t.base()==Type.OBJECT?canonicalClass(resolved,token):null);
    }
    private String specializedJavaReference(JavaMethodView view,boolean result,int index) {
        var generic=JavaInterop.methodSignatureOf(view.method());
        if(generic==null)return null;
        Map<String,String> bindings=new LinkedHashMap<>(view.bindings());
        for(var variable:generic.typeParameters())bindings.remove(variable.identifier());
        return javaViewReference(interop.fromClassfileSig(result?generic.result():generic.arguments().get(index)),bindings);
    }
    private boolean javaGenericOverrideArgumentsMatch(String actual,String expected) {
        if(actual==null || expected==null)return true;
        var a=GenericTypes.parse(actual);var b=GenericTypes.parse(expected);
        // A raw declaration is legal in Java; two explicit instantiations must agree.
        if(a.args().isEmpty() || b.args().isEmpty())return true;
        return sameGenericArgument(a,b);
    }
    private boolean javaParametersMatch(FunctionSymbol fn,JavaMethodView view) {
        if(!fn.syntax.name.equals(view.method().methodName().stringValue()) || fn.parameters.size()!=view.method().methodTypeSymbol().parameterCount())return false;
        for(int i=0;i<fn.parameters.size();i++) {
            Type type=fn.parameters.get(i);
            String actual=jvmDescriptor(type,type.base()==Type.OBJECT?fn.syntax.parameters.get(i).resolvedTypeName:null);
            if(!actual.equals(specializedJavaDescriptor(view,false,i,fn.syntax.token)) ||
               !javaGenericOverrideArgumentsMatch(fn.syntax.parameters.get(i).typeName,specializedJavaReference(view,false,i)))return false;
        }
        return true;
    }
    private boolean javaReturnCompatible(FunctionSymbol fn,JavaMethodView view) {
        String actual=jvmDescriptor(fn.returnType,fn.returnClass);
        String expected=specializedJavaDescriptor(view,true,0,fn.syntax.token);
        if(actual.equals(expected))return javaGenericOverrideArgumentsMatch(fn.syntax.declaredReturnType,specializedJavaReference(view,true,0));
        if(!(expected.startsWith("L") || expected.startsWith("[")) || !(actual.startsWith("L") || actual.startsWith("[")))return false;
        var target=interop.loadDescriptor(expected); var source=interop.loadDescriptor(actual);
        return target!=null && (source!=null?interop.isAssignable(target,source):isSourceAssignableToJava(fn.returnClass,target));
    }
    private FunctionSymbol erasedJavaMethod(JavaMethodView view,Token token) {
        var descriptor=view.method().methodTypeSymbol();
        List<Type> types=new ArrayList<>(); List<Ast.Parameter> params=new ArrayList<>();
        for(var param:descriptor.parameterList()) {
            var jt=interop.loadDescriptor(param.descriptorString()); Type t=JavaInterop.type(jt);
            types.add(t);
            var p=new Ast.Parameter(token,"$bridge$"+params.size(),jt.getName(),null);
            p.resolvedTypeName=t.base()==Type.OBJECT?jt.getName():null;params.add(p);
        }
        var jt=interop.loadDescriptor(descriptor.returnType().descriptorString()); Type t=JavaInterop.type(jt);
        var syntax=new Ast.Function(token,view.method().methodName().stringValue(),params,jt.getName(),null,null);
        int flags=view.method().flags().flagsMask();
        syntax.publicAccess=(flags & 1)!=0; syntax.protectedAccess=(flags & 4)!=0;
        var fn=new FunctionSymbol(syntax,types,t);fn.returnClass=t.base()==Type.OBJECT?jt.getName():null;
        return fn;
    }
    private String exactMethodDescriptor(FunctionSymbol function) {
        StringBuilder b=new StringBuilder("(");
        for(int i=0;i<function.parameters.size();i++) {
            Type t=function.parameters.get(i);
            String name=t.base()==Type.OBJECT?function.syntax.parameters.get(i).resolvedTypeName:null;
            b.append(jvmDescriptor(t,name));
        }
        return b.append(')').append(jvmDescriptor(function.returnType,function.returnClass)).toString();
    }
    private String jvmDescriptor(Type t,String name) {
        if(t.base()!=Type.OBJECT || name==null)return t.descriptor;
        if(name.startsWith("["))return name.replace('.','/');
        String binary=name;
        ClassSymbol own=ownClassSilent(name);
        if(own!=null)binary=(own.syntax.module.isEmpty()?"":own.syntax.module+".")+own.syntax.name;
        return "L"+binary.replace('.','/')+";";
    }
    private void validateExternalConstructors(ClassSymbol cls) {
        boolean needsZeroArg = cls.syntax.constructors.isEmpty();
        for (Ast.Function ctor : cls.syntax.constructors) {
            if (explicitThis(ctor) == null && explicitSuper(ctor) == null) {
                needsZeroArg = true;
                break;
            }
        }
        if (needsZeroArg) {
            List<Type> args=new ArrayList<>(); List<String> names=new ArrayList<>();
            cls.externalSuperConstructor=resolveJava(cls.syntax.token,()->interop.subclassConstructor(cls.externalParent,args,names));
            if(cls.externalSuperConstructor==null || !cls.externalSuperConstructor.parameters().isEmpty())
                fail(cls.syntax.token,"ИРК-ООП-0004","Родителю Java необходим доступный конструктор без параметров или родитель(...): "+cls.externalParent.getName());
        }
    }
    private void validateExternalContracts(ClassSymbol cls,List<JavaMethodView> methods) {
        for(var wanted:methods) {
            int flags=wanted.method().flags().flagsMask();
            if((flags & 0x0400)==0 || (flags & 0x0008)!=0)continue;
            boolean implemented=false;
            for(ClassSymbol own=cls;own!=null && !implemented;own=own.parent)
                for(var fn:own.methods.getOrDefault(wanted.method().methodName().stringValue(),List.of())) {
                    if(fn.staticMember || fn.syntax.abstractMethod || !javaParametersMatch(fn,wanted) || !javaReturnCompatible(fn,wanted))continue;
                    if((flags & 1)!=0 && !fn.publicAccess || (flags & 4)!=0 && !fn.publicAccess && !fn.protectedAccess)continue;
                    registerBridge(cls,fn,erasedJavaMethod(wanted,fn.syntax.token));implemented=true;break;
                }
            if(!implemented)for(var candidate:methods) {
                int mod=candidate.method().flags().flagsMask();
                if((mod & (0x0400|0x0008))!=0 || !candidate.method().methodName().equals(wanted.method().methodName()) ||
                   (flags & 1)!=0 && (mod & 1)==0)continue;
                if(!candidate.method().methodType().stringValue().equals(wanted.method().methodType().stringValue()))continue;
                if(!interop.isAssignable(wanted.owner(),candidate.owner()) && candidate.owner().isInterface())continue;
                // A more specific abstract declaration can cancel a concrete ancestor.
                if(methods.stream().anyMatch(v->v!=candidate && v.owner()!=candidate.owner() &&
                    (v.method().flags().flagsMask() & 0x0400)!=0 &&
                    v.method().methodName().equals(candidate.method().methodName()) &&
                    v.method().methodType().stringValue().equals(candidate.method().methodType().stringValue()) &&
                    interop.isAssignable(candidate.owner(),v.owner())))continue;
                implemented=true;break;
            }
            if(!implemented && !cls.syntax.abstractType)
                fail(cls.syntax.token,"ИРК-ООП-0003","Не реализован Java-метод: "+wanted.owner().getName()+"."+wanted.method().methodName().stringValue()+wanted.method().methodType().stringValue());
        }
    }
    private java.util.Set<ClassSymbol> allInterfaces(ClassSymbol cls) {
        java.util.Set<ClassSymbol> result=new java.util.LinkedHashSet<>();
        collectInterfaces(cls,result,new java.util.HashSet<>());
        return result;
    }
    private void collectInterfaces(ClassSymbol cls,java.util.Set<ClassSymbol> result,java.util.Set<String> seen) {
        if(cls==null||!seen.add(cls.syntax.name))return;
        for(ClassSymbol it:cls.interfaces){result.add(it);collectInterfaces(it,result,seen);}
        collectInterfaces(cls.parent,result,seen);
    }
    private Ast.SuperCall explicitSuper(Ast.Function ctor) {
        if(ctor==null || ctor.body==null)return null;
        Ast.SuperCall found=null;
        for(int i=0;i<ctor.body.statements().size();i++)if(ctor.body.statements().get(i) instanceof Ast.SuperCall call) {
            if(i!=0||found!=null)fail(call.token(),"ИРК-ООП-0004","родитель(...) должен быть первой инструкцией конструктора");
            found=call;
        }
        return found;
    }
    private Ast.ThisCall explicitThis(Ast.Function ctor) {
        if(ctor==null || ctor.body==null)return null;
        Ast.ThisCall found=null;
        for(int i=0;i<ctor.body.statements().size();i++)if(ctor.body.statements().get(i) instanceof Ast.ThisCall call) {
            if(i!=0||found!=null)fail(call.token(),"ИРК-ООП-0004","это(...) должен быть первой инструкцией конструктора");
            found=call;
        }
        return found;
    }
    private void registerEnumSyntheticMethods(ClassSymbol cls) {
        Token tok = cls.syntax.token;
        String arrType = cls.syntax.name + "[]";
        Ast.Function valuesFn = new Ast.Function(tok, "values", List.of(), arrType, null, null);
        valuesFn.ownerClass = cls.syntax.name;
        valuesFn.staticMember = true;
        valuesFn.publicAccess = true;
        FunctionSymbol valuesSym = new FunctionSymbol(valuesFn, List.of(), Type.OBJECT);
        valuesSym.ownerClass = cls.syntax.name;
        valuesSym.returnClass = canonicalClass(arrType, tok);
        valuesSym.analyzed = true;
        valuesFn.symbol = valuesSym;
        cls.methods.computeIfAbsent("values", k -> new ArrayList<>()).add(valuesSym);

        Ast.Parameter nameParam = new Ast.Parameter(tok, "имя", "строка", null);
        Ast.Function valueOfFn = new Ast.Function(tok, "valueOf", List.of(nameParam), cls.syntax.name, null, null);
        valueOfFn.ownerClass = cls.syntax.name;
        valueOfFn.staticMember = true;
        valueOfFn.publicAccess = true;
        FunctionSymbol valueOfSym = new FunctionSymbol(valueOfFn, List.of(Type.STRING), Type.OBJECT);
        valueOfSym.ownerClass = cls.syntax.name;
        valueOfSym.returnClass = cls.syntax.name;
        valueOfSym.analyzed = true;
        valueOfFn.symbol = valueOfSym;
        cls.methods.computeIfAbsent("valueOf", k -> new ArrayList<>()).add(valueOfSym);
    }
    private void analyzeEnumEntries(ClassSymbol cls) {
        int symbolCountBefore = symbols.size();
        for (Ast.EnumEntry entry : cls.syntax.enumEntries) {
            if (cls.constructors.isEmpty()) {
                if (!entry.arguments().isEmpty())
                    fail(entry.token(), "ИРК-ФУН-0006", "Перечисление " + cls.syntax.name + " не имеет конструктора с параметрами");
                cls.enumEntryInits.add(new EnumEntryInit(entry, null, null));
            } else {
                ConstructorResolution res = resolveConstructorOverload(cls, entry.arguments(), java.util.Map.of(), entry.token(), null, false, true);
                cls.enumEntryInits.add(new EnumEntryInit(entry, res.target(), res.invocation()));
            }
        }
        cls.staticInitializerTemps.addAll(symbols.subList(symbolCountBefore, symbols.size()));
    }

    private record ConstructorResolution(FunctionSymbol target, irkut.ir.InvocationPlan invocation) {}

    private boolean isSubclassOf(ClassSymbol sub, ClassSymbol sup) {
        for (ClassSymbol cur = sub; cur != null; cur = cur.parent) {
            if (cur == sup) return true;
        }
        return false;
    }

    private boolean isConstructorAccessible(ClassSymbol cls, FunctionSymbol ctor,
                                            boolean checkProtectedForSubclass, boolean allowPrivate) {
        if (allowPrivate) return true;
        if (ctor.syntax.moduleInternal && !cls.syntax.module.equals(moduleNow())) return false;
        if (ctor.publicAccess) return true;
        if (currentClass != null && currentClass.syntax.name.equals(cls.syntax.name)) return true;
        if (ctor.protectedAccess && (checkProtectedForSubclass || (currentClass != null && isSubclassOf(currentClass, cls)))) {
            return true;
        }
        return false;
    }

    private ConstructorResolution resolveConstructorOverload(ClassSymbol cls, List<Ast.Argument> arguments,
                                                             java.util.Map<String, String> classTypes, Token token,
                                                             FunctionSymbol excludeSelf,
                                                             boolean checkProtectedForSubclass, boolean allowPrivate) {
        if (cls.constructors.isEmpty()) {
            if (!arguments.isEmpty())
                fail(token, "ИРК-ФУН-0006", "Конструктор без параметров: " + cls.syntax.name);
            return new ConstructorResolution(null, null);
        }
        java.util.Set<String> suppliedNames = new java.util.HashSet<>();
        List<Type> args = new ArrayList<>();
        for (Ast.Argument arg : arguments) {
            if (arg.name() != null && !suppliedNames.add(arg.name()))
                fail(arg.token(), "ИРК-ФУН-0007", "Повторный именованный аргумент конструктора: " + arg.name());
            if (isFunctionalExpr(arg.value())) {
                args.add(null);
            } else {
                Type actual = expr(arg.value());
                if (actual == Type.VOID) fail(arg.token(), "ИРК-ТИП-0601", "Аргумент конструктора не может быть ничего");
                args.add(actual);
            }
        }
        FunctionSymbol chosen = null;
        int[] chosenMapping = null;
        int bestCost = Integer.MAX_VALUE;
        int bestDefaults = Integer.MAX_VALUE;
        boolean ambiguous = false;
        FunctionSymbol inaccessibleMatch = null;
        for (FunctionSymbol candidate : cls.constructors) {
            if (candidate == excludeSelf) continue;
            int n = candidate.parameters.size();
            if (args.size() > n) continue;
            boolean good = true;
            int cost = 0, defaults = 0, position = 0;
            boolean[] used = new boolean[n];
            int[] mapping = new int[args.size()];
            for (int i = 0; i < args.size(); i++) {
                Ast.Argument supplied = arguments.get(i);
                int at;
                if (supplied.name() == null) at = position++;
                else {
                    at = -1;
                    for (int j = 0; j < n; j++) {
                        if (candidate.syntax.parameters.get(j).name.equals(supplied.name())) { at = j; break; }
                    }
                }
                if (at < 0 || at >= n || used[at]) { good = false; break; }
                used[at] = true;
                mapping[i] = at;
                String requiredName = substitute(parameterName(candidate.syntax.parameters.get(at)), classTypes);
                if (supplied.value() instanceof Ast.Lambda lam) {
                    LambdaTarget lt = resolveLambdaTargetFromName(requiredName, token);
                    if (lt == null || lt.paramTypes().size() != lam.parameters.size()) { good = false; break; }
                    continue;
                }
                if (supplied.value() instanceof Ast.MethodRef) {
                    LambdaTarget lt = resolveLambdaTargetFromName(requiredName, token);
                    if (lt == null) { good = false; break; }
                    continue;
                }
                Type expected = typeOf(requiredName, supplied.token());
                Type actual = contextualFloatLiteral(supplied.value(), args.get(i), expected, supplied.token());
                if (actual != candidate.parameters.get(at)) cost++;
                if (!assignable(actual, expected)
                        || (expected.base() == Type.OBJECT && !classesCompatible(supplied.value().className, canonicalClass(requiredName, supplied.token())))
                        || !genericAssignable(supplied.value(), typeSignature(requiredName), supplied.token())) {
                    good = false;
                    break;
                }
            }
            if (!good) continue;
            for (int i = 0; i < n; i++) {
                if (!used[i]) {
                    if (candidate.syntax.parameters.get(i).defaultValue == null) { good = false; break; }
                    defaults++;
                }
            }
            if (!good) continue;
            if (!isConstructorAccessible(cls, candidate, checkProtectedForSubclass, allowPrivate)) {
                inaccessibleMatch = candidate;
                continue;
            }
            if (cost < bestCost || (cost == bestCost && defaults < bestDefaults)) {
                chosen = candidate;
                chosenMapping = mapping;
                bestCost = cost;
                bestDefaults = defaults;
                ambiguous = false;
            } else if (cost == bestCost && defaults == bestDefaults) {
                ambiguous = true;
            }
        }
        if (ambiguous) fail(token, "ИРК-ФУН-0005", "Неоднозначный вызов конструктора: " + cls.syntax.name);
        if (chosen == null) {
            if (inaccessibleMatch != null) fail(token, "ИРК-ДОСТ-0001", "Конструктор недоступен (приватный или защищённый): " + cls.syntax.name);
            fail(token, "ИРК-ФУН-0006", "Нет подходящего конструктора: " + cls.syntax.name);
        }
        for (int i = 0; i < arguments.size(); i++) {
            Ast.Argument supplied = arguments.get(i);
            String requiredName = substitute(parameterName(chosen.syntax.parameters.get(chosenMapping[i])), classTypes);
            Type expected = typeOf(requiredName, supplied.token());
            if (isFunctionalExpr(supplied.value())) {
                analyzeFunctional(supplied.value(), resolveLambdaTargetFromName(requiredName, supplied.token()));
            } else {
                contextualFloatLiteral(supplied.value(), supplied.value().type, expected, supplied.token());
            }
            checkPlatform(supplied.value(), expected);
        }
        return new ConstructorResolution(chosen, planInvocation(chosen, arguments, chosenMapping));
    }

    private boolean isFunctionalExpr(Ast.Expr expr) {
        return expr instanceof Ast.Lambda || expr instanceof Ast.MethodRef;
    }

    private JavaInterop.ArgHint functionalArgHint(Ast.Expr expr) {
        if (expr instanceof Ast.Lambda lam) return lambdaArgHint(lam);
        return JavaInterop.ArgHint.ofLambda(-1, false, false);
    }

    private Type analyzeFunctional(Ast.Expr expr, LambdaTarget target) {
        if (expr instanceof Ast.Lambda lam) return analyzeLambda(lam, target);
        if (expr instanceof Ast.MethodRef mref) return analyzeMethodRef(mref, target);
        return expr(expr);
    }

    private void checkPlatform(Ast.Expr value, Type target) {
        if (value != null && value.platformNullable && value.type != null && !value.type.nullable()
                && target != null && !target.nullable() && target.reference() && target != Type.NULL)
            value.implicitPlatformCheck = true;
    }

    private Type analyzeWithTarget(Ast.Expr expr, String targetTypeName, Token token) {
        if (expr instanceof Ast.Lambda lam && targetTypeName != null) {
            return analyzeLambda(lam, resolveLambdaTargetFromName(targetTypeName, token));
        }
        if (expr instanceof Ast.MethodRef mref && targetTypeName != null) {
            return analyzeMethodRef(mref, resolveLambdaTargetFromName(targetTypeName, token));
        }
        return expr(expr);
    }

    private String irkutArrayElement(String className) {
        if (className == null || !className.startsWith("[L") || !className.endsWith(";")) return null;
        String elem = className.substring(2, className.length() - 1);
        return ownClassSilent(elem) != null ? elem : null;
    }

    private void ensureAnalyzed(FunctionSymbol function) {
        if (function.analyzed || function.syntax.abstractMethod) return;
        if (function.analyzing) {
            if (function.returnType == null) fail(function.syntax.token, "ИРК-ФУН-0003", "Рекурсивной функции необходим явный тип результата");
            return;
        }
        List<Map<String, Symbol>> savedScopes = scopes;
        List<Symbol> savedSymbols = symbols;
        int savedSlot = nextSlot;
        FunctionSymbol savedFunction = currentFunction;
        ClassSymbol savedClass = currentClass;
        List<Type> savedReturns = returnTypes;
        boolean savedCleanup=hasCleanup;
        hasCleanup=false;
        java.util.List<String> savedReturnClasses=returnClasses;
        java.util.List<String> savedReturnGenerics=returnGenerics;
        function.analyzing = true;
        scopes = new ArrayList<>();
        scopes.add(new HashMap<>());
        symbols = new ArrayList<>();
        nextSlot = 0;
        currentFunction = function;
        currentClass = function.ownerClass == null ? null : classes.get(function.ownerClass);
        returnTypes = new ArrayList<>();returnClasses=new ArrayList<>();returnGenerics=new ArrayList<>();
        if (currentClass != null && !function.staticMember) {
            Symbol thiz = new Symbol("это", Type.OBJECT, false, 0, currentClass.syntax.name);
            scopes.getLast().put("это", thiz); symbols.add(thiz); nextSlot = 1;
            if (currentClass.syntax.enumType && function.syntax.constructor) {
                Symbol enumName = new Symbol("$enum$name", Type.STRING, false, 1);
                Symbol enumOrd = new Symbol("$enum$ordinal", Type.INT, false, 2);
                symbols.add(enumName);
                symbols.add(enumOrd);
                nextSlot = 3;
            }
        }
        try {
            for (int i = 0; i < function.syntax.parameters.size(); i++) {
                Ast.Parameter param = function.syntax.parameters.get(i);
                if (scopes.getLast().containsKey(param.name)) fail(param.token, "ИРК-ИМЯ-0002", "Повторный параметр: " + param.name);
                Type type = function.parameters.get(i);
                Symbol symbol = new Symbol(param.name, type, false, nextSlot, type.base() == Type.OBJECT ? canonicalClass(param.typeName,param.token) : null);
                symbol.genericType=typeSignature(parameterName(param));
                nextSlot += type.slots;
                scopes.getLast().put(param.name, symbol);
                symbols.add(symbol);
                param.symbol = symbol;
            }
            java.util.Map<String, Symbol> parametersInScope = scopes.getLast();
            parametersInScope.clear();
            if (currentClass != null && !function.staticMember) parametersInScope.put("это", symbols.getFirst());
            for (int i = 0; i < function.syntax.parameters.size(); i++) {
                Ast.Parameter param = function.syntax.parameters.get(i);
                if (param.defaultValue != null) {
                    if(param.defaultValue instanceof Ast.ListLiteral list)list.expectedType=param.typeName;
                    Type actual = analyzeWithTarget(param.defaultValue, param.typeName, param.token);
                    Type expected = function.parameters.get(i);
                    actual=contextualFloatLiteral(param.defaultValue,actual,expected,param.token);
                    checkPlatform(param.defaultValue, expected);
                    if (actual == Type.VOID || !assignable(actual, expected) || !genericAssignable(param.defaultValue,typeSignature(param.typeName),param.token))
                        fail(param.token, "ИРК-ФУН-0008", "Значение по умолчанию несовместимо с типом параметра: " + param.name);
                }
                parametersInScope.put(param.name, param.symbol);
            }
            if (function.syntax.nativeSpec != null) {
                irkut.ir.irkir.NativeSignature.verify(function, name -> {
                    var own=classes.get(name);
                    return own!=null ? own.syntax.denseType : name!=null && interop.readIrkutMetadata(name).map(m->m.layout().startsWith("dense:v1:")).orElse(false);
                });
            } else if (function.syntax.expressionBody != null) {
                Type expressionType = analyzeWithTarget(function.syntax.expressionBody, function.syntax.declaredReturnType, function.syntax.token);
                checkPlatform(function.syntax.expressionBody, function.returnType == null ? expressionType : function.returnType);
                if (expressionType == Type.VOID) fail(function.syntax.token, "ИРК-ФУН-0002", "Тело функции => должно возвращать значение");
                if (function.returnType == null) {
                    function.returnType = expressionType;
                    if (expressionType == Type.OBJECT) function.returnClass = function.syntax.expressionBody.className;
                    function.genericReturn=function.syntax.expressionBody.genericType;
                }
                else if (!assignable(expressionType, function.returnType)
                        || !genericAssignable(function.syntax.expressionBody,typeSignature(function.syntax.declaredReturnType),function.syntax.token))
                    fail(function.syntax.token, "ИРК-ТИП-0601", "Несовместимый тип результата функции");
                if (function.returnType == Type.VOID) fail(function.syntax.token, "ИРК-ФУН-0002", "Выражение => не может возвращать ничего");
            } else {
                for (Ast.Stmt stmt : function.syntax.body.statements()) analyze(stmt);
                if (function.returnType == null) {
                    Type inferred = null;
                    for (Type type : returnTypes) {
                        if (inferred == null) inferred = type;
                        else if (inferred != type) {
                            Type common = commonNumber(inferred, type);
                            if (common == null) fail(function.syntax.token, "ИРК-ФУН-0002", "Разные несовместимые типы возвращаемых значений");
                            inferred = common;
                        }
                    }
                    function.returnType = inferred == null ? Type.VOID : inferred;
                    if(function.returnType==Type.OBJECT) {
                        String cl=returnClasses.getFirst();
                        for(String candidate:returnClasses) if(!java.util.Objects.equals(cl,candidate))
                            fail(function.syntax.token,"ИРК-ТИП-0601","Несовместимые классы в ветках функции");
                        function.returnClass=cl;
                        String gen=returnGenerics.getFirst();
                        for(String candidate:returnGenerics) if(!java.util.Objects.equals(gen,candidate))
                            fail(function.syntax.token,"ИРК-ОБОБ-0001","Разные параметры коллекций в ветках функции");
                        function.genericReturn=gen;
                    }
                }
                new DefiniteAssignment(sourceNow()).verify(function.syntax.body,symbols);
                ControlFlow.Result flow = new ControlFlow().analyze(function.syntax.body);
                if(flow.unreachable()!=null)
                    fail(flow.unreachable(),"ИРК-ПОТОК-0001","Недостижимая инструкция после безусловного выхода");
                if (function.returnType != Type.VOID && flow.canFallThrough()) {
                    fail(function.syntax.token, "ИРК-ФУН-0001", "Не все пути функции возвращают значение: " + function.syntax.name);
                }
            }
            if(hasCleanup && function.returnType != Type.VOID) {
                Symbol temp=new Symbol("$irk$return$"+nextSlot,function.returnType,false,nextSlot,function.returnClass);
                symbols.add(temp);nextSlot+=function.returnType.slots;
                function.returnTemp=temp;
            }
            function.locals = List.copyOf(symbols);
            function.maxLocals = nextSlot;
            function.analyzed = true;
        } finally {
            function.analyzing = false;
            scopes = savedScopes;
            symbols = savedSymbols;
            nextSlot = savedSlot;
            currentFunction = savedFunction;
            currentClass = savedClass;
            returnTypes = savedReturns;returnClasses=savedReturnClasses;returnGenerics=savedReturnGenerics;
            hasCleanup=savedCleanup;
        }
    }

    private Ast.Block lowerUsing(List<Ast.Resource> resources,int index,Ast.Block body) {
        if(index==resources.size())return body;
        Ast.Resource resource=resources.get(index);
        Ast.Var variable=new Ast.Var(resource.token(),false,resource.name(),null,resource.initialValue());
        Ast.Name ref=new Ast.Name(resource.token(),resource.name());
        Ast.MethodCall close=new Ast.MethodCall(resource.token(),ref,"close",List.of());
        Ast.Block finallyBody=new Ast.Block(List.of(new Ast.ExpressionStmt(resource.token(),close)));
        Ast.TryCatch guard=new Ast.TryCatch(resource.token(),lowerUsing(resources,index+1,body),List.of(),finallyBody);
        guard.resourceCleanup=true;
        return new Ast.Block(List.of(variable,guard));
    }
    private Ast.Var findUsingVar(Ast.Block block,String name) {
        for(Ast.Stmt s:block.statements()) {
            if(s instanceof Ast.Var v && v.name.equals(name))return v;
            if(s instanceof Ast.TryCatch t) {
                Ast.Var found=findUsingVar(t.body,name);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static Ast.Literal unwrapNumericLiteral(Ast.Expr expr) {
        if (expr instanceof Ast.Literal lit) return lit;
        if (expr instanceof Ast.Unary unary && (unary.operator.equals("-") || unary.operator.equals("+"))
                && unary.value instanceof Ast.Literal lit) return lit;
        return null;
    }
    private static BigInteger signedIntLiteralValue(Ast.Expr expr) {
        if (expr instanceof Ast.Literal lit && lit.value instanceof BigInteger b) return b;
        if (expr instanceof Ast.Unary unary && unary.value instanceof Ast.Literal lit && lit.value instanceof BigInteger b) {
            if (unary.operator.equals("-")) return b.negate();
            if (unary.operator.equals("+")) return b;
        }
        return null;
    }
    private static JavaInterop.ArgHint argHint(Ast.Expr expr) {
        Ast.Literal lit = unwrapNumericLiteral(expr);
        if (lit == null) return JavaInterop.ArgHint.NONE;
        if (lit.value instanceof Double d && expr.type == Type.DOUBLE && !Float.isInfinite(d.floatValue()))
            return new JavaInterop.ArgHint(true, null);
        if (lit.value instanceof BigInteger && (expr.type == Type.INT || expr.type == Type.LONG))
            return new JavaInterop.ArgHint(false, signedIntLiteralValue(expr));
        return JavaInterop.ArgHint.NONE;
    }
    private void applyJavaLiteralNarrowing(Ast.Expr arg, JavaInterop.JavaType target, Token where) {
        if (target == null) return;
        String tname = target.getName();
        if (target == JavaInterop.JavaType.FLOAT || "java.lang.Float".equals(tname)) {
            contextualFloatLiteral(arg, arg.type, Type.FLOAT, where);
        } else if (target == JavaInterop.JavaType.BYTE || "java.lang.Byte".equals(tname)) {
            contextualFloatLiteral(arg, arg.type, Type.BYTE, where);
        } else if (target == JavaInterop.JavaType.SHORT || "java.lang.Short".equals(tname)) {
            contextualFloatLiteral(arg, arg.type, Type.SHORT, where);
        }
    }
    private Type contextualFloatLiteral(Ast.Expr initializer, Type actual, Type target, Token where) {
        Type baseTarget = target.base();
        if (baseTarget == Type.FLOAT && actual == Type.DOUBLE) {
            Ast.Literal literal = unwrapNumericLiteral(initializer);
            if (literal == null || !(literal.value instanceof Double number)) return actual;
            if (Float.isInfinite(number.floatValue()))
                fail(where, "ИРК-ЧИС-0001", "Литерал не помещается в дробное32");
            literal.type = Type.FLOAT;
            initializer.type = Type.FLOAT;
            return Type.FLOAT;
        }
        if ((baseTarget == Type.BYTE || baseTarget == Type.SHORT) && actual == Type.INT) {
            BigInteger value = signedIntLiteralValue(initializer);
            if (value != null) {
                long min = baseTarget == Type.BYTE ? Byte.MIN_VALUE : Short.MIN_VALUE;
                long max = baseTarget == Type.BYTE ? Byte.MAX_VALUE : Short.MAX_VALUE;
                if (value.compareTo(BigInteger.valueOf(min)) >= 0 && value.compareTo(BigInteger.valueOf(max)) <= 0) {
                    Ast.Literal literal = unwrapNumericLiteral(initializer);
                    if (literal != null) literal.type = baseTarget;
                    initializer.type = baseTarget;
                    return baseTarget;
                }
            }
        }
        return actual;
    }

    private void analyze(Ast.Stmt stmt) {
        if (stmt instanceof Ast.ThisCall call) {
            if (currentFunction == null || !currentFunction.syntax.constructor || currentClass == null)
                fail(call.token(), "ИРК-ООП-0004", "это(...) допустим только в конструкторе класса");
            Ast.ThisCall expected = explicitThis(currentFunction.syntax);
            if (expected != call) fail(call.token(), "ИРК-ООП-0004", "это(...) должен быть первой инструкцией конструктора");
            ConstructorResolution res = resolveConstructorOverload(currentClass, call.arguments(), java.util.Map.of(), call.token(), null, false, true);
            call.target = res.target();
            call.invocation = res.invocation();
            return;
        }
        if (stmt instanceof Ast.SuperCall call) {
            if(currentFunction==null || !currentFunction.syntax.constructor || currentClass==null ||
                (currentClass.parent==null && currentClass.externalParent==null) || currentClass.syntax.enumType)
                fail(call.token(),"ИРК-ООП-0004","родитель(...) допустим только в конструкторе подкласса");
            Ast.SuperCall expected=explicitSuper(currentFunction.syntax);
            if(expected!=call)fail(call.token(),"ИРК-ООП-0004","родитель(...) должен быть первой инструкцией конструктора");
            if(currentClass.externalParent!=null) {
                List<Type> types=new ArrayList<>(); List<String> names=new ArrayList<>();
                List<JavaInterop.ArgHint> hints=new ArrayList<>();
                for(Ast.Argument arg:call.arguments()) {
                    if(arg.name()!=null)fail(arg.token(),"ИРК-ООП-0004","Именованные Java super-аргументы не поддерживаются");
                    if (isFunctionalExpr(arg.value())) {
                        types.add(null); names.add(null);
                        hints.add(functionalArgHint(arg.value()));
                    } else {
                        types.add(expr(arg.value()));names.add(arg.value().className);
                        hints.add(argHint(arg.value()));
                    }
                }
                JavaInterop.ResolvedConstructor resolvedSuper = resolveJava(call.token(),()->
                    interop.subclassConstructor(currentClass.externalParent,types,names,hints));
                if(resolvedSuper==null || !resolvedSuper.supportedArguments())
                    fail(call.token(),"ИРК-ООП-0004","Нет доступного Java-конструктора родителя для переданных аргументов");
                call.javaConstructor = resolvedSuper;
                currentClass.externalSuperConstructor = resolvedSuper;
                for(int i=0;i<call.arguments().size();i++) {
                    Ast.Expr value = call.arguments().get(i).value();
                    if (isFunctionalExpr(value)) {
                        JavaInterop.JavaType paramCls = resolvedSuper.argumentType(i);
                        JavaInterop.GenericSig gParam = resolvedSuper.genericArgumentType(i);
                        analyzeFunctional(value, resolveLambdaTargetFromJava(paramCls, gParam, null, call.arguments().get(i).token()));
                    } else {
                        applyJavaLiteralNarrowing(value,resolvedSuper.argumentType(i),call.arguments().get(i).token());
                    }
                }
                return;
            }
            java.util.Map<String, String> parentBindings = inheritedBindings(null, currentClass, currentClass.parent, call.token());
            ConstructorResolution res = resolveConstructorOverload(currentClass.parent, call.arguments(), parentBindings, call.token(), null, true, false);
            call.target = res.target();
            call.invocation = res.invocation();
            return;
        }
        if (stmt instanceof Ast.WhenStmt when) {
            analyzeWhenStmt(when);
            return;
        }
        if (stmt instanceof Ast.Return ret) {
            if (currentFunction == null) fail(ret.token(), "ИРК-ФУН-0004", "вернуть допустимо только внутри функции");
            if(ret.value() instanceof Ast.ListLiteral list)list.expectedType=currentFunction.syntax.declaredReturnType;
            Type type = ret.value() == null ? Type.VOID
                    : analyzeWithTarget(ret.value(), currentFunction.syntax.declaredReturnType, ret.token());
            if(ret.value()!=null && currentFunction.returnType!=null)
                type=contextualFloatLiteral(ret.value(),type,currentFunction.returnType,ret.token());
            if (ret.value() != null && type == Type.VOID)
                fail(ret.token(), "ИРК-ФУН-0002", "Значение типа ничего нельзя возвращать выражением");
            checkPlatform(ret.value(), currentFunction.returnType == null ? type : currentFunction.returnType);
            boolean objectWildcardReturn = currentFunction.returnType == Type.OBJECT
                    && "java.lang.Object".equals(currentFunction.returnClass)
                    && type != Type.VOID && type != Type.NULL && !type.nullable();
            if (currentFunction.returnType != null && !objectWildcardReturn && (!assignable(type, currentFunction.returnType)
                    || !classesCompatible(ret.value() == null ? null : ret.value().className, currentFunction.returnClass)
                    || !(ret.value()==null ? genericCompatible(null,typeSignature(currentFunction.syntax.declaredReturnType)) :
                        genericAssignable(ret.value(),typeSignature(currentFunction.syntax.declaredReturnType),ret.token())))) {
                fail(ret.token(), "ИРК-ФУН-0002", "Тип возвращаемого значения не совпадает с типом функции");
            }
            returnTypes.add(type);
            returnClasses.add(ret.value()==null?null:ret.value().className);
            returnGenerics.add(ret.value()==null?null:ret.value().genericType);
            return;
        }
        if (stmt instanceof Ast.IndexAssign assign) {
            Type receiver=expr(assign.receiver);
            JavaInterop.JavaType arrayClass=interop.load(assign.receiver.className==null?"":assign.receiver.className);
            String irkutElem = arrayClass == null ? irkutArrayElement(assign.receiver.className) : null;
            if(arrayClass!=null && arrayClass.isArray()) {
                checkPlatform(assign.receiver, assign.receiver.type);
                if(receiver.nullable())fail(assign.token,"ИРК-NULL-0001","Нельзя индексировать nullable Java-массив");
                if(expr(assign.index)!=Type.INT)fail(assign.token,"ИРК-ТИП-0601","Индекс Java-массива должен быть целым");
                JavaInterop.JavaType component=arrayClass.getComponentType();
                assign.javaArrayComponent=component;
                if (assign.operator.equals("=")) {
                    Type actual=expr(assign.value);
                    if(interop.parameterScore(component,actual,assign.value.className,argHint(assign.value))==Integer.MAX_VALUE)
                        fail(assign.token,"ИРК-ТИП-0601","Несовместимое значение элемента Java-массива");
                    applyJavaLiteralNarrowing(assign.value,component,assign.token);
                    return;
                }
                Type elemType = JavaInterop.type(component);
                Type valType = expr(assign.value);
                valType = contextualFloatLiteral(assign.value, valType, elemType, assign.token);
                boolean validCompound = isValidCompoundAssign(elemType, valType, assign.operator);
                if (!validCompound) fail(assign.token, "ИРК-ТИП-0601", "Недопустимое составное присваивание элементу Java-массива");
                Symbol rTmp = new Symbol("$irk$arr$" + nextSlot, Type.OBJECT, false, nextSlot++, assign.receiver.className);
                Symbol iTmp = new Symbol("$irk$idx$" + nextSlot, Type.INT, false, nextSlot++);
                Symbol vTmp = new Symbol("$irk$val$" + nextSlot, elemType, false, nextSlot, elemType == Type.OBJECT ? component.getName() : null);
                nextSlot += elemType.slots;
                symbols.add(rTmp); symbols.add(iTmp); symbols.add(vTmp);
                assign.receiverTemp = rTmp; assign.indexTemp = iTmp; assign.valueTemp = vTmp;
                return;
            }
            if (irkutElem != null) {
                if (receiver.nullable()) fail(assign.token, "ИРК-NULL-0001", "Нельзя индексировать nullable-массив");
                if (expr(assign.index) != Type.INT) fail(assign.token, "ИРК-ТИП-0601", "Индекс массива должен быть целым");
                if (!assign.operator.equals("=")) fail(assign.token, "ИРК-ТИП-0601", "Составное присваивание недопустимо для массива объектов " + irkutElem);
                Type actual = expr(assign.value);
                if ((actual != Type.OBJECT && actual != Type.NULL) || (actual == Type.OBJECT && !classesCompatible(assign.value.className, irkutElem)))
                    fail(assign.token, "ИРК-ТИП-0601", "Несовместимое значение элемента массива " + irkutElem);
                assign.javaArrayComponent = interop.load("java.lang.Object");
                return;
            }
            if(receiver.nullable())fail(assign.token,"ИРК-NULL-0001","Индексное присваивание nullable-коллекции недопустимо без проверки");
            String signature=assign.receiver.genericType;
            if(signature==null)fail(assign.token,"ИРК-ОБОБ-0002","Индексное присваивание требует типизированную коллекцию");
            String kind=GenericTypes.parse(signature).shortName();
            boolean memory=memorySlice(assign.receiver);
            String suffix=memory?memoryElementPrimitive(assign.receiver,assign.token):null;
            String setter=memory?(suffix==null?"установить":"установить_"+suffix):switch(kind) {case "Список", "Массив"->"установить";case "Словарь"->"положить";
                default->null;};
            if(setter==null)fail(assign.token,"ИРК-ОБОБ-0002","Множество не поддерживает индексное присваивание");
            if(assign.operator.equals("=")) {
                if(assign.value instanceof Ast.ListLiteral list) {
                    GenericTypes.Reference generic=GenericTypes.parse(signature);
                    list.expectedType=(kind.equals("Список")||kind.equals("Массив"))?generic.args().getFirst().canonical():generic.args().get(1).canonical();
                }
                assign.lowered=new Ast.MethodCall(assign.token,assign.receiver,setter,
                    List.of(new Ast.Argument(assign.index.token,null,assign.index),new Ast.Argument(assign.value.token,null,assign.value)));
                expr(assign.lowered);
                return;
            }
            Type idxType = expr(assign.index);
            Symbol rTmp = new Symbol("$irk$col$" + nextSlot, receiver, false, nextSlot, assign.receiver.className);
            rTmp.genericType = assign.receiver.genericType;
            nextSlot += receiver.slots;
            Symbol iTmp = new Symbol("$irk$idx$" + nextSlot, idxType, false, nextSlot, assign.index.className);
            iTmp.genericType = assign.index.genericType;
            nextSlot += idxType.slots;
            symbols.add(rTmp); symbols.add(iTmp);
            assign.receiverTemp = rTmp; assign.indexTemp = iTmp;
            scopes.add(new HashMap<>());
            scopes.getLast().put(rTmp.name, rTmp);
            scopes.getLast().put(iTmp.name, iTmp);
            try {
                Ast.Name recvRef = new Ast.Name(assign.token, rTmp.name);
                Ast.Name idxRef = new Ast.Name(assign.index.token, iTmp.name);
                Ast.MethodCall getCall = new Ast.MethodCall(assign.token, recvRef, suffix==null?"получить":"получить_"+suffix,
                        List.of(new Ast.Argument(assign.index.token, null, idxRef)));
                String binOp = assign.operator.substring(0, assign.operator.length() - 1);
                Ast.Expr combined = new Ast.Binary(assign.token, getCall, binOp, assign.value);
                GenericTypes.Reference generic = GenericTypes.parse(signature);
                GenericTypes.Reference valRef = (memory || kind.equals("Список") || kind.equals("Массив"))
                        ? generic.args().getFirst() : generic.args().get(1);
                Type elemType = elementType(valRef, assign.token);
                if (elemType == Type.BYTE || elemType == Type.SHORT || elemType == Type.CHAR) {
                    combined = new Ast.TypeCast(assign.token, combined, valRef.canonical(), false);
                }
                assign.getterCall = getCall;
                assign.lowered = new Ast.MethodCall(assign.token, recvRef, setter,
                        List.of(new Ast.Argument(assign.index.token, null, idxRef),
                                new Ast.Argument(assign.value.token, null, combined)));
                expr(assign.lowered);
            } finally {
                scopes.removeLast();
            }
            return;
        }
        if (stmt instanceof Ast.ExpressionStmt statement) {
            if (!(statement.value() instanceof Ast.Call) && !(statement.value() instanceof Ast.MethodCall)
                    && !(statement.value() instanceof Ast.NewObject) && !(statement.value() instanceof Ast.AnonymousClass))
                fail(statement.token(), "ИРК-СИН-0001", "Самостоятельным выражением допустим только вызов функции или создание объекта");
            expr(statement.value());
            return;
        }
        if (stmt instanceof Ast.Var variable) {
            if (scopes.getLast().containsKey(variable.name)) {
                fail(variable.token, "ИРК-ИМЯ-0002", "Повторное объявление: " + variable.name);
            }
            if(variable.init instanceof Ast.ListLiteral list && variable.declaredType!=null)
                list.expectedType=variable.declaredType;
            Type sourceType = variable.init == null ? null
                    : analyzeWithTarget(variable.init, variable.declaredType, variable.token);
            Type targetType = variable.declaredType == null || variable.declaredType.equals("число")
                    ? (sourceType == null ? Type.VOID : variable.init.platformNullable ? sourceType.asNullable() : sourceType)
                    : typeOf(variable.declaredType, variable.token);
            if(sourceType == null && (variable.declaredType == null || variable.declaredType.equals("число")))
                fail(variable.token,"ИРК-ТИП-0601","Переменной без инициализатора требуется конкретный тип");
            if(variable.init != null) {
                checkPlatform(variable.init, targetType);
                if(targetType==Type.NULL) fail(variable.token,"ИРК-ТИП-0601","Для пусто нужен явный nullable-тип");
                if(sourceType == Type.VOID || targetType == Type.VOID)
                    fail(variable.token,"ИРК-ТИП-0601","Значение типа ничего нельзя хранить в переменной");
                sourceType=contextualFloatLiteral(variable.init,sourceType,targetType,variable.token);
                if(!assignable(sourceType,targetType))
                    fail(variable.token,"ИРК-ТИП-0601","Нельзя присвоить " + sourceType + " типу " + targetType);
            } else if(targetType == Type.VOID || targetType == Type.NULL)
                fail(variable.token,"ИРК-ТИП-0601","Недопустимый тип переменной без инициализатора");
            String className = targetType.base() == Type.OBJECT ? canonicalClass(variable.declaredType == null ? variable.init.className : variable.declaredType,variable.token) : null;
            if(variable.init != null && !classesCompatible(variable.init.className,className))
                fail(variable.token,"ИРК-ТИП-0601","Несовместимые классы");
            String typeArgs=variable.declaredType==null ? variable.init.genericType : typeSignature(variable.declaredType);
            if(variable.init != null && variable.init.type != Type.NULL && !genericAssignable(variable.init,typeArgs,variable.token))
                fail(variable.token,"ИРК-ОБОБ-0001","Несовместимые параметры типов: "+variable.init.genericType+" и "+typeArgs);
            Symbol sym = new Symbol(variable.name, targetType, variable.mutable, nextSlot, className);
            sym.declaredUninitialized = variable.init == null;
            if(!variable.mutable && variable.init!=null && "иркут.физика.Величина".equals(className))
                sym.scienceDimension=ScienceDimensions.of(variable.init);
            sym.genericType=typeArgs;
            nextSlot += targetType.slots;
            scopes.getLast().put(variable.name, sym);
            symbols.add(sym);
            variable.symbol = sym;
            return;
        }
        if (stmt instanceof Ast.MemberAssign assign) {
            if(assign.member.safe)fail(assign.token,"ИРК-NULL-0004","?. не допускается в левой части присваивания");
            Type type = expr(assign.member);
            var dense=denseIndex(assign.member);
            String denseSuffix=memoryPrimitive(type);
            if(dense!=null && denseSuffix!=null) {
                Ast.Expr recv=dense.index.object, idx=dense.index.arguments.getFirst().value();
                var path=new Ast.Argument(assign.token,null,new Ast.Literal(assign.token,dense.path));
                var lower=new Ast.IndexAssign(assign.token,recv,idx,assign.operator,assign.value);
                String setterName="установить_"+denseSuffix;
                if(assign.operator.equals("=")) {
                    lower.lowered=new Ast.MethodCall(assign.token,recv,setterName,List.of(new Ast.Argument(idx.token,null,idx),path,new Ast.Argument(assign.value.token,null,assign.value)));
                    expr(lower.lowered);
                } else {
                    var rTmp=new Symbol("$irk$dense$"+nextSlot,recv.type,false,nextSlot,recv.className);
                    nextSlot+=recv.type.slots; rTmp.genericType=recv.genericType; symbols.add(rTmp);
                    var iTmp=new Symbol("$irk$denseidx$"+nextSlot,idx.type,false,nextSlot,idx.className);
                    nextSlot+=idx.type.slots; iTmp.genericType=idx.genericType; symbols.add(iTmp);
                    lower.receiverTemp=rTmp; lower.indexTemp=iTmp;
                    scopes.add(new HashMap<>());
                    scopes.getLast().put(rTmp.name,rTmp); scopes.getLast().put(iTmp.name,iTmp);
                    try {
                        Ast.Name r=new Ast.Name(recv.token,rTmp.name), i=new Ast.Name(idx.token,iTmp.name);
                        var get=new Ast.MethodCall(assign.token,r,"получить_"+denseSuffix,List.of(new Ast.Argument(i.token,null,i),path));
                        Ast.Expr value=new Ast.Binary(assign.token,get,assign.operator.substring(0,assign.operator.length()-1),assign.value);
                        if(type==Type.BYTE || type==Type.SHORT || type==Type.CHAR)value=new Ast.TypeCast(assign.token,value,denseSuffix,false);
                        lower.lowered=new Ast.MethodCall(assign.token,r,setterName,List.of(new Ast.Argument(i.token,null,i),path,new Ast.Argument(value.token,null,value)));
                        expr(lower.lowered);
                    } finally {scopes.removeLast();}
                }
                assign.denseAssignment=lower; return;
            }
            if(assign.member.collectionSizeProperty)
                fail(assign.token,"ИРК-ТИП-0602","Размер коллекции доступен только для чтения");
            if (assign.member.binaryProperty!=null) {
                var setter=assign.member.binaryProperty.setter();
                if(setter==null)fail(assign.token,"ИРК-ДОСТ-0001","Свойство доступно только для чтения: "+assign.member.name);
                Type value=isFunctionalExpr(assign.value)?analyzeFunctional(assign.value,resolveLambdaTargetFromJava(setter.argumentType(0),setter.genericArgumentType(0),null,assign.token)):expr(assign.value);
                value=contextualFloatLiteral(assign.value,value,type,assign.token);
                if (assign.operator.equals("=")) checkPlatform(assign.value, type);
                if(assign.operator.equals("=")) {
                    if(!assignable(value,type) || !classesCompatible(assign.value.className,assign.member.className) || (value!=Type.NULL && !genericAssignable(assign.value,assign.member.genericType,assign.token)))
                        fail(assign.token,"ИРК-ТИП-0601","Несовместимое присваивание свойству: "+assign.member.name);
                } else if(!isValidCompoundAssign(type,value,assign.operator))fail(assign.token,"ИРК-ТИП-0601","Недопустимое составное присваивание свойству");
                return;
            }
            if (assign.member.javaField!=null) {
                if(assign.member.javaField.isFinal())
                    fail(assign.token,"ИРК-ДОСТ-0001","Запрещена запись в final-поле Java: "+assign.member.name);
                JavaInterop.JavaType required=assign.member.javaField.result();
                if(!assign.operator.equals("=")) {
                    Type value=expr(assign.value);
                    value=contextualFloatLiteral(assign.value,value,type,assign.token);
                    boolean narrowIntegral=(type==Type.BYTE || type==Type.SHORT || type==Type.CHAR)
                            && value.integral() && value!=Type.LONG
                            && List.of("+=", "-=", "*=").contains(assign.operator);
                    if(value==Type.VOID || (!required.isPrimitive() && !"java.lang.String".equals(required.getName()))
                            || !(narrowIntegral || isValidCompoundAssign(type,value,assign.operator)))
                        fail(assign.token,"ИРК-ТИП-0601","Недопустимое составное присваивание Java-полю: "+assign.member.name);
                    return;
                }
                Type value = isFunctionalExpr(assign.value)
                        ? analyzeFunctional(assign.value, resolveLambdaTargetFromJava(required, new JavaInterop.ClassSig(required.getName(), List.of()), null, assign.token))
                        : expr(assign.value);
                if(interop.parameterScore(required,value,assign.value.className,argHint(assign.value))==Integer.MAX_VALUE)
                    fail(assign.token,"ИРК-ТИП-0601","Несовместимое значение для Java-поля: "+assign.member.name);
                String genericField = resolvedJavaGeneric(interop.fieldGenericSignature(assign.member.javaField),
                    javaMemberBindings(interop.load(assign.member.object.className == null ? "" : assign.member.object.className),
                        assign.member.object, assign.member.javaField.owner(), assign.token));
                if (genericField != null) {
                    Type expected = typeOf(genericField, assign.token);
                    if (value != Type.NULL && (!javaGenericValueAssignable(value.base(), expected.base()) ||
                        expected.base()==Type.OBJECT && !classesCompatible(assign.value.className, canonicalClass(genericField, assign.token)) ||
                        !genericAssignable(assign.value, typeSignature(genericField), assign.token)))
                        fail(assign.token,"ИРК-ОБОБ-0001","Java generic-поле требует "+genericField);
                }
                applyJavaLiteralNarrowing(assign.value,required,assign.token);
                return;
            }
            FieldSymbol field = assign.member.field;
            if (!field.mutable && !(currentFunction!=null && currentFunction.syntax.constructor
                    && currentClass!=null && currentClass.syntax.name.equals(field.ownerClass)
                    && field.syntax.init==null && assign.operator.equals("=")))
                fail(assign.token, "ИРК-ТИП-0602", "Поле объявлено через пусть: " + field.name);
            if(assign.value instanceof Ast.ListLiteral list)list.expectedType=assign.member.genericType;
            String fieldTargetType = assign.member.genericType != null ? assign.member.genericType
                    : field.syntax.declaredType != null ? field.syntax.declaredType : assign.member.className;
            Type value = (assign.operator.equals("=") && isFunctionalExpr(assign.value) && fieldTargetType != null)
                    ? analyzeWithTarget(assign.value, fieldTargetType, assign.token)
                    : expr(assign.value);
            value=contextualFloatLiteral(assign.value,value,type,assign.token);
            if (assign.operator.equals("=")) checkPlatform(assign.value, type);
            if (assign.operator.equals("=") && (!assignable(value, type) || !classesCompatible(assign.value.className, assign.member.className) || (value!=Type.NULL && !genericAssignable(assign.value,assign.member.genericType,assign.token))))
                fail(assign.token, "ИРК-ТИП-0601", "Несовместимое присваивание полю: " + field.name);
            if (!assign.operator.equals("=")) {
                boolean validCompound = isValidCompoundAssign(type, value, assign.operator);
                if (!validCompound) fail(assign.token, "ИРК-ТИП-0601", "Недопустимое составное присваивание полю");
            }
            return;
        }
        if (stmt instanceof Ast.Assign assign) {
            Symbol symbol = lookupIfPresent(assign.name);
            if (symbol == null && currentClass != null && resolveField(currentClass,assign.name)!=null) {
                FieldSymbol targetField=resolveField(currentClass,assign.name);
                if(currentFunction!=null && currentFunction.staticMember && !targetField.staticMember)
                    fail(assign.token,"ИРК-ДОСТ-0002","Поле экземпляра требует объект: "+assign.name);
                Ast.Name name = new Ast.Name(assign.token, targetField.staticMember ? targetField.ownerClass : "это");
                Ast.Member member = new Ast.Member(assign.token, name, assign.name);
                analyze(new Ast.MemberAssign(assign.token, member, assign.operator, assign.value));
                assign.field = member.field;
                return;
            }
            if (symbol == null) fail(assign.token, "ИРК-ИМЯ-0001", "Неизвестное имя: " + assign.name);
            if(!symbol.mutable && (!symbol.declaredUninitialized || !symbols.contains(symbol)))
                fail(assign.token,"ИРК-ТИП-0602","Нельзя переназначить переменную '" + assign.name + "', объявленную через 'пусть' или присвоить ей значение из замыкания");
            assign.symbol = symbol;
            if(assign.value instanceof Ast.ListLiteral list)list.expectedType=symbol.genericType;
            String assignTargetType = symbol.genericType != null ? symbol.genericType
                    : symbol.type.base() == Type.FUNCTION ? "(целое32)->целое32" : symbol.className;
            Type value = (assign.operator.equals("=") && isFunctionalExpr(assign.value) && assignTargetType != null)
                    ? analyzeWithTarget(assign.value, assignTargetType, assign.token)
                    : expr(assign.value);
            value=contextualFloatLiteral(assign.value,value,symbol.type,assign.token);
            if (assign.operator.equals("=")) checkPlatform(assign.value, symbol.type);
            if (assign.operator.equals("=")) {
                if (!assignable(value, symbol.type) || !classesCompatible(assign.value.className, symbol.className) || (value!=Type.NULL && !genericAssignable(assign.value,symbol.genericType,assign.token)))
                    fail(assign.token, "ИРК-ТИП-0601", "Несовместимые типы присваивания");
            } else {
                boolean validCompound;
                if (List.of("<<=", ">>=", ">>>=").contains(assign.operator)) {
                    validCompound = symbol.type.integral() && value.integral();
                } else if (List.of("|=", "&=", "^=").contains(assign.operator)) {
                    validCompound = (symbol.type.integral() && value.integral() && (symbol.type == Type.LONG || value != Type.LONG))
                            || (symbol.type == Type.BOOL && value == Type.BOOL);
                } else if (assign.operator.equals("/=")) {
                    validCompound = (symbol.type == Type.DOUBLE || symbol.type == Type.FLOAT) && assignable(value, symbol.type);
                } else if (assign.operator.equals("%=")) {
                    validCompound = symbol.type.integral() && value.integral() && (symbol.type == Type.LONG || value != Type.LONG);
                } else {
                    validCompound = (symbol.type.numeric() && assignable(value, symbol.type))
                            || (assign.operator.equals("+=") && symbol.type == Type.STRING);
                }
                if (!validCompound) fail(assign.token, "ИРК-ТИП-0601", "Недопустимое составное присваивание");
            }
            return;
        }
        if (stmt instanceof Ast.Print print) {
            if (print.value() != null && expr(print.value()) == Type.VOID)
                fail(print.token(), "ИРК-ТИП-0601", "Нельзя вывести результат функции с типом ничего");
            if (print.end() != null) {
                if (print.value() == null) fail(print.token(), "ИРК-ТИП-0601", "Параметр 'конец' требует значение вывода");
                if (expr(print.end()) != Type.STRING) fail(print.token(), "ИРК-ТИП-0601", "Параметр 'конец' должен иметь тип строка");
            }
            return;
        }
        if (stmt instanceof Ast.If branch) {
            if (expr(branch.condition()) != Type.BOOL) fail(branch.token(), "ИРК-ТИП-0601", "Условие 'если' должно иметь тип логическое");
            Symbol trueRefinement=refinedByNullCheck(branch.condition(),true);
            Symbol falseRefinement=refinedByNullCheck(branch.condition(),false);
            if(trueRefinement!=null) {
                scopes.add(new HashMap<>());
                scopes.getLast().put(trueRefinement.name,trueRefinement);
            }
            try { block(branch.thenBlock()); }
            finally { if(trueRefinement!=null)scopes.removeLast(); }
            if(branch.elseBlock()!=null) {
                if(falseRefinement!=null) {
                    scopes.add(new HashMap<>());
                    scopes.getLast().put(falseRefinement.name,falseRefinement);
                }
                try { block(branch.elseBlock()); }
                finally { if(falseRefinement!=null)scopes.removeLast(); }
            }
            if(trueRefinement!=null && branch.elseBlock()!=null &&
                    !new ControlFlow().analyze(branch.elseBlock()).canFallThrough() &&
                    new ControlFlow().analyze(branch.thenBlock()).canFallThrough())
                scopes.getLast().put(trueRefinement.name,trueRefinement);
            if(falseRefinement!=null &&
                    !new ControlFlow().analyze(branch.thenBlock()).canFallThrough() &&
                    (branch.elseBlock()==null || new ControlFlow().analyze(branch.elseBlock()).canFallThrough()))
                scopes.getLast().put(falseRefinement.name,falseRefinement);
            return;
        }
        if (stmt instanceof Ast.While loop) {
            if (expr(loop.condition()) != Type.BOOL) fail(loop.token(), "ИРК-ТИП-0601", "Условие 'пока' должно иметь тип логическое");
            loopDepth++;
            try { block(loop.body()); } finally { loopDepth--; }
            return;
        }
        if (stmt instanceof Ast.Throw thrown) {
            Type value=expr(thrown.value());
            if(value!=Type.OBJECT || thrown.value().className==null || thrown.value().platformNullable)
                fail(thrown.token(),"ИРК-ИСКЛ-0001","выбросить требует непустой экземпляр java.lang.Throwable");
            JavaInterop.JavaType exception=javaClass(thrown.value().className,thrown.token());
            if(exception==null || !interop.isAssignable(interop.load("java.lang.Throwable"), exception))
                fail(thrown.token(),"ИРК-ИСКЛ-0001","Недопустимый тип исключения: "+thrown.value().className);
            return;
        }
        if (stmt instanceof Ast.Using use) {
            use.lowered=lowerUsing(use.resources,0,use.body);
            analyze(use.lowered);
            for(Ast.Resource resource:use.resources) {
                Ast.Var var=findUsingVar(use.lowered,resource.name());
                if(var==null || var.symbol.type.base()!=Type.OBJECT || var.symbol.type.nullable())
                    fail(resource.token(),"ИРК-РЕС-0001","Ресурс должен иметь непустой ссылочный тип AutoCloseable");
                JavaInterop.JavaType cls=javaClass(var.symbol.className,resource.token());
                if(cls==null || !interop.isAssignable(interop.load("java.lang.AutoCloseable"), cls))
                    fail(resource.token(),"ИРК-РЕС-0001","Ресурс должен реализовывать java.lang.AutoCloseable");
            }
            return;
        }
        if (stmt instanceof Ast.TryCatch attempt) {
            block(attempt.body);
            java.util.List<JavaInterop.JavaType> previous=new ArrayList<>();
            for(Ast.Catch handler:attempt.catches) {
                JavaInterop.JavaType cls=javaClass(handler.typeName,handler.token);
                if(cls==null || !interop.isAssignable(interop.load("java.lang.Throwable"), cls))
                    fail(handler.token,"ИРК-ИСКЛ-0001","поймать требует тип-наследник java.lang.Throwable");
                for(JavaInterop.JavaType prior:previous) if(interop.isAssignable(prior, cls))
                    fail(handler.token,"ИРК-ИСКЛ-0002","Недостижимый поймать: "+cls.getName());
                previous.add(cls);
                handler.jvmClass=cls.getName().replace('.','/');
                scopes.add(new HashMap<>());
                try {
                    Symbol symbol=new Symbol(handler.name,Type.OBJECT,false,nextSlot++,cls.getName());
                    scopes.getLast().put(handler.name,symbol);symbols.add(symbol);handler.symbol=symbol;
                    block(handler.body);
                } finally {scopes.removeLast();}
            }
            if(attempt.finallyBlock!=null) {
                hasCleanup=true;
                Symbol temp=new Symbol("$irk$exception$"+nextSlot,Type.OBJECT,false,nextSlot++,"java.lang.Throwable");
                attempt.exceptionTemp=temp;symbols.add(temp);
                if(attempt.resourceCleanup) {
                    Symbol closeTemp=new Symbol("$irk$closeError$"+nextSlot,Type.OBJECT,false,nextSlot++,"java.lang.Throwable");
                    attempt.closeExceptionTemp=closeTemp;symbols.add(closeTemp);
                }
                block(attempt.finallyBlock);
            }
            return;
        }
        if (stmt instanceof Ast.Break br) {
            if(loopDepth==0)fail(br.token(),"ИРК-ЦИКЛ-0001","прервать допустимо только внутри цикла");
            return;
        }
        if (stmt instanceof Ast.Continue cont) {
            if(loopDepth==0)fail(cont.token(),"ИРК-ЦИКЛ-0001","продолжить допустимо только внутри цикла");
            return;
        }
        if (stmt instanceof Ast.ForRange loop) {
            Type first=expr(loop.first), last=expr(loop.last);
            if(first!=Type.INT || last!=Type.INT)
                fail(loop.token,"ИРК-ТИП-0601","Обе границы диапазона должны иметь тип целое32");
            scopes.add(new HashMap<>());
            try {
                Symbol variable=new Symbol(loop.name,Type.INT,false,nextSlot++);
                scopes.getLast().put(loop.name,variable); symbols.add(variable);loop.variable=variable;
                Symbol limit=new Symbol("$irk$end$"+nextSlot,Type.INT,false,nextSlot++);
                symbols.add(limit);loop.limit=limit;
                loopDepth++;
                try { block(loop.body); } finally {loopDepth--;}
            } finally {scopes.removeLast();}
            return;
        }
        if (stmt instanceof Ast.ForEach loop) {
            Type collection=expr(loop.collection);
            checkPlatform(loop.collection, collection);
            if (collection.nullable())
                fail(loop.token, "ИРК-NULL-0001", "Перебор nullable-коллекции или Java-массива требует проверки на пусто");
            JavaInterop.JavaType arrayClass = collection == Type.OBJECT && loop.collection.className != null
                    ? interop.load(loop.collection.className) : null;
            if (arrayClass != null && arrayClass.isArray()) {
                JavaInterop.JavaType component = arrayClass.getComponentType();
                Type itemType = JavaInterop.type(component);
                String itemClass = itemType.base() == Type.OBJECT ? component.getName() : null;
                loop.javaArrayComponent = component;
                scopes.add(new HashMap<>());
                try {
                    Symbol variable = new Symbol(loop.name, itemType, false, nextSlot, itemClass);
                    nextSlot += itemType.slots;
                    scopes.getLast().put(loop.name, variable); symbols.add(variable); loop.variable = variable;
                    Symbol arrRef = new Symbol("$irk$arr$" + nextSlot, Type.OBJECT, false, nextSlot++, loop.collection.className);
                    symbols.add(arrRef); loop.iterator = arrRef;
                    Symbol index = new Symbol("$irk$arrayIndex$" + nextSlot, Type.INT, false, nextSlot++);
                    symbols.add(index); loop.index = index;
                    loopDepth++;
                    try { block(loop.body); } finally { loopDepth--; }
                } finally { scopes.removeLast(); }
                return;
            }
            String irkutElem = collection == Type.OBJECT ? irkutArrayElement(loop.collection.className) : null;
            if (irkutElem != null) {
                loop.irkutArrayElementClass = irkutElem;
                scopes.add(new HashMap<>());
                try {
                    Symbol variable = new Symbol(loop.name, Type.OBJECT, false, nextSlot++, irkutElem);
                    scopes.getLast().put(loop.name, variable); symbols.add(variable); loop.variable = variable;
                    Symbol arrRef = new Symbol("$irk$arr$" + nextSlot, Type.OBJECT, false, nextSlot++, loop.collection.className);
                    symbols.add(arrRef); loop.iterator = arrRef;
                    Symbol index = new Symbol("$irk$arrayIndex$" + nextSlot, Type.INT, false, nextSlot++);
                    symbols.add(index); loop.index = index;
                    loopDepth++;
                    try { block(loop.body); } finally { loopDepth--; }
                } finally { scopes.removeLast(); }
                return;
            }
            String generic=loop.collection.genericType;
            GenericTypes.Reference ref=generic==null?null:GenericTypes.parse(generic);
            boolean standard=ref!=null && java.util.Set.of("Список","Массив","Множество").contains(ref.shortName()) && ref.args().size()==1;
            GenericTypes.Reference item;
            if(collection==Type.OBJECT && memorySlice(loop.collection) && ref!=null && ref.args().size()==1) {
                String primitive=memoryElementPrimitive(loop.collection,loop.token);
                item=primitive==null?ref.args().getFirst():GenericTypes.parse(primitive);
            } else if(collection==Type.OBJECT && standard) item=ref.args().getFirst();
            else {
                List<JavaTypeView> views=new ArrayList<>();
                if(collection==Type.OBJECT && arrayClass!=null)
                    collectJavaViews(arrayClass,javaArguments(generic,Map.of(),loop.token),views,new HashSet<>());
                else if(collection==Type.OBJECT && loop.collection.className!=null) {
                    ClassSymbol own=ownClassSilent(loop.collection.className);
                    if(own!=null)collectOwnJavaViews(own,classBindings(generic,own,loop.token),views,new HashSet<>(),new HashSet<>());
                }
                JavaTypeView iterable=views.stream().filter(v->v.owner().getName().equals("java.lang.Iterable")).findFirst().orElse(null);
                if(iterable==null)fail(loop.token,"ИРК-ЦИКЛ-0002","Перебор требует коллекцию, массив или Java Iterable: "+loop.collection.className);
                item=GenericTypes.parse(iterable.bindings().getOrDefault("T","java.lang.Object"));
            }
            Type itemType=elementType(item,loop.token);
            scopes.add(new HashMap<>());
            try {
                Symbol variable=new Symbol(loop.name,itemType,false,nextSlot,elementClass(item,loop.token));
                variable.genericType=typeSignature(item.canonical());
                nextSlot+=itemType.slots;
                scopes.getLast().put(loop.name,variable);symbols.add(variable);loop.variable=variable;
                Symbol iterator=new Symbol("$irk$iterator$"+nextSlot,Type.OBJECT,false,nextSlot++);
                symbols.add(iterator);loop.iterator=iterator;
                if (standard && ref.shortName().equals("Массив")) {
                    Symbol index=new Symbol("$irk$arrayIndex$"+nextSlot,Type.INT,false,nextSlot++);
                    symbols.add(index);loop.index=index;
                }
                loopDepth++;
                try {block(loop.body);} finally {loopDepth--;}
            } finally {scopes.removeLast();}
            return;
        }
        if (stmt instanceof Ast.Block block) block(block);
    }

    private boolean isValidCompoundAssign(Type target, Type value, String operator) {
        if (List.of("<<=", ">>=", ">>>=").contains(operator)) {
            return target.integral() && value.integral();
        } else if (List.of("|=", "&=", "^=").contains(operator)) {
            return (target.integral() && value.integral() && (target == Type.LONG || value != Type.LONG))
                    || (target == Type.BOOL && value == Type.BOOL);
        } else if (operator.equals("/=")) {
            return (target == Type.FLOAT || target == Type.DOUBLE) && assignable(value, target);
        } else if (operator.equals("%=")) {
            return target.integral() && value.integral() && (target == Type.LONG || value != Type.LONG);
        } else {
            return (target.numeric() && assignable(value, target))
                    || (target == Type.STRING && operator.equals("+="));
        }
    }

    private Symbol refinedByNullCheck(Ast.Expr condition,boolean trueBranch) {
        if(!(condition instanceof Ast.Binary b) || !
                (b.operator.equals("!=") && trueBranch || b.operator.equals("==") && !trueBranch))return null;
        Ast.Name candidate=null;
        if(b.left instanceof Ast.Name name && b.right instanceof Ast.Literal lit && lit.value==null) candidate=name;
        if(b.right instanceof Ast.Name name && b.left instanceof Ast.Literal lit && lit.value==null) candidate=name;
        if(candidate==null) return null;
        Symbol src=lookupIfPresent(candidate.name);
        if(src==null || src.mutable || !src.type.nullable()) return null;
        Symbol narrowed=new Symbol(src.name,src.type.base(),false,src.slot,src.className);
        narrowed.genericType=src.genericType;
        narrowed.narrowedFromNullable=true;
        narrowed.flowSource=src;
        return narrowed;
    }

    private void block(Ast.Block block) {
        scopes.add(new HashMap<>());
        for (Ast.Stmt statement : block.statements()) analyze(statement);
        scopes.removeLast();
    }

    private Symbol lookupIfPresent(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Symbol found = scopes.get(i).get(name);
            if (found != null) return found;
        }
        return null;
    }

    private void collectCaptures(Ast.Expr expression, java.util.Set<Symbol> locals,
                                 java.util.LinkedHashSet<Symbol> captured, Symbol enclosingReceiver) {
        if (expression == null) return;
        if (expression instanceof Ast.Name name) {
            if (name.name.equals("родитель") && enclosingReceiver != null && !locals.contains(enclosingReceiver)) {
                captured.add(enclosingReceiver);
            } else if (name.field != null && !name.field.staticMember && enclosingReceiver != null && !locals.contains(enclosingReceiver)) {
                captured.add(enclosingReceiver);
            } else if (name.symbol != null && !locals.contains(name.symbol)) {
                captured.add(name.symbol.flowSource != null ? name.symbol.flowSource : name.symbol);
            }
        } else if (expression instanceof Ast.Call call) {
            if (call.callee != null && !locals.contains(call.callee)) captured.add(call.callee);
            for (Ast.Argument argument : call.arguments) collectCaptures(argument.value(), locals, captured, enclosingReceiver);
        } else if (expression instanceof Ast.MethodCall call) {
            collectCaptures(call.object,locals,captured,enclosingReceiver);
            for(Ast.Argument argument:call.arguments)collectCaptures(argument.value(),locals,captured,enclosingReceiver);
        } else if (expression instanceof Ast.Member member) {
            collectCaptures(member.object,locals,captured,enclosingReceiver);
        } else if (expression instanceof Ast.NewObject object) {
            for(Ast.Argument argument:object.arguments)collectCaptures(argument.value(),locals,captured,enclosingReceiver);
        } else if (expression instanceof Ast.ListLiteral list) {
            for(Ast.Expr item:list.items)collectCaptures(item,locals,captured,enclosingReceiver);
        } else if (expression instanceof Ast.Interpolated formatted) {
            for(Ast.Expr part:formatted.parts)collectCaptures(part,locals,captured,enclosingReceiver);
        } else if (expression instanceof Ast.Unary unary) {
            collectCaptures(unary.value, locals, captured, enclosingReceiver);
        } else if (expression instanceof Ast.Binary binary) {
            collectCaptures(binary.left, locals, captured, enclosingReceiver);
            collectCaptures(binary.right, locals, captured, enclosingReceiver);
        } else if (expression instanceof Ast.TypeTest test) {
            collectCaptures(test.value, locals, captured, enclosingReceiver);
        } else if (expression instanceof Ast.TypeCast cast) {
            collectCaptures(cast.value, locals, captured, enclosingReceiver);
        } else if (expression instanceof Ast.WhenExpr when) {
            collectCaptures(when.subject, locals, captured, enclosingReceiver);
            for (Ast.WhenCase c : when.cases) {
                for (Ast.WhenPattern p : c.patterns) if (!p.typeCheck) collectCaptures(p.value, locals, captured, enclosingReceiver);
                if (c.blockBody != null) collectStatementCaptures(c.blockBody, locals, captured, enclosingReceiver);
                if (c.exprBody != null) collectCaptures(c.exprBody, locals, captured, enclosingReceiver);
            }
        } else if (expression instanceof Ast.AnonymousClass anon) {
            for (Ast.Argument arg : anon.superArguments) collectCaptures(arg.value(), locals, captured, enclosingReceiver);
            for (Symbol sym : anon.captures) {
                if (!locals.contains(sym)) captured.add(sym);
            }
        } else if (expression instanceof Ast.MethodRef mref) {
            if (mref.boundReceiverExpr != null) collectCaptures(mref.boundReceiverExpr, locals, captured, enclosingReceiver);
            if (mref.desugared != null) {
                for (Symbol sym : mref.desugared.captures) {
                    if (sym != mref.boundReceiverTemp && !locals.contains(sym)) captured.add(sym);
                }
            }
        } else if (expression instanceof Ast.Lambda nested) {
            for (Symbol sym : nested.captures) {
                if (!locals.contains(sym)) captured.add(sym);
            }
        }
    }

    private boolean lambdaHasValueReturn(Ast.Block block) {
        if(block==null)return false;
        for(Ast.Stmt statement:block.statements()) {
            if(statement instanceof Ast.Return ret && ret.value()!=null)return true;
            if(statement instanceof Ast.If condition && (lambdaHasValueReturn(condition.thenBlock()) ||
                    lambdaHasValueReturn(condition.elseBlock())))return true;
            if(statement instanceof Ast.While loop && lambdaHasValueReturn(loop.body()))return true;
            if(statement instanceof Ast.ForRange loop && lambdaHasValueReturn(loop.body))return true;
            if(statement instanceof Ast.ForEach loop && lambdaHasValueReturn(loop.body))return true;
            if(statement instanceof Ast.WhenStmt when) {
                for (Ast.WhenCase c : when.cases) if (lambdaHasValueReturn(c.blockBody)) return true;
            }
            if(statement instanceof Ast.TryCatch tc) {
                if (lambdaHasValueReturn(tc.body)) return true;
                for (Ast.Catch c : tc.catches) if (lambdaHasValueReturn(c.body)) return true;
                if (lambdaHasValueReturn(tc.finallyBlock)) return true;
            }
            if(statement instanceof Ast.Using u && lambdaHasValueReturn(u.lowered != null ? u.lowered : u.body)) return true;
            if(statement instanceof Ast.Block nested && lambdaHasValueReturn(nested))return true;
        }
        return false;
    }

    private void collectStatementCaptures(Ast.Stmt stmt,java.util.Set<Symbol> locals,
                                          java.util.LinkedHashSet<Symbol> captures, Symbol enclosingReceiver) {
        if (stmt == null) return;
        if(stmt instanceof Ast.Var var && var.init != null)collectCaptures(var.init,locals,captures,enclosingReceiver);
        else if(stmt instanceof Ast.Assign assign){
            if(assign.field!=null && !assign.field.staticMember && enclosingReceiver!=null && !locals.contains(enclosingReceiver))
                captures.add(enclosingReceiver);
            if(assign.symbol!=null && !locals.contains(assign.symbol))captures.add(assign.symbol);
            collectCaptures(assign.value,locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.MemberAssign assign) {
            collectCaptures(assign.member, locals, captures, enclosingReceiver);
            collectCaptures(assign.value, locals, captures, enclosingReceiver);
        }
        else if(stmt instanceof Ast.IndexAssign assign) {
            if (assign.receiverTemp != null) {
                collectCaptures(assign.receiver, locals, captures, enclosingReceiver);
                collectCaptures(assign.index, locals, captures, enclosingReceiver);
                collectCaptures(assign.value, locals, captures, enclosingReceiver);
            } else if (assign.lowered != null) {
                collectCaptures(assign.lowered, locals, captures, enclosingReceiver);
            } else {
                collectCaptures(assign.receiver, locals, captures, enclosingReceiver);
                collectCaptures(assign.index, locals, captures, enclosingReceiver);
                collectCaptures(assign.value, locals, captures, enclosingReceiver);
            }
        }
        else if(stmt instanceof Ast.ThisCall tc) {
            for (Ast.Argument arg : tc.arguments()) collectCaptures(arg.value(), locals, captures, enclosingReceiver);
        }
        else if(stmt instanceof Ast.SuperCall sc) {
            for (Ast.Argument arg : sc.arguments()) collectCaptures(arg.value(), locals, captures, enclosingReceiver);
        }
        else if(stmt instanceof Ast.WhenStmt when) {
            collectCaptures(when.subject, locals, captures, enclosingReceiver);
            for (Ast.WhenCase c : when.cases) {
                for (Ast.WhenPattern p : c.patterns) if (!p.typeCheck) collectCaptures(p.value, locals, captures, enclosingReceiver);
                if (c.blockBody != null) collectStatementCaptures(c.blockBody, locals, captures, enclosingReceiver);
                if (c.exprBody != null) collectCaptures(c.exprBody, locals, captures, enclosingReceiver);
            }
        }
        else if(stmt instanceof Ast.Return ret && ret.value()!=null)collectCaptures(ret.value(),locals,captures,enclosingReceiver);
        else if(stmt instanceof Ast.Throw thrown)collectCaptures(thrown.value(),locals,captures,enclosingReceiver);
        else if(stmt instanceof Ast.ExpressionStmt expr)collectCaptures(expr.value(),locals,captures,enclosingReceiver);
        else if(stmt instanceof Ast.Print print){
            if(print.value()!=null)collectCaptures(print.value(),locals,captures,enclosingReceiver);
            if(print.end()!=null)collectCaptures(print.end(),locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.If condition){
            collectCaptures(condition.condition(),locals,captures,enclosingReceiver);
            collectStatementCaptures(condition.thenBlock(),locals,captures,enclosingReceiver);
            if(condition.elseBlock()!=null)collectStatementCaptures(condition.elseBlock(),locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.While loop){
            collectCaptures(loop.condition(),locals,captures,enclosingReceiver);
            collectStatementCaptures(loop.body(),locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.ForRange loop){
            collectCaptures(loop.first,locals,captures,enclosingReceiver);
            collectCaptures(loop.last,locals,captures,enclosingReceiver);
            collectStatementCaptures(loop.body,locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.ForEach loop){
            collectCaptures(loop.collection,locals,captures,enclosingReceiver);
            collectStatementCaptures(loop.body,locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.TryCatch tc){
            collectStatementCaptures(tc.body,locals,captures,enclosingReceiver);
            for(Ast.Catch c : tc.catches) collectStatementCaptures(c.body,locals,captures,enclosingReceiver);
            if(tc.finallyBlock!=null)collectStatementCaptures(tc.finallyBlock,locals,captures,enclosingReceiver);
        }
        else if(stmt instanceof Ast.Using using){
            if (using.lowered != null) collectStatementCaptures(using.lowered, locals, captures, enclosingReceiver);
            else {
                for (Ast.Resource r : using.resources) collectCaptures(r.initialValue(), locals, captures, enclosingReceiver);
                collectStatementCaptures(using.body, locals, captures, enclosingReceiver);
            }
        }
        else if(stmt instanceof Ast.Block block){
            for(Ast.Stmt inside:block.statements())collectStatementCaptures(inside,locals,captures,enclosingReceiver);
        }
    }

    private record LambdaTarget(
            String samInterface,
            String samMethod,
            String erasedDescriptor,
            List<Type> paramTypes,
            List<String> paramClasses,
            List<String> paramGenerics,
            List<String> paramJvmDescs,
            Type returnType,
            String returnClass,
            String returnGeneric,
            String returnJvmDesc,
            boolean erasedReturnIsPrimitive,
            boolean erasedReturnIsVoid,
            boolean returnTypeUnconstrained,
            boolean isIrkutFunctionType,
            String targetClassName,
            String targetGenericType
    ) {}

    private static Type unboxWrapperType(JavaInterop.JavaType cls) {
        if (cls == null) return null;
        return switch (cls.getName()) {
            case "java.lang.Byte" -> Type.BYTE;
            case "java.lang.Short" -> Type.SHORT;
            case "java.lang.Character" -> Type.CHAR;
            case "java.lang.Integer" -> Type.INT;
            case "java.lang.Long" -> Type.LONG;
            case "java.lang.Float" -> Type.FLOAT;
            case "java.lang.Double" -> Type.DOUBLE;
            case "java.lang.Boolean" -> Type.BOOL;
            default -> null;
        };
    }

    private static String boxedJvmDescriptor(Type type) {
        return switch (type.base()) {
            case BYTE -> "Ljava/lang/Byte;";
            case SHORT -> "Ljava/lang/Short;";
            case CHAR -> "Ljava/lang/Character;";
            case INT -> "Ljava/lang/Integer;";
            case LONG -> "Ljava/lang/Long;";
            case FLOAT -> "Ljava/lang/Float;";
            case DOUBLE -> "Ljava/lang/Double;";
            case BOOL -> "Ljava/lang/Boolean;";
            case STRING -> "Ljava/lang/String;";
            case FUNCTION -> "Ljava/util/function/IntUnaryOperator;";
            default -> "Ljava/lang/Object;";
        };
    }

    private String jvmDescriptorForSemantic(Type type, String className, boolean boxPrimitive) {
        if (type == Type.VOID) return "V";
        if (type.nullable()) return type.base() == Type.OBJECT ? jvmObjectDescriptor(className) : boxedJvmDescriptor(type);
        if (type.numeric() || type == Type.CHAR || type == Type.BOOL) {
            return boxPrimitive ? boxedJvmDescriptor(type) : type.descriptor;
        }
        if (type == Type.STRING) return "Ljava/lang/String;";
        if (type == Type.FUNCTION) return "Ljava/util/function/IntUnaryOperator;";
        if (type == Type.OBJECT) return jvmObjectDescriptor(className);
        return "Ljava/lang/Object;";
    }

    private String jvmObjectDescriptor(String className) {
        if (className == null || className.isEmpty()) return "Ljava/lang/Object;";
        if (className.startsWith("[")) return className.replace('.', '/');
        ClassSymbol own = ownClassSilent(className);
        if (own != null) {
            String internal = (own.syntax.module.isEmpty() ? "" : own.syntax.module.replace('.', '/') + "/") + own.syntax.name;
            return "L" + internal + ";";
        }
        return "L" + className.replace('.', '/') + ";";
    }

    private JavaInterop.GenericSig irkutArgToGenericSig(GenericTypes.Reference ref, Token token) {
        if (ref == null) return new JavaInterop.ClassSig("java.lang.Object", List.of());
        String base = ref.name();
        if (ref.args().isEmpty()) {
            return switch (base) {
                case "байт" -> new JavaInterop.ClassSig("java.lang.Byte", List.of());
                case "целое16" -> new JavaInterop.ClassSig("java.lang.Short", List.of());
                case "символ" -> new JavaInterop.ClassSig("java.lang.Character", List.of());
                case "целое32" -> new JavaInterop.ClassSig("java.lang.Integer", List.of());
                case "целое64" -> new JavaInterop.ClassSig("java.lang.Long", List.of());
                case "дробное32" -> new JavaInterop.ClassSig("java.lang.Float", List.of());
                case "дробное64" -> new JavaInterop.ClassSig("java.lang.Double", List.of());
                case "логическое" -> new JavaInterop.ClassSig("java.lang.Boolean", List.of());
                case "строка" -> new JavaInterop.ClassSig("java.lang.String", List.of());
                default -> {
                    JavaInterop.JavaType ext = javaClass(base, token);
                    yield new JavaInterop.ClassSig(ext != null ? ext.getName() : "java.lang.Object", List.of());
                }
            };
        }
        JavaInterop.JavaType raw = javaClass(base, token);
        if (raw == null) return new JavaInterop.ClassSig("java.lang.Object", List.of());
        List<JavaInterop.GenericSig> args = new ArrayList<>(ref.args().size());
        for (GenericTypes.Reference arg : ref.args()) args.add(irkutArgToGenericSig(arg, token));
        return new JavaInterop.ClassSig(raw.getName(), List.copyOf(args));
    }

    private java.util.Map<String, JavaInterop.GenericSig> javaReceiverBindings(
            JavaInterop.JavaType receiverClass, String receiverGenericType, Token token) {
        if (receiverClass == null || receiverGenericType == null) return java.util.Map.of();
        GenericTypes.Reference parsed;
        try { parsed = GenericTypes.parse(receiverGenericType); }
        catch (IllegalArgumentException ex) { return java.util.Map.of(); }
        if (parsed.args().isEmpty()) return java.util.Map.of();
        List<JavaInterop.GenericSig> args = new ArrayList<>(parsed.args().size());
        for (GenericTypes.Reference arg : parsed.args()) args.add(irkutArgToGenericSig(arg, token));
        JavaInterop.GenericSig synthetic = new JavaInterop.ClassSig(receiverClass.getName(), List.copyOf(args));
        return interop.collectTypeVarBindings(synthetic, null);
    }

    private LambdaTarget resolveLambdaTargetFromName(String typeName, Token token) {
        if (typeName == null || typeName.isBlank()) return null;
        String base = typeName.endsWith("?") ? typeName.substring(0, typeName.length() - 1) : typeName;
        if (base.equals("(целое32)->целое32")) {
            return new LambdaTarget("java/util/function/IntUnaryOperator", "applyAsInt", "(I)I",
                    List.of(Type.INT), java.util.Collections.singletonList(null), java.util.Collections.singletonList(null),
                    List.of("I"), Type.INT, null, null, "I", true, false, false, true, null, null);
        }
        if (base.equals("()->ничего")) {
            return new LambdaTarget("java/lang/Runnable", "run", "()V",
                    List.of(), List.of(), List.of(), List.of(),
                    Type.VOID, null, null, "V", true, true, false, false, "java.lang.Runnable", null);
        }
        if (base.equals("()->целое32")) {
            return new LambdaTarget("java/util/function/IntSupplier", "getAsInt", "()I",
                    List.of(), List.of(), List.of(), List.of(),
                    Type.INT, null, null, "I", true, false, false, false, "java.util.function.IntSupplier", null);
        }
        if (base.equals("(целое32)->ничего")) {
            return new LambdaTarget("java/util/function/IntConsumer", "accept", "(I)V",
                    List.of(Type.INT), java.util.Collections.singletonList(null), java.util.Collections.singletonList(null),
                    List.of("I"), Type.VOID, null, null, "V", true, true, false, false, "java.util.function.IntConsumer", null);
        }
        if (base.equals("(целое32,целое32)->целое32")) {
            return new LambdaTarget("java/util/function/IntBinaryOperator", "applyAsInt", "(II)I",
                    List.of(Type.INT, Type.INT), java.util.Arrays.asList(null, null), java.util.Arrays.asList(null, null),
                    List.of("I", "I"), Type.INT, null, null, "I", true, false, false, false, "java.util.function.IntBinaryOperator", null);
        }
        GenericTypes.Reference ref;
        try { ref = GenericTypes.parse(base); }
        catch (IllegalArgumentException ex) { return null; }

        ClassSymbol own = ownClassSilent(ref.name());
        if (own != null && own.syntax.interfaceType) {
            return resolveLambdaTargetFromIrkutInterface(own, base, token);
        }
        JavaInterop.JavaType ext = javaClass(ref.name(), token);
        if (ext != null && ext.isInterface()) {
            JavaInterop.GenericSig genericSig = irkutArgToGenericSig(ref, token);
            LambdaTarget resolved = resolveLambdaTargetFromJava(ext, genericSig, null, token);
            if (resolved != null && !ref.args().isEmpty()) {
                return new LambdaTarget(resolved.samInterface(), resolved.samMethod(), resolved.erasedDescriptor(),
                        resolved.paramTypes(), resolved.paramClasses(), resolved.paramGenerics(), resolved.paramJvmDescs(),
                        resolved.returnType(), resolved.returnClass(), resolved.returnGeneric(), resolved.returnJvmDesc(),
                        resolved.erasedReturnIsPrimitive(), resolved.erasedReturnIsVoid(), resolved.returnTypeUnconstrained(),
                        resolved.isIrkutFunctionType(), resolved.targetClassName(), typeSignature(base));
            }
            return resolved;
        }
        return null;
    }

    private LambdaTarget resolveLambdaTargetFromIrkutInterface(ClassSymbol iface, String writtenType, Token token) {
        java.util.Map<String, FunctionSymbol> abstracts = new java.util.LinkedHashMap<>();
        java.util.Set<ClassSymbol> hierarchy = new java.util.LinkedHashSet<>();
        hierarchy.add(iface);
        collectInterfaces(iface, hierarchy, new java.util.HashSet<>());
        for (ClassSymbol current : hierarchy) {
            for (List<FunctionSymbol> list : current.methods.values()) {
                for (FunctionSymbol fn : list) {
                    if (fn.staticMember) continue;
                    String sig = fn.syntax.name + fn.descriptor();
                    if (fn.syntax.abstractMethod) abstracts.putIfAbsent(sig, fn);
                    else abstracts.remove(sig);
                }
            }
        }
        if (abstracts.size() != 1) return null;
        FunctionSymbol sam = abstracts.values().iterator().next();
        if (sam.returnType == null) ensureAnalyzed(sam);
        java.util.Map<String, String> bindings = inheritedBindings(writtenType, iface, classes.get(sam.ownerClass), token);

        StringBuilder erasedDesc = new StringBuilder("(");
        List<Type> pTypes = new ArrayList<>();
        List<String> pClasses = new ArrayList<>();
        List<String> pGenerics = new ArrayList<>();
        List<String> pDescs = new ArrayList<>();
        for (int i = 0; i < sam.parameters.size(); i++) {
            Ast.Parameter formalParam = sam.syntax.parameters.get(i);
            String rawFormal = parameterName(formalParam);
            Type erasedParamType = sam.parameters.get(i);
            String erasedRaw = formalParam.resolvedTypeName != null ? formalParam.resolvedTypeName : rawFormal;
            String erasedParamClass = erasedParamType.base() == Type.OBJECT
                    ? canonicalClass(erasedRaw.replace("?", ""), token) : null;
            erasedDesc.append(jvmDescriptorForSemantic(erasedParamType, erasedParamClass, false));

            String subst = substitute(rawFormal, bindings);
            Type pType = subst == null ? erasedParamType : typeOf(subst, token);
            String pClass = pType.base() == Type.OBJECT ? canonicalClass(subst, token) : null;
            pTypes.add(pType);
            pClasses.add(pClass);
            pGenerics.add(typeSignature(subst));
            boolean boxParam = !erasedParamType.numeric() && erasedParamType != Type.CHAR && erasedParamType != Type.BOOL;
            pDescs.add(jvmDescriptorForSemantic(pType, pClass, boxParam));
        }
        erasedDesc.append(')').append(jvmDescriptorForSemantic(sam.returnType, sam.returnClass, false));

        String retSubst = substitute(returnName(sam), bindings);
        Type rType = retSubst == null ? sam.returnType : typeOf(retSubst, token);
        String rClass = rType.base() == Type.OBJECT ? canonicalClass(retSubst == null ? sam.returnClass : retSubst, token) : null;
        boolean erasedRetPrim = sam.returnType == Type.VOID || sam.returnType.numeric() || sam.returnType == Type.CHAR || sam.returnType == Type.BOOL;
        String rDesc = jvmDescriptorForSemantic(rType, rClass, !erasedRetPrim);

        String internal = (iface.syntax.module.isEmpty() ? "" : iface.syntax.module.replace('.', '/') + "/") + iface.syntax.name;
        return new LambdaTarget(internal, sam.syntax.name, erasedDesc.toString(),
                pTypes, pClasses, pGenerics, pDescs,
                rType, rClass, typeSignature(retSubst), rDesc,
                erasedRetPrim, sam.returnType == Type.VOID, false, false,
                iface.syntax.name, typeSignature(writtenType));
    }

    private LambdaTarget resolveLambdaTargetFromJava(
            JavaInterop.JavaType iface,
            JavaInterop.GenericSig genericIface,
            java.util.Map<String, JavaInterop.GenericSig> outerBindings,
            Token token) {
        JavaInterop.ResolvedSam sam = interop.resolveSam(iface);
        if (sam == null) return null;
        JavaInterop.GenericSig sourceSig = genericIface != null ? genericIface : new JavaInterop.ClassSig(iface.getName(), List.of());
        java.util.Map<String, JavaInterop.GenericSig> bindings =
                interop.collectTypeVarBindings(sourceSig, outerBindings);

        List<Type> pTypes = new ArrayList<>();
        List<String> pClasses = new ArrayList<>();
        List<String> pGenerics = new ArrayList<>();
        List<String> pDescs = new ArrayList<>();

        for (int i = 0; i < sam.erasedParams().size(); i++) {
            JavaInterop.JavaType erased = sam.erasedParams().get(i);
            JavaInterop.GenericSig gParam = i < sam.genericParams().size() ? sam.genericParams().get(i) : new JavaInterop.BaseSig(erased);
            if (erased.isPrimitive()) {
                Type pt = JavaInterop.type(erased);
                pTypes.add(pt);
                pClasses.add(null);
                pGenerics.add(null);
                pDescs.add(JavaInterop.descriptor(erased));
            } else {
                JavaInterop.JavaType resolvedCls = interop.rawClassOf(gParam, bindings);
                if (resolvedCls == null || !interop.isAssignable(erased, resolvedCls)) resolvedCls = erased;
                Type unboxed = unboxWrapperType(resolvedCls);
                if (unboxed != null) {
                    pTypes.add(unboxed);
                    pClasses.add(null);
                    pGenerics.add(null);
                    pDescs.add(JavaInterop.descriptor(resolvedCls));
                } else if ("java.lang.String".equals(resolvedCls.getName())) {
                    pTypes.add(Type.STRING);
                    pClasses.add(null);
                    pGenerics.add(null);
                    pDescs.add("Ljava/lang/String;");
                } else {
                    pTypes.add(Type.OBJECT);
                    pClasses.add(resolvedCls.getName());
                    pGenerics.add(null);
                    pDescs.add(JavaInterop.descriptor(resolvedCls));
                }
            }
        }

        JavaInterop.JavaType erasedRet = sam.erasedReturn();
        JavaInterop.GenericSig gRet = sam.genericReturn();
        boolean erasedRetPrim = erasedRet.isPrimitive();
        boolean erasedRetVoid = erasedRet == JavaInterop.JavaType.VOID;
        boolean unconstrained = false;
        Type rType;
        String rClass = null;
        String rDesc;

        if (erasedRetVoid) {
            rType = Type.VOID;
            rDesc = "V";
        } else if (erasedRetPrim) {
            rType = JavaInterop.type(erasedRet);
            rDesc = JavaInterop.descriptor(erasedRet);
        } else {
            boolean isUnboundVar = gRet instanceof JavaInterop.TypeVarSig tv
                    && (!bindings.containsKey(tv.name()) || bindings.get(tv.name()) instanceof JavaInterop.TypeVarSig);
            if (isUnboundVar) {
                unconstrained = true;
                rType = null;
                rDesc = null;
            } else {
                JavaInterop.JavaType resolvedRet = interop.rawClassOf(gRet, bindings);
                if (resolvedRet == null || !interop.isAssignable(erasedRet, resolvedRet)) resolvedRet = erasedRet;
                Type unboxed = unboxWrapperType(resolvedRet);
                if (unboxed != null) {
                    rType = unboxed;
                    rDesc = JavaInterop.descriptor(resolvedRet);
                } else if ("java.lang.String".equals(resolvedRet.getName())) {
                    rType = Type.STRING;
                    rDesc = "Ljava/lang/String;";
                } else {
                    rType = Type.OBJECT;
                    rClass = resolvedRet.getName();
                    rDesc = JavaInterop.descriptor(resolvedRet);
                }
            }
        }

        String targetGeneric = null;
        if (genericIface instanceof JavaInterop.ClassSig cs && !cs.typeArgs().isEmpty()) {
            StringBuilder sb = new StringBuilder(iface.getName()).append('<');
            List<JavaInterop.GenericSig> args = cs.typeArgs();
            boolean ok = true;
            for (int i = 0; i < args.size(); i++) {
                if (i > 0) sb.append(',');
                JavaInterop.JavaType c = interop.rawClassOf(args.get(i), bindings);
                if (c == null) { ok = false; break; }
                sb.append(irkutTypeNameForJavaClass(c));
            }
            if (ok) targetGeneric = sb.append('>').toString();
        }

        return new LambdaTarget(sam.internalName(), sam.methodName(), sam.erasedDescriptor(),
                pTypes, pClasses, pGenerics, pDescs,
                rType, rClass, null, rDesc,
                erasedRetPrim, erasedRetVoid, unconstrained, false,
                iface.getName(), targetGeneric);
    }

    private static String irkutTypeNameForJavaClass(JavaInterop.JavaType c) {
        return switch (c.getName()) {
            case "java.lang.Byte" -> "байт";
            case "java.lang.Short" -> "целое16";
            case "java.lang.Character" -> "символ";
            case "java.lang.Integer" -> "целое32";
            case "java.lang.Long" -> "целое64";
            case "java.lang.Float" -> "дробное32";
            case "java.lang.Double" -> "дробное64";
            case "java.lang.Boolean" -> "логическое";
            case "java.lang.String" -> "строка";
            default -> c.getName();
        };
    }

    private JavaInterop.ArgHint lambdaArgHint(Ast.Lambda lambda) {
        if (lambda.blockBody != null) {
            boolean hasVal = lambdaHasValueReturn(lambda.blockBody);
            return JavaInterop.ArgHint.ofLambda(lambda.parameters.size(), !hasVal, hasVal);
        }
        return JavaInterop.ArgHint.ofLambda(lambda.parameters.size(), false, false);
    }

    private Type analyzeLambda(Ast.Lambda lambda) {
        return analyzeLambda(lambda, null);
    }

    private Type analyzeLambda(Ast.Lambda lambda, LambdaTarget target) {
        if (target != null && target.paramTypes().size() != lambda.parameters.size()) {
            fail(lambda.token, "ИРК-ФУН-0006",
                    "Ожидалось параметров лямбды: " + target.paramTypes().size() + ", получено: " + lambda.parameters.size());
        }
        if (target == null && lambda.parameters.size() > 2) {
            fail(lambda.token, "ИРК-РЕАЛ-0001", "Лямбда с более чем двумя параметрами требует целевой функциональный интерфейс");
        }

        List<Map<String, Symbol>> savedScopes = scopes;
        List<Symbol> savedSymbols = symbols;
        int savedSlot = nextSlot;
        FunctionSymbol savedFunction = currentFunction;
        List<Type> savedReturns = returnTypes;
        java.util.List<String> savedReturnClasses = returnClasses, savedReturnGenerics = returnGenerics;
        boolean savedCleanup = hasCleanup;
        scopes = new ArrayList<>(savedScopes);
        scopes.add(new HashMap<>());
        symbols = new ArrayList<>();
        nextSlot = 0;
        try {
            lambda.generatedName = "$irk$lambda$" + lambdaOrder.size();
            lambdaOrder.add(lambda);
            if (currentClass != null) currentClass.lambdas.add(lambda);

            List<String> paramJvmDescs = new ArrayList<>();
            for (int i = 0; i < lambda.parameters.size(); i++) {
                Ast.Parameter parameter = lambda.parameters.get(i);
                if (scopes.getLast().containsKey(parameter.name))
                    fail(parameter.token, "ИРК-ИМЯ-0002", "Повторный параметр лямбды: " + parameter.name);

                Type pType;
                String pClass = null;
                String pGeneric = null;
                String pJvmDesc;

                if (parameter.typeName != null) {
                    pType = typeOf(parameter.typeName, parameter.token);
                    if (pType == Type.VOID || pType == Type.NULL)
                        fail(parameter.token, "ИРК-ТИП-0601", "Недопустимый тип параметра лямбды: " + parameter.typeName);
                    pClass = pType.base() == Type.OBJECT ? canonicalClass(parameter.typeName, parameter.token) : null;
                    pGeneric = typeSignature(parameter.typeName);
                    if (target != null) {
                        String expectedDesc = target.paramJvmDescs().get(i);
                        boolean samParamIsPrim = expectedDesc.length() == 1;
                        if (samParamIsPrim && (pType.nullable() || !pType.descriptor.equals(expectedDesc))) {
                            fail(parameter.token, "ИРК-ТИП-0601", "Несовместимый тип параметра лямбды: " + parameter.typeName);
                        }
                        pJvmDesc = samParamIsPrim ? expectedDesc : jvmDescriptorForSemantic(pType, pClass, true);
                    } else {
                        pJvmDesc = jvmDescriptorForSemantic(pType, pClass, false);
                    }
                } else if (target != null) {
                    pType = target.paramTypes().get(i);
                    pClass = target.paramClasses().get(i);
                    pGeneric = target.paramGenerics().get(i);
                    pJvmDesc = target.paramJvmDescs().get(i);
                } else {
                    pType = Type.INT;
                    pJvmDesc = "I";
                }

                Symbol symbol = new Symbol(parameter.name, pType, false, nextSlot, pClass);
                symbol.genericType = pGeneric;
                nextSlot += pType.slots;
                scopes.getLast().put(parameter.name, symbol);
                symbols.add(symbol);
                parameter.symbol = symbol;
                paramJvmDescs.add(pJvmDesc);
            }
            if (!lambda.parameters.isEmpty()) lambda.parameterSymbol = lambda.parameters.getFirst().symbol;

            Type actualReturn;
            String actualReturnClass = null;
            String actualReturnGeneric = null;

            if (lambda.blockBody != null) {
                Type declaredRet = null;
                String declaredRetName = null;
                if (target != null && !target.returnTypeUnconstrained()) {
                    declaredRet = target.returnType();
                    declaredRetName = target.returnGeneric() != null ? target.returnGeneric() : target.returnClass();
                } else if (target == null) {
                    declaredRet = lambdaHasValueReturn(lambda.blockBody) ? null : Type.VOID;
                } else {
                    declaredRet = lambdaHasValueReturn(lambda.blockBody) ? null : Type.VOID;
                }
                Ast.Function synthetic = new Ast.Function(lambda.token, lambda.generatedName, List.of(),
                        declaredRetName, lambda.blockBody, null);
                synthetic.module = moduleNow();
                synthetic.imports = importsNow();
                synthetic.sourceFile = sourceNow();
                FunctionSymbol synthSym = new FunctionSymbol(synthetic, List.of(), declaredRet);
                if (target != null && !target.returnTypeUnconstrained()) {
                    synthSym.returnClass = target.returnClass();
                    synthSym.genericReturn = target.returnGeneric();
                }
                currentFunction = synthSym;
                returnTypes = new ArrayList<>();
                returnClasses = new ArrayList<>();
                returnGenerics = new ArrayList<>();
                hasCleanup = false;

                for (Ast.Stmt statement : lambda.blockBody.statements()) analyze(statement);
                ControlFlow.Result flow = new ControlFlow().analyze(lambda.blockBody);
                if (flow.unreachable() != null)
                    fail(flow.unreachable(), "ИРК-ПОТОК-0001", "Недостижимая инструкция лямбды");

                if (declaredRet != null) {
                    actualReturn = declaredRet;
                    actualReturnClass = synthSym.returnClass;
                    actualReturnGeneric = synthSym.genericReturn;
                } else {
                    Type inferred = null;
                    for (Type rt : returnTypes) {
                        if (inferred == null) inferred = rt;
                        else if (rt != inferred) {
                            if (inferred == Type.NULL && rt.reference()) inferred = rt.asNullable();
                            else if (rt == Type.NULL && inferred.reference()) inferred = inferred.asNullable();
                            else if (inferred.numeric() && rt.numeric()) {
                                if (inferred == Type.DOUBLE || rt == Type.DOUBLE) inferred = Type.DOUBLE;
                                else if (inferred == Type.FLOAT || rt == Type.FLOAT) inferred = Type.FLOAT;
                                else if (inferred == Type.LONG || rt == Type.LONG) inferred = Type.LONG;
                                else inferred = Type.INT;
                            } else if (inferred.base() == rt.base()) inferred = inferred.asNullable();
                            else fail(lambda.token, "ИРК-ФУН-0002", "Несовместимые типы возврата в лямбде");
                        }
                    }
                    actualReturn = inferred == null ? Type.VOID : inferred;
                    for (String rc : returnClasses) if (rc != null) { actualReturnClass = rc; break; }
                    for (String rg : returnGenerics) if (rg != null) { actualReturnGeneric = rg; break; }
                }

                if (actualReturn != Type.VOID && flow.canFallThrough())
                    fail(lambda.token, "ИРК-ФУН-0001", "Не все пути лямбды возвращают значение");
                if (hasCleanup && actualReturn != Type.VOID) {
                    Symbol temp = new Symbol("$return", actualReturn, false, nextSlot, actualReturnClass);
                    nextSlot += actualReturn.slots;
                    symbols.add(temp);
                    lambda.returnTemp = temp;
                }
            } else {
                Type exprRet = expr(lambda.body);
                if (target != null && target.erasedReturnIsVoid()) {
                    lambda.discardExpressionResult = (exprRet != Type.VOID);
                    actualReturn = Type.VOID;
                } else {
                    if (target != null && !target.returnTypeUnconstrained() && target.returnType() != null) {
                        exprRet = contextualFloatLiteral(lambda.body, exprRet, target.returnType(), lambda.body.token);
                        checkPlatform(lambda.body, target.returnType());
                        boolean objWildcard = target.returnType() == Type.OBJECT
                                && "java.lang.Object".equals(target.returnClass())
                                && exprRet != Type.VOID;
                        if (!objWildcard && (!assignable(exprRet, target.returnType())
                                || (target.returnType().base() == Type.OBJECT && !classesCompatible(lambda.body.className, target.returnClass())))) {
                            fail(lambda.body.token, "ИРК-ФУН-0002", "Тип результата лямбды несовместим с ожидаемым: " + target.returnType());
                        }
                        actualReturn = target.returnType();
                        actualReturnClass = target.returnClass();
                        actualReturnGeneric = target.returnGeneric();
                    } else {
                        actualReturn = exprRet;
                        actualReturnClass = lambda.body.className;
                        actualReturnGeneric = lambda.body.genericType;
                    }
                }
            }

            if (target != null) {
                if (target.erasedReturnIsVoid() && actualReturn != Type.VOID) {
                    fail(lambda.token, "ИРК-ФУН-0002", "Функциональный интерфейс ожидает ничего");
                }
                if (!target.erasedReturnIsVoid() && actualReturn == Type.VOID) {
                    fail(lambda.token, "ИРК-ФУН-0002", "Функциональный интерфейс требует возвращаемого значения");
                }
                lambda.resultType = actualReturn;
                lambda.resultClass = actualReturnClass;
                lambda.resultGeneric = actualReturnGeneric;
                lambda.samInterface = target.samInterface();
                lambda.samMethod = target.samMethod();
                lambda.samDescriptor = target.erasedDescriptor();
                lambda.samParamDescriptors = List.copyOf(paramJvmDescs);
                if (target.returnJvmDesc() != null) {
                    lambda.samReturnDescriptor = target.returnJvmDesc();
                } else {
                    lambda.samReturnDescriptor = jvmDescriptorForSemantic(actualReturn, actualReturnClass, !target.erasedReturnIsPrimitive());
                }
                lambda.instantiatedDescriptor = "(" + String.join("", paramJvmDescs) + ")" + lambda.samReturnDescriptor;
                lambda.type = target.isIrkutFunctionType() ? Type.FUNCTION : Type.OBJECT;
                lambda.className = lambda.type == Type.OBJECT ? target.targetClassName() : null;
                lambda.genericType = target.targetGenericType();
            } else {
                int arity = lambda.parameters.size();
                lambda.resultType = actualReturn;
                lambda.resultClass = actualReturnClass;
                lambda.resultGeneric = actualReturnGeneric;
                if (arity == 0) {
                    if (actualReturn == Type.VOID) {
                        lambda.samInterface = "java/lang/Runnable"; lambda.samMethod = "run";
                        lambda.samDescriptor = "()V"; lambda.samReturnDescriptor = "V";
                    } else if (actualReturn == Type.INT) {
                        lambda.samInterface = "java/util/function/IntSupplier"; lambda.samMethod = "getAsInt";
                        lambda.samDescriptor = "()I"; lambda.samReturnDescriptor = "I";
                    } else if (actualReturn == Type.LONG) {
                        lambda.samInterface = "java/util/function/LongSupplier"; lambda.samMethod = "getAsLong";
                        lambda.samDescriptor = "()J"; lambda.samReturnDescriptor = "J";
                    } else if (actualReturn == Type.DOUBLE) {
                        lambda.samInterface = "java/util/function/DoubleSupplier"; lambda.samMethod = "getAsDouble";
                        lambda.samDescriptor = "()D"; lambda.samReturnDescriptor = "D";
                    } else if (actualReturn == Type.BOOL) {
                        lambda.samInterface = "java/util/function/BooleanSupplier"; lambda.samMethod = "getAsBoolean";
                        lambda.samDescriptor = "()Z"; lambda.samReturnDescriptor = "Z";
                    } else {
                        lambda.samInterface = "java/util/function/Supplier"; lambda.samMethod = "get";
                        lambda.samDescriptor = "()Ljava/lang/Object;";
                        lambda.samReturnDescriptor = jvmDescriptorForSemantic(actualReturn, actualReturnClass, true);
                    }
                    lambda.samParamDescriptors = List.of();
                    lambda.instantiatedDescriptor = "()" + lambda.samReturnDescriptor;
                    lambda.type = Type.OBJECT;
                    lambda.className = lambda.samInterface.replace('/', '.');
                } else if (arity == 1) {
                    Type p0 = lambda.parameters.getFirst().symbol.type;
                    if (p0 == Type.INT && actualReturn == Type.INT) {
                        lambda.samInterface = "java/util/function/IntUnaryOperator"; lambda.samMethod = "applyAsInt";
                        lambda.samDescriptor = "(I)I"; lambda.samParamDescriptors = List.of("I");
                        lambda.samReturnDescriptor = "I"; lambda.instantiatedDescriptor = "(I)I";
                        lambda.type = Type.FUNCTION; lambda.className = null;
                    } else if (p0 == Type.INT && actualReturn == Type.VOID) {
                        lambda.samInterface = "java/util/function/IntConsumer"; lambda.samMethod = "accept";
                        lambda.samDescriptor = "(I)V"; lambda.samParamDescriptors = List.of("I");
                        lambda.samReturnDescriptor = "V"; lambda.instantiatedDescriptor = "(I)V";
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.IntConsumer";
                    } else if (actualReturn == Type.VOID) {
                        String d0 = jvmDescriptorForSemantic(p0, lambda.parameters.getFirst().symbol.className, true);
                        lambda.samInterface = "java/util/function/Consumer"; lambda.samMethod = "accept";
                        lambda.samDescriptor = "(Ljava/lang/Object;)V"; lambda.samParamDescriptors = List.of(d0);
                        lambda.samReturnDescriptor = "V"; lambda.instantiatedDescriptor = "(" + d0 + ")V";
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.Consumer";
                    } else if (actualReturn == Type.BOOL) {
                        String d0 = jvmDescriptorForSemantic(p0, lambda.parameters.getFirst().symbol.className, true);
                        lambda.samInterface = "java/util/function/Predicate"; lambda.samMethod = "test";
                        lambda.samDescriptor = "(Ljava/lang/Object;)Z"; lambda.samParamDescriptors = List.of(d0);
                        lambda.samReturnDescriptor = "Z"; lambda.instantiatedDescriptor = "(" + d0 + ")Z";
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.Predicate";
                    } else {
                        String d0 = jvmDescriptorForSemantic(p0, lambda.parameters.getFirst().symbol.className, true);
                        String dr = jvmDescriptorForSemantic(actualReturn, actualReturnClass, true);
                        lambda.samInterface = "java/util/function/Function"; lambda.samMethod = "apply";
                        lambda.samDescriptor = "(Ljava/lang/Object;)Ljava/lang/Object;"; lambda.samParamDescriptors = List.of(d0);
                        lambda.samReturnDescriptor = dr; lambda.instantiatedDescriptor = "(" + d0 + ")" + dr;
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.Function";
                    }
                } else {
                    Type p0 = lambda.parameters.get(0).symbol.type;
                    Type p1 = lambda.parameters.get(1).symbol.type;
                    if (p0 == Type.INT && p1 == Type.INT && actualReturn == Type.INT) {
                        lambda.samInterface = "java/util/function/IntBinaryOperator"; lambda.samMethod = "applyAsInt";
                        lambda.samDescriptor = "(II)I"; lambda.samParamDescriptors = List.of("I", "I");
                        lambda.samReturnDescriptor = "I"; lambda.instantiatedDescriptor = "(II)I";
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.IntBinaryOperator";
                    } else if (actualReturn == Type.VOID) {
                        String d0 = jvmDescriptorForSemantic(p0, lambda.parameters.get(0).symbol.className, true);
                        String d1 = jvmDescriptorForSemantic(p1, lambda.parameters.get(1).symbol.className, true);
                        lambda.samInterface = "java/util/function/BiConsumer"; lambda.samMethod = "accept";
                        lambda.samDescriptor = "(Ljava/lang/Object;Ljava/lang/Object;)V";
                        lambda.samParamDescriptors = List.of(d0, d1);
                        lambda.samReturnDescriptor = "V"; lambda.instantiatedDescriptor = "(" + d0 + d1 + ")V";
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.BiConsumer";
                    } else {
                        String d0 = jvmDescriptorForSemantic(p0, lambda.parameters.get(0).symbol.className, true);
                        String d1 = jvmDescriptorForSemantic(p1, lambda.parameters.get(1).symbol.className, true);
                        String dr = jvmDescriptorForSemantic(actualReturn, actualReturnClass, true);
                        lambda.samInterface = "java/util/function/BiFunction"; lambda.samMethod = "apply";
                        lambda.samDescriptor = "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
                        lambda.samParamDescriptors = List.of(d0, d1);
                        lambda.samReturnDescriptor = dr; lambda.instantiatedDescriptor = "(" + d0 + d1 + ")" + dr;
                        lambda.type = Type.OBJECT; lambda.className = "java.util.function.BiFunction";
                    }
                }
            }

            java.util.LinkedHashSet<Symbol> captures = new java.util.LinkedHashSet<>();
            Symbol receiver = null;
            if (currentClass != null && (savedFunction == null || !savedFunction.staticMember)) {
                for (int i = savedScopes.size() - 1; i >= 0; i--) {
                    if (savedScopes.get(i).containsKey("это")) {
                        receiver = savedScopes.get(i).get("это");
                        break;
                    }
                }
            }
            java.util.Set<Symbol> localSet = new java.util.HashSet<>(symbols);
            if (lambda.blockBody != null) collectStatementCaptures(lambda.blockBody, localSet, captures, receiver);
            else collectCaptures(lambda.body, localSet, captures, receiver);
            if (receiver != null && captures.contains(receiver)) {
                java.util.LinkedHashSet<Symbol> ordered = new java.util.LinkedHashSet<>();
                ordered.add(receiver);
                ordered.addAll(captures);
                captures = ordered;
            }
            for (Symbol captured : captures) {
                if (captured.mutable) captured.mutableCapture = true;
            }
            lambda.captures = List.copyOf(captures);
            if (lambda.blockBody != null) new DefiniteAssignment(sourceNow()).verify(lambda.blockBody, symbols);
            else new DefiniteAssignment(sourceNow()).verifyExpression(lambda.body, symbols);
            lambda.locals = List.copyOf(symbols);
            lambda.maxLocals = nextSlot;
            return lambda.type;
        } finally {
            scopes = savedScopes; symbols = savedSymbols; nextSlot = savedSlot;
            currentFunction = savedFunction; returnTypes = savedReturns;
            returnClasses = savedReturnClasses; returnGenerics = savedReturnGenerics; hasCleanup = savedCleanup;
        }
    }

    private String jvmInternalForTypeName(Type baseType, String rawTypeName, Token token) {
        String stripped = rawTypeName.endsWith("?") ? rawTypeName.substring(0, rawTypeName.length() - 1) : rawTypeName;
        return switch (baseType) {
            case BYTE -> "java/lang/Byte";
            case SHORT -> "java/lang/Short";
            case CHAR -> "java/lang/Character";
            case INT -> "java/lang/Integer";
            case LONG -> "java/lang/Long";
            case FLOAT -> "java/lang/Float";
            case DOUBLE -> "java/lang/Double";
            case BOOL -> "java/lang/Boolean";
            case STRING -> "java/lang/String";
            case FUNCTION -> "java/util/function/IntUnaryOperator";
            case OBJECT -> {
                if (stripped.endsWith("[]")) yield arrayClassInternal(stripped, token);
                GenericTypes.Reference ref = GenericTypes.parse(stripped);
                ClassSymbol own = ownClass(ref.name(), token);
                if (own != null) {
                    yield (own.syntax.module.isEmpty() ? "" : own.syntax.module.replace('.', '/') + "/") + own.syntax.name;
                }
                JavaInterop.JavaType ext = javaClass(ref.name(), token);
                if (ext != null) yield ext.getName().replace('.', '/');
                String canon = canonicalClass(stripped, token);
                yield canon == null ? "java/lang/Object" : canon.replace('.', '/');
            }
            default -> "java/lang/Object";
        };
    }

    private Type analyzeTypeTest(Ast.TypeTest test) {
        Type src = expr(test.value);
        if (src == Type.VOID) fail(test.token, "ИРК-ТИП-0601", "Нельзя проверять тип значения ничего");
        Type target = typeOf(test.targetType, test.token);
        if (target == Type.VOID || target == Type.NULL || target.nullable())
            fail(test.token, "ИРК-ТИП-0601", "Оператор является требует конкретный не-nullable тип: " + test.targetType);
        test.targetSemanticType = target;
        test.jvmInternal = jvmInternalForTypeName(target, test.targetType, test.token);
        test.type = Type.BOOL;
        return Type.BOOL;
    }

    private Type analyzeTypeCast(Ast.TypeCast cast) {
        Type src = expr(cast.value);
        if (src == Type.VOID) fail(cast.token, "ИРК-ТИП-0601", "Нельзя привести значение типа ничего");
        Type target = typeOf(cast.targetType, cast.token);
        if (target == Type.VOID || target == Type.NULL)
            fail(cast.token, "ИРК-ТИП-0601", "Недопустимый целевой тип для как: " + cast.targetType);
        if (!cast.safe && !src.reference() && !target.reference()) {
            boolean srcBool = (src == Type.BOOL);
            boolean dstBool = (target == Type.BOOL);
            if (srcBool != dstBool) {
                fail(cast.token, "ИРК-ТИП-0601", "Невозможно привести " + src + " к " + target);
            }
        }
        Type base = target.base();
        cast.targetSemanticType = cast.safe ? base : target;
        cast.jvmInternal = jvmInternalForTypeName(base, cast.targetType, cast.token);
        cast.type = cast.safe ? base.asNullable() : target;
        cast.className = base == Type.OBJECT ? canonicalClass(cast.targetType, cast.token) : null;
        cast.genericType = typeSignature(cast.targetType);
        cast.platformNullable = false;
        return cast.type;
    }

    private irkut.ir.InvocationPlan planInvocation(FunctionSymbol target,List<Ast.Argument> arguments,int[] mapping) {
        List<Symbol> temporaries=new ArrayList<>();
        for(int i=0;i<arguments.size();i++) {
            Type type=target.parameters.get(mapping[i]);
            Symbol temporary=new Symbol("$arg"+nextSlot,type,false,nextSlot);
            nextSlot+=type.slots;
            symbols.add(temporary);
            temporaries.add(temporary);
        }
        return new irkut.ir.InvocationPlan(target,arguments,mapping,temporaries);
    }

    private void analyzeWhenStmt(Ast.WhenStmt when) {
        Type subjectType = null;
        if (when.subject != null) {
            subjectType = expr(when.subject);
            if (subjectType == Type.VOID) fail(when.token, "ИРК-ТИП-0601", "Выражение выбор не может иметь тип ничего");
            Symbol temp = new Symbol("$irk$when$" + nextSlot, subjectType, false, nextSlot, when.subject.className);
            temp.genericType = when.subject.genericType;
            nextSlot += subjectType.slots;
            symbols.add(temp);
            when.subjectTemp = temp;
        }
        boolean seenElse = false;
        for (int ci = 0; ci < when.cases.size(); ci++) {
            Ast.WhenCase c = when.cases.get(ci);
            if (c.isElse) {
                if (seenElse || ci != when.cases.size() - 1)
                    fail(c.token, "ИРК-СИН-0001", "Ветка иначе в выбор должна быть единственной и последней");
                seenElse = true;
            }
            Symbol smartCast = analyzeWhenPatterns(when.subject, subjectType, c);
            scopes.add(new HashMap<>());
            if (smartCast != null) scopes.getLast().put(smartCast.name, smartCast);
            try {
                if (c.blockBody != null) {
                    for (Ast.Stmt st : c.blockBody.statements()) analyze(st);
                } else if (c.exprBody != null) {
                    expr(c.exprBody);
                }
            } finally {
                scopes.removeLast();
            }
        }
    }

    private Symbol analyzeWhenPatterns(Ast.Expr subject, Type subjectType, Ast.WhenCase c) {
        Symbol smartCast = null;
        for (Ast.WhenPattern p : c.patterns) {
            if (subject == null) {
                if (p.typeCheck) fail(p.token, "ИРК-ТИП-0601", "Проверка является допустима только в выбор(значение)");
                if (expr(p.value) != Type.BOOL)
                    fail(p.token, "ИРК-ТИП-0601", "Условие ветки выбор без аргумента должно иметь тип логическое");
                continue;
            }
            if (p.typeCheck) {
                Type target = typeOf(p.targetType, p.token);
                if (target == Type.VOID || target == Type.NULL || target.nullable())
                    fail(p.token, "ИРК-ТИП-0601", "является в выбор требует конкретный не-nullable тип: " + p.targetType);
                p.targetSemanticType = target;
                p.jvmInternal = jvmInternalForTypeName(target, p.targetType, p.token);
            } else {
                Type patType = expr(p.value);
                if (patType == Type.VOID) fail(p.token, "ИРК-ТИП-0601", "Шаблон выбор не может иметь тип ничего");
                patType = contextualFloatLiteral(p.value, patType, subjectType, p.token);
                boolean compat = (subjectType.numeric() && patType.numeric())
                        || (subjectType == Type.NULL && patType.reference())
                        || (patType == Type.NULL && subjectType.reference())
                        || assignable(patType, subjectType)
                        || assignable(subjectType, patType)
                        || (subjectType.base() == Type.OBJECT && patType.base() == Type.OBJECT);
                if (!compat)
                    fail(p.token, "ИРК-ТИП-0601", "Несовместимый тип шаблона выбор: " + patType + " и " + subjectType);
            }
        }
        if (subject instanceof Ast.Name subjectName && subjectName.symbol != null
                && !subjectName.symbol.mutable && !subjectName.symbol.mutableCapture
                && subjectType != null && subjectType.reference()
                && c.patterns.size() == 1 && c.patterns.getFirst().typeCheck) {
            Ast.WhenPattern p = c.patterns.getFirst();
            if (p.targetSemanticType == Type.OBJECT || p.targetSemanticType == Type.STRING) {
                Symbol src = subjectName.symbol;
                String narrowedClass = p.targetSemanticType == Type.OBJECT ? canonicalClass(p.targetType, p.token) : null;
                Symbol narrowed = new Symbol(src.name, p.targetSemanticType, false, src.slot, narrowedClass);
                narrowed.genericType = typeSignature(p.targetType);
                narrowed.narrowedCast = true;
                narrowed.flowSource = src.flowSource != null ? src.flowSource : src;
                smartCast = narrowed;
            }
        }
        return smartCast;
    }

    private boolean isWhenExhaustive(Ast.Expr subject, List<Ast.WhenCase> cases) {
        for (Ast.WhenCase c : cases) if (c.isElse) return true;
        if (subject == null || subject.type == null || subject.type.nullable()) return false;
        if (subject.type == Type.BOOL) {
            boolean seenTrue = false, seenFalse = false;
            for (Ast.WhenCase c : cases) {
                for (Ast.WhenPattern p : c.patterns) {
                    if (!p.typeCheck && p.value instanceof Ast.Literal lit && lit.value instanceof Boolean b) {
                        if (b) seenTrue = true; else seenFalse = true;
                    }
                }
            }
            return seenTrue && seenFalse;
        }
        if (subject.type == Type.OBJECT && subject.className != null) {
            ClassSymbol ownEnum = ownClassSilent(subject.className);
            if (ownEnum != null && ownEnum.syntax.enumType) {
                java.util.Set<String> covered = new java.util.HashSet<>();
                for (Ast.WhenCase c : cases) {
                    for (Ast.WhenPattern p : c.patterns) {
                        if (!p.typeCheck && p.value instanceof Ast.Member m && m.field != null
                                && m.field.staticMember && m.field.ownerClass.equals(ownEnum.syntax.name)) {
                            covered.add(m.field.name);
                        }
                    }
                }
                for (Ast.EnumEntry entry : ownEnum.syntax.enumEntries) {
                    if (!covered.contains(entry.name())) return false;
                }
                return !ownEnum.syntax.enumEntries.isEmpty();
            }
            JavaInterop.JavaType javaEnum = interop.load(subject.className);
            if (javaEnum != null && javaEnum.isEnum()) {
                java.util.Set<String> covered = new java.util.HashSet<>();
                for (Ast.WhenCase c : cases) {
                    for (Ast.WhenPattern p : c.patterns) {
                        if (!p.typeCheck && p.value instanceof Ast.Member m && m.javaField != null
                                && m.javaField.isStatic() && m.javaField.owner().equals(javaEnum.internalName())) {
                            covered.add(m.name);
                        }
                    }
                }
                List<String> constants = interop.enumConstants(javaEnum);
                if (constants.isEmpty()) return false;
                for (String constant : constants) {
                    if (!covered.contains(constant)) return false;
                }
                return true;
            }
        }
        return false;
    }

    private String commonClassName(String a, String b) {
        if (a == null || b == null) return "java.lang.Object";
        if (a.equals(b)) return a;
        if (classesCompatible(b, a)) return a;
        if (classesCompatible(a, b)) return b;
        ClassSymbol ca = ownClassSilent(a);
        ClassSymbol cb = ownClassSilent(b);
        if (ca != null && cb != null) {
            java.util.Set<String> ancestors = new java.util.HashSet<>();
            for (ClassSymbol cur = ca; cur != null; cur = cur.parent) ancestors.add(cur.syntax.name);
            for (ClassSymbol cur = cb; cur != null; cur = cur.parent) {
                if (ancestors.contains(cur.syntax.name)) return cur.syntax.name;
            }
        }
        return "java.lang.Object";
    }

    private Type analyzeWhenExpr(Ast.WhenExpr when) {
        Type subjectType = null;
        if (when.subject != null) {
            subjectType = expr(when.subject);
            if (subjectType == Type.VOID) fail(when.token, "ИРК-ТИП-0601", "Выражение выбор не может иметь тип ничего");
            Symbol temp = new Symbol("$irk$when$" + nextSlot, subjectType, false, nextSlot, when.subject.className);
            temp.genericType = when.subject.genericType;
            nextSlot += subjectType.slots;
            symbols.add(temp);
            when.subjectTemp = temp;
        }
        if (when.cases.isEmpty()) fail(when.token, "ИРК-ТИП-0601", "Выражение выбор должно содержать хотя бы одну ветку");
        boolean seenElse = false;
        Type resultType = null;
        String resultClass = null;
        String resultGeneric = null;
        boolean genericKnown = false;
        boolean anyNull = false;
        boolean anyPlatformNullable = false;
        for (int ci = 0; ci < when.cases.size(); ci++) {
            Ast.WhenCase c = when.cases.get(ci);
            if (c.isElse) {
                if (seenElse || ci != when.cases.size() - 1)
                    fail(c.token, "ИРК-СИН-0001", "Ветка иначе в выбор должна быть единственной и последней");
                seenElse = true;
            }
            Symbol smartCast = analyzeWhenPatterns(when.subject, subjectType, c);
            scopes.add(new HashMap<>());
            if (smartCast != null) scopes.getLast().put(smartCast.name, smartCast);
            try {
                if (c.blockBody != null) {
                    for (Ast.Stmt st : c.blockBody.statements()) analyze(st);
                }
                if (c.exprBody == null) {
                    if (c.blockBody == null || new ControlFlow().analyze(c.blockBody).canFallThrough()) {
                        fail(c.token, "ИРК-ТИП-0601", "Ветка выражения выбор должна возвращать значение или завершаться возвратом/исключением");
                    }
                    continue;
                }
                Type branchType = expr(c.exprBody);
                if (branchType == Type.VOID)
                    fail(c.exprBody.token, "ИРК-ТИП-0601", "Ветка выражения выбор не может иметь тип ничего");
                if (branchType == Type.NULL) {
                    anyNull = true;
                    continue;
                }
                if (c.exprBody.platformNullable) anyPlatformNullable = true;
                if (resultType == null) {
                    resultType = branchType;
                    resultClass = c.exprBody.className;
                    resultGeneric = c.exprBody.genericType;
                    genericKnown = true;
                } else {
                    boolean nullable = resultType.nullable() || branchType.nullable();
                    Type rb = resultType.base();
                    Type bb = branchType.base();
                    if (rb == bb) {
                        resultType = nullable ? rb.asNullable() : rb;
                        if (rb == Type.OBJECT) {
                            resultClass = commonClassName(resultClass, c.exprBody.className);
                        }
                    } else if (rb.numeric() && bb.numeric()) {
                        if (assignable(bb, rb)) resultType = nullable ? rb.asNullable() : rb;
                        else if (assignable(rb, bb)) resultType = nullable ? bb.asNullable() : bb;
                        else fail(c.exprBody.token, "ИРК-ТИП-0601", "Несовместимые числовые типы веток выбор: " + resultType + " и " + branchType);
                    } else if (rb.reference() && bb.reference()) {
                        resultType = nullable ? Type.NOBJECT : Type.OBJECT;
                        String rc = rb == Type.STRING ? "java.lang.String" : resultClass;
                        String bc = bb == Type.STRING ? "java.lang.String" : c.exprBody.className;
                        resultClass = commonClassName(rc, bc);
                    } else {
                        fail(c.exprBody.token, "ИРК-ТИП-0601", "Несовместимые типы веток выражения выбор: " + resultType + " и " + branchType);
                    }
                    if (!java.util.Objects.equals(resultGeneric, c.exprBody.genericType)) {
                        resultGeneric = null;
                    }
                }
            } finally {
                scopes.removeLast();
            }
        }
        if (!isWhenExhaustive(when.subject, when.cases)) {
            fail(when.token, "ИРК-ПОТОК-0002", "Выражение выбор должно быть исчерпывающим (добавьте ветку иначе или покройте все значения перечисления)");
        }
        if (resultType == null) {
            if (anyNull) {
                when.type = Type.NULL;
                return Type.NULL;
            }
            fail(when.token, "ИРК-ТИП-0601", "Невозможно вывести тип выражения выбор");
        }
        if (anyNull && !resultType.nullable()) resultType = resultType.asNullable();
        when.type = resultType;
        when.className = resultType.base() == Type.OBJECT ? resultClass : null;
        when.genericType = genericKnown ? resultGeneric : null;
        when.platformNullable = anyPlatformNullable;
        return resultType;
    }

    private Type analyzeAnonymousClass(Ast.AnonymousClass anon) {
        GenericTypes.Reference superRef = GenericTypes.parse(anon.superTypeName);
        if (superRef.nullable()) fail(anon.token, "ИРК-ТИП-0601", "Анонимный класс не может наследовать nullable-тип");
        String rawSuper = superRef.name();
        ClassSymbol ownSuper = ownClass(rawSuper, anon.token);
        JavaInterop.JavaType javaSuper = ownSuper == null ? javaClass(rawSuper, anon.token) : null;
        if (ownSuper == null && javaSuper == null)
            fail(anon.token, "ИРК-ТИП-0601", "Неизвестный базовый тип анонимного класса: " + anon.superTypeName);

        String anonName = (currentClass != null ? currentClass.syntax.name + "$Anon$" : "IrkutAnon$") + (++anonClassSeq);
        boolean isInterface = (ownSuper != null && ownSuper.syntax.interfaceType) || (javaSuper != null && javaSuper.isInterface());
        String parentStr = isInterface ? null : anon.superTypeName;
        List<String> ifacesStr = isInterface ? List.of(anon.superTypeName) : List.of();
        Ast.Klass synth = new Ast.Klass(anon.token, anonName, anon.klass.fields, anon.klass.methods, List.of(),
                parentStr, ifacesStr, false, false, true);
        synth.anonymousType = true;
        synth.publicAccess = true;
        synth.module = moduleNow();
        synth.imports = importsNow();
        synth.sourceFile = sourceNow();
        ClassSymbol anonCls = new ClassSymbol(synth);

        String exprClassName;
        String exprGenericType;
        if (ownSuper != null) {
            if (ownSuper.syntax.interfaceType) {
                if (!anon.superArguments.isEmpty())
                    fail(anon.token, "ИРК-ООП-0004", "Анонимная реализация интерфейса не принимает аргументы конструктора");
                anonCls.interfaces.add(ownSuper);
            } else {
                if (ownSuper.syntax.finalType || ownSuper.syntax.enumType)
                    fail(anon.token, "ИРК-ООП-0001", "Нельзя наследовать окончательный класс или перечисление: " + ownSuper.syntax.name);
                anonCls.parent = ownSuper;
                java.util.Map<String, String> bindings = classBindings(anon.superTypeName, ownSuper, anon.token);
                ConstructorResolution res = resolveConstructorOverload(ownSuper, anon.superArguments, bindings, anon.token, null, true, false);
                anon.resolvedSuperCtor = res.target();
                anon.superInvocation = res.invocation();
                anonCls.anonymousSuperCtor = res.target();
                anonCls.anonymousSuperHasOmissions = res.invocation() != null && res.invocation().hasOmissions();
            }
            exprClassName = ownSuper.syntax.name;
            exprGenericType = typeSignature(anon.superTypeName);
        } else {
            if (javaSuper.isInterface()) {
                if (!anon.superArguments.isEmpty())
                    fail(anon.token, "ИРК-ООП-0004", "Анонимная реализация Java-интерфейса не принимает аргументы конструктора");
                anonCls.externalInterfaces.add(javaSuper);
            } else {
                if ((javaSuper.getModifiers() & 0x0010) != 0 || javaSuper.isEnum())
                    fail(anon.token, "ИРК-ООП-0001", "Нельзя наследовать final Java-класс или enum: " + javaSuper.getName());
                anonCls.externalParent = javaSuper;
                List<Type> types = new ArrayList<>();
                List<String> names = new ArrayList<>();
                List<JavaInterop.ArgHint> hints = new ArrayList<>();
                for (Ast.Argument arg : anon.superArguments) {
                    if (arg.name() != null) fail(arg.token(), "ИРК-JVM-0002", "Именованные аргументы Java-конструктора не поддерживаются");
                    if (isFunctionalExpr(arg.value())) {
                        types.add(null); names.add(null); hints.add(functionalArgHint(arg.value()));
                    } else {
                        types.add(expr(arg.value())); names.add(arg.value().className); hints.add(argHint(arg.value()));
                    }
                }
                JavaInterop.ResolvedConstructor resolved = resolveJava(anon.token,
                        () -> interop.subclassConstructor(javaSuper, types, names, hints));
                if (resolved == null || !resolved.supportedArguments())
                    fail(anon.token, "ИРК-ООП-0004", "Нет доступного Java-конструктора для анонимного подкласса: " + javaSuper.getName());
                anon.javaSuperConstructor = resolved;
                anonCls.anonymousJavaSuperCtor = resolved;
                anonCls.externalSuperConstructor = resolved;
                for (int i = 0; i < anon.superArguments.size(); i++) {
                    Ast.Expr val = anon.superArguments.get(i).value();
                    if (isFunctionalExpr(val)) {
                        analyzeFunctional(val, resolveLambdaTargetFromJava(resolved.argumentType(i), resolved.genericArgumentType(i), null, val.token));
                    } else {
                        applyJavaLiteralNarrowing(val, resolved.argumentType(i), val.token);
                    }
                }
            }
            exprClassName = javaSuper.getName();
            exprGenericType = GenericTypes.collectionSignature(anon.superTypeName);
        }

        classes.put(anonName, anonCls);
        List<Map<String, Symbol>> savedScopes = scopes;
        List<Symbol> savedSymbols = symbols;
        int savedSlot = nextSlot;
        FunctionSymbol savedFunction = currentFunction;
        ClassSymbol savedClass = currentClass;
        List<Type> savedReturns = returnTypes;
        java.util.List<String> savedReturnClasses = returnClasses;
        java.util.List<String> savedReturnGenerics = returnGenerics;
        boolean savedCleanup = hasCleanup;

        List<Map<String, Symbol>> outerScopesWithoutThis = new ArrayList<>();
        for (Map<String, Symbol> sc : savedScopes) {
            Map<String, Symbol> copy = new HashMap<>(sc);
            copy.remove("это");
            outerScopesWithoutThis.add(copy);
        }

        java.util.LinkedHashSet<Symbol> captured = new java.util.LinkedHashSet<>();
        try {
            currentClass = anonCls;
            for (Ast.Field field : synth.fields) {
                if (field.staticMember) fail(field.token, "ИРК-ООП-0001", "Общие поля не допускаются в анонимном классе");
                if (field.init == null && !field.computed())
                    fail(field.token, "ИРК-ИНИЦ-0801", "Поле анонимного класса требует инициализатор: " + field.name);
                Type type = field.declaredType == null ? literalOrNewType(field.init) : typeOf(field.declaredType, field.token);
                String className = type.base() == Type.OBJECT ? canonicalClass(field.declaredType == null && field.init instanceof Ast.NewObject obj ? obj.name : field.declaredType, field.token) : null;
                if (type == Type.VOID || type == Type.NULL) fail(field.token, "ИРК-ТИП-0601", "Тип поля требует конкретное объявление");
                FieldSymbol sym = new FieldSymbol(anonName, field, type, className);
                sym.resolvedTypeName=resolveSignatureName(field.declaredType,field.token);
                sym.genericType = typeSignature(sym.resolvedTypeName);
                if (anonCls.fields.putIfAbsent(field.name, sym) != null)
                    fail(field.token, "ИРК-ИМЯ-0002", "Повторное поле: " + field.name);
                field.symbol = sym;
            }
            if (anonCls.parent != null) {
                for (FieldSymbol own : anonCls.fields.values()) {
                    if (resolveField(anonCls.parent, own.name) != null)
                        fail(own.syntax.token, "ИРК-ООП-0002", "Повторное имя унаследованного поля: " + own.name);
                }
            }
            for (Ast.Function method : synth.methods) {
                if (method.staticMember) fail(method.token, "ИРК-ООП-0001", "Общие методы не допускаются в анонимном классе");
                method.ownerClass = anonName;
                register(method, anonCls.methods);
            }
            checkAccessorCollisions(anonCls);
            for (FieldSymbol field : anonCls.fields.values()) {
                if (field.syntax.computed()) {
                    if (field.syntax.getter != null) {
                        Ast.Function fn = field.syntax.getter; fn.ownerClass = anonName;
                        field.getter = register(fn, new java.util.LinkedHashMap<>());
                        if (field.getter.returnType != field.type) fail(fn.token, "ИРК-ТИП-0601", "Тип получить не совпадает с типом свойства");
                    }
                    if (field.syntax.setter != null) {
                        Ast.Function fn = field.syntax.setter; fn.ownerClass = anonName;
                        field.setter = register(fn, new java.util.LinkedHashMap<>());
                        if (field.setter.parameters.size() != 1 || field.setter.parameters.get(0) != field.type || field.setter.returnType != Type.VOID)
                            fail(fn.token, "ИРК-ТИП-0601", "Тип установить не совпадает с типом свойства");
                    }
                }
            }

            // Analyze field initializers with outer local scopes visible
            for (Ast.Field field : synth.fields) {
                if (field.init == null) continue;
                scopes = new ArrayList<>(outerScopesWithoutThis);
                Map<String, Symbol> initScope = new HashMap<>();
                Symbol thiz = new Symbol("это", Type.OBJECT, false, 0, anonName);
                initScope.put("это", thiz);
                scopes.add(initScope);
                symbols = new ArrayList<>();
                symbols.add(thiz);
                nextSlot = 1;
                currentFunction = null;
                if (field.init instanceof Ast.ListLiteral list) list.expectedType = field.declaredType;
                Type from = analyzeWithTarget(field.init, field.declaredType, field.token);
                from = contextualFloatLiteral(field.init, from, field.symbol.type, field.token);
                checkPlatform(field.init, field.symbol.type);
                if (!assignable(from, field.symbol.type) || !classesCompatible(field.init.className, field.symbol.className)
                        || !genericAssignable(field.init, field.symbol.genericType, field.token))
                    fail(field.token, "ИРК-ТИП-0601", "Несовместимая инициализация поля: " + field.name);
                java.util.Set<Symbol> localSet = new java.util.HashSet<>(symbols);
                collectCaptures(field.init, localSet, captured, null);
                for (int i = 1; i < symbols.size(); i++) anonCls.instanceInitializerTemps.add(symbols.get(i));
            }

            // Analyze methods and computed property accessors with outer local scopes visible
            List<FunctionSymbol> anonFunctions = new ArrayList<>();
            for (List<FunctionSymbol> ms : anonCls.methods.values()) anonFunctions.addAll(ms);
            for (FieldSymbol f : anonCls.fields.values()) {
                if (f.getter != null) anonFunctions.add(f.getter);
                if (f.setter != null) anonFunctions.add(f.setter);
            }
            for (FunctionSymbol fn : anonFunctions) {
                if (fn.analyzed || fn.syntax.abstractMethod) continue;
                fn.analyzing = true;
                scopes = new ArrayList<>(outerScopesWithoutThis);
                scopes.add(new HashMap<>());
                symbols = new ArrayList<>();
                nextSlot = 0;
                currentFunction = fn;
                returnTypes = new ArrayList<>();
                returnClasses = new ArrayList<>();
                returnGenerics = new ArrayList<>();
                hasCleanup = false;
                Symbol thiz = new Symbol("это", Type.OBJECT, false, 0, anonName);
                scopes.getLast().put("это", thiz);
                symbols.add(thiz);
                nextSlot = 1;
                for (int i = 0; i < fn.syntax.parameters.size(); i++) {
                    Ast.Parameter param = fn.syntax.parameters.get(i);
                    if (scopes.getLast().containsKey(param.name)) fail(param.token, "ИРК-ИМЯ-0002", "Повторный параметр: " + param.name);
                    Type pType = fn.parameters.get(i);
                    Symbol pSym = new Symbol(param.name, pType, false, nextSlot, pType.base() == Type.OBJECT ? canonicalClass(param.typeName, param.token) : null);
                    pSym.genericType = typeSignature(param.typeName);
                    nextSlot += pType.slots;
                    scopes.getLast().put(param.name, pSym);
                    symbols.add(pSym);
                    param.symbol = pSym;
                }
                if (fn.syntax.expressionBody != null) {
                    Type et = analyzeWithTarget(fn.syntax.expressionBody, fn.syntax.declaredReturnType, fn.syntax.token);
                    checkPlatform(fn.syntax.expressionBody, fn.returnType == null ? et : fn.returnType);
                    if (et == Type.VOID) fail(fn.syntax.token, "ИРК-ФУН-0002", "Тело функции => должно возвращать значение");
                    if (fn.returnType == null) {
                        fn.returnType = et;
                        if (et == Type.OBJECT) fn.returnClass = fn.syntax.expressionBody.className;
                        fn.genericReturn = fn.syntax.expressionBody.genericType;
                    } else {
                        et = contextualFloatLiteral(fn.syntax.expressionBody, et, fn.returnType, fn.syntax.token);
                        if (!assignable(et, fn.returnType) || !classesCompatible(fn.syntax.expressionBody.className, fn.returnClass))
                            fail(fn.syntax.token, "ИРК-ФУН-0002", "Тип результата функции не совпадает с объявленным");
                    }
                    new DefiniteAssignment(sourceNow()).verifyExpression(fn.syntax.expressionBody, symbols);
                    collectCaptures(fn.syntax.expressionBody, new java.util.HashSet<>(symbols), captured, null);
                } else {
                    for (Ast.Stmt s : fn.syntax.body.statements()) analyze(s);
                    ControlFlow.Result flow = new ControlFlow().analyze(fn.syntax.body);
                    if (flow.unreachable() != null) fail(flow.unreachable(), "ИРК-ПОТОК-0001", "Недостижимая инструкция после безусловного выхода");
                    new DefiniteAssignment(sourceNow()).verify(fn.syntax.body, symbols);
                    if (fn.returnType == null) {
                        if (returnTypes.isEmpty()) fn.returnType = Type.VOID;
                        else {
                            Type inferred = returnTypes.getFirst();
                            for (Type t : returnTypes) if (t != inferred) fail(fn.syntax.token, "ИРК-ФУН-0002", "Разные типы возвращаемых значений");
                            fn.returnType = inferred;
                            if (inferred == Type.OBJECT) fn.returnClass = returnClasses.getFirst();
                        }
                    } else if (fn.returnType != Type.VOID && flow.canFallThrough()) {
                        fail(fn.syntax.token, "ИРК-ФУН-0002", "Не все пути функции возвращают значение");
                    }
                    collectStatementCaptures(fn.syntax.body, new java.util.HashSet<>(symbols), captured, null);
                }
                if (hasCleanup && fn.returnType != null && fn.returnType != Type.VOID) {
                    Symbol retTemp = new Symbol("$irk$return$" + nextSlot, fn.returnType, false, nextSlot, fn.returnClass);
                    nextSlot += fn.returnType.slots;
                    symbols.add(retTemp);
                    fn.returnTemp = retTemp;
                }
                fn.locals = List.copyOf(symbols);
                fn.maxLocals = nextSlot;
                fn.analyzing = false;
                fn.analyzed = true;
            }
            validateSingleClassContracts(anonCls);
        } finally {
            scopes = savedScopes;
            symbols = savedSymbols;
            nextSlot = savedSlot;
            currentFunction = savedFunction;
            currentClass = savedClass;
            returnTypes = savedReturns;
            returnClasses = savedReturnClasses;
            returnGenerics = savedReturnGenerics;
            hasCleanup = savedCleanup;
        }

        for (Symbol cap : captured) {
            if (cap.mutable) cap.mutableCapture = true;
        }
        anon.captures = List.copyOf(captured);
        anonCls.anonymousCaptures = anon.captures;
        anon.resolvedClass = anonCls;
        anon.type = Type.OBJECT;
        anon.className = exprClassName;
        anon.genericType = exprGenericType;
        anon.platformNullable = false;
        return Type.OBJECT;
    }

    private Type analyzeMethodRef(Ast.MethodRef mref, LambdaTarget target) {
        if (target == null) {
            fail(mref.token, "ИРК-ФУН-0008", "Ссылка на метод требует известный функциональный тип");
        }
        int arity = target.paramTypes().size();
        List<Ast.Parameter> params = new ArrayList<>();
        for (int i = 0; i < arity; i++) {
            params.add(new Ast.Parameter(mref.token, "$mr$p" + i, null, null));
        }
        List<Ast.Argument> allArgs = new ArrayList<>();
        for (int i = 0; i < arity; i++) {
            allArgs.add(new Ast.Argument(mref.token, null, new Ast.Name(mref.token, "$mr$p" + i)));
        }

        Ast.Expr callBody;
        Symbol boundTemp = null;
        if (mref.receiver == null) {
            callBody = new Ast.Call(mref.token, mref.memberName, allArgs);
        } else if (mref.constructorRef) {
            String typeName;
            if (mref.receiver instanceof Ast.Name n && n.name.endsWith("[]")) {
                typeName = n.name;
            } else {
                typeName = classReceiverText(mref.receiver);
            }
            if (typeName == null) fail(mref.token, "ИРК-ФУН-0008", "Ссылка на конструктор требует имя типа");
            callBody = new Ast.NewObject(mref.token, typeName, allArgs);
        } else {
            ClassSymbol ownType = classReceiver(mref.receiver);
            JavaInterop.JavaType javaType = ownType == null ? javaClassReceiver(mref.receiver) : null;
            if (ownType == null && javaType == null && mref.receiver instanceof Ast.Name n
                    && n.name.equals("строка") && lookupIfPresent("строка") == null
                    && (currentClass == null || resolveField(currentClass, "строка") == null)) {
                javaType = interop.load("java.lang.String");
            }
            if (ownType != null || javaType != null) {
                boolean useUnboundInstance = false;
                if (ownType != null) {
                    List<FunctionSymbol> candidates = resolveMethods(ownType, mref.memberName);
                    boolean hasStatic = candidates.stream().anyMatch(m -> m.staticMember && m.parameters.size() == arity);
                    boolean hasInstance = arity >= 1 && candidates.stream().anyMatch(m -> !m.staticMember && m.parameters.size() == arity - 1);
                    if (!hasStatic && hasInstance) useUnboundInstance = true;
                    else if (!hasStatic && !hasInstance) {
                        boolean anyStatic = candidates.stream().anyMatch(m -> m.staticMember);
                        boolean anyInstance = arity >= 1 && candidates.stream().anyMatch(m -> !m.staticMember);
                        if (!anyStatic && anyInstance) useUnboundInstance = true;
                    }
                } else {
                    JavaInterop.ResolvedMethod staticMatch = null;
                    try {
                        staticMatch = interop.method(javaType, mref.memberName, true, target.paramTypes(), target.paramClasses(), null);
                    } catch (IllegalArgumentException ignored) {}
                    JavaInterop.ResolvedMethod instanceMatch = null;
                    if (arity >= 1) {
                        JavaInterop.JavaType firstParamJava = target.paramTypes().getFirst() == Type.STRING ? interop.load("java.lang.String")
                                : (target.paramClasses().getFirst() != null ? interop.load(target.paramClasses().getFirst()) : null);
                        if (firstParamJava != null && interop.isAssignable(javaType, firstParamJava)) {
                            try {
                                instanceMatch = interop.method(javaType, mref.memberName, false,
                                        target.paramTypes().subList(1, arity), target.paramClasses().subList(1, arity), null);
                            } catch (IllegalArgumentException ignored) {}
                        }
                    }
                    if (staticMatch == null && instanceMatch != null) useUnboundInstance = true;
                }
                if (useUnboundInstance) {
                    List<Ast.Argument> tailArgs = allArgs.subList(1, arity);
                    callBody = new Ast.MethodCall(mref.token, new Ast.Name(mref.token, "$mr$p0"), mref.memberName, tailArgs);
                } else {
                    Ast.Expr typeRecv = (mref.receiver instanceof Ast.Name n && n.name.equals("строка"))
                            ? new Ast.Name(mref.token, "java.lang.String") : mref.receiver;
                    callBody = new Ast.MethodCall(mref.token, typeRecv, mref.memberName, allArgs);
                }
            } else {
                Type recvType = expr(mref.receiver);
                if (recvType == Type.VOID || recvType.nullable())
                    fail(mref.token, "ИРК-NULL-0001", "Получатель ссылки на метод не может быть пустым или ничего");
                boundTemp = new Symbol("$irk$mref$" + nextSlot, recvType, false, nextSlot, mref.receiver.className);
                boundTemp.genericType = mref.receiver.genericType;
                nextSlot += recvType.slots;
                symbols.add(boundTemp);
                mref.boundReceiverExpr = mref.receiver;
                mref.boundReceiverTemp = boundTemp;
                callBody = new Ast.MethodCall(mref.token, new Ast.Name(mref.token, boundTemp.name), mref.memberName, allArgs);
            }
        }

        Ast.Lambda desugared;
        if (target.erasedReturnIsVoid()) {
            desugared = new Ast.Lambda(mref.token, params, null, new Ast.Block(List.of(new Ast.ExpressionStmt(mref.token, callBody))));
        } else {
            desugared = new Ast.Lambda(mref.token, params, callBody, null);
        }

        if (boundTemp != null) {
            scopes.add(new HashMap<>());
            scopes.getLast().put(boundTemp.name, boundTemp);
        }
        try {
            analyzeLambda(desugared, target);
        } finally {
            if (boundTemp != null) scopes.removeLast();
        }
        mref.desugared = desugared;
        mref.type = desugared.type;
        mref.className = desugared.className;
        mref.genericType = desugared.genericType;
        mref.platformNullable = false;
        return mref.type;
    }

    private static boolean memorySlice(Ast.Expr receiver) {
        return "иркут.память.Буфер".equals(receiver.className) || "иркут.память.Срез".equals(receiver.className);
    }

    private static String memoryPrimitive(Type type) {
        return switch(type) {
            case BYTE -> "байт"; case SHORT -> "целое16"; case CHAR -> "символ";
            case INT -> "целое32"; case LONG -> "целое64"; case FLOAT -> "дробное32";
            case DOUBLE -> "дробное64"; case BOOL -> "логическое"; default -> null;
        };
    }

    private String memoryElementPrimitive(Ast.Expr receiver,Token token) {
        if(!memorySlice(receiver) || receiver.genericType==null) return null;
        var ref=GenericTypes.parse(receiver.genericType);
        if(ref.args().size()!=1 || ref.args().getFirst().nullable())return null;
        var arg=ref.args().getFirst();
        Type t=elementType(arg,token);
        if(t==Type.OBJECT) {
            Type unboxed=unboxWrapperType(interop.load(arg.name()));
            if(unboxed!=null)t=unboxed;
        }
        return memoryPrimitive(t);
    }

    private boolean densePhysicalMember(Ast.Member member) {
        if(member.safe)return false;
        if(member.field!=null)return member.field.syntax.denseComponent;
        if(member.binaryProperty==null || member.object.className==null)return false;
        var meta=interop.readIrkutMetadata(member.object.className);
        if(meta.isEmpty() || !meta.get().layout().startsWith("dense:v1:"))return false;
        String[] parts=meta.get().layout().split(":",5);
        return parts.length==5 && java.util.Arrays.stream(parts[4].split(",")).anyMatch(s->s.startsWith(member.name+"="));
    }

    private record DenseIndex(Ast.MethodCall index,String path) {}

    private DenseIndex denseIndex(Ast.Member member) {
        java.util.ArrayDeque<String> path=new java.util.ArrayDeque<>();
        Ast.Expr node=member;
        while(node instanceof Ast.Member m) {
            if(!densePhysicalMember(m))return null;
            path.addFirst(m.name); node=m.object;
        }
        if(node instanceof Ast.MethodCall call && call.indexSyntax && !call.safe && memorySlice(call.object) && call.arguments.size()==1)
            return new DenseIndex(call,String.join(".",path));
        return null;
    }

    private void lowerDenseRead(Ast.Member member) {
        String suffix=memoryPrimitive(member.type);
        if(suffix==null)return;
        DenseIndex info=denseIndex(member);
        if(info==null)return;
        var call=new Ast.MethodCall(member.token,info.index.object,"получить_"+suffix,List.of(info.index.arguments.getFirst(),new Ast.Argument(member.token,null,new Ast.Literal(member.token,info.path))));
        expr(call); member.denseRead=call;
    }

    private Type expr(Ast.Expr expr) {
        if(expr instanceof Ast.Interpolated formatted) {
            for(Ast.Expr part:formatted.parts) {
                Type type=expr(part);
                if(type==Type.VOID || type==Type.FUNCTION || type==Type.NFUNCTION)
                    fail(part.token,"ИРК-ТИП-0601","Нельзя интерполировать значение типа "+type);
            }
            expr.type=Type.STRING;
            return Type.STRING;
        }
        if (expr instanceof Ast.WhenExpr when) return analyzeWhenExpr(when);
        if (expr instanceof Ast.AnonymousClass anon) return analyzeAnonymousClass(anon);
        if (expr instanceof Ast.MethodRef mref) return analyzeMethodRef(mref, null);
        if (expr instanceof Ast.TypeTest test) return analyzeTypeTest(test);
        if (expr instanceof Ast.TypeCast cast) return analyzeTypeCast(cast);
        if (expr instanceof Ast.ClassLiteral cls) return resolveClassLiteral(cls.typeName, cls.token, cls);
        if (expr instanceof Ast.ListLiteral list) return analyzeList(list);
        if (expr instanceof Ast.Lambda lambda) return analyzeLambda(lambda);
        if (expr instanceof Ast.NewObject obj) {
            if(obj.name.endsWith("[]")) {
                typeOf(obj.name,obj.token);
                String elemTypeName = obj.name.substring(0, obj.name.length() - 2);
                ClassSymbol ownElem = ownClass(elemTypeName, obj.token);
                String array=canonicalClass(obj.name,obj.token);
                if (ownElem != null) {
                    if (obj.arguments.size() != 1 || obj.arguments.getFirst().name() != null
                            || expr(obj.arguments.getFirst().value()) != Type.INT)
                        fail(obj.token, "ИРК-ТИП-0601", "Размер массива должен быть одним целым значением");
                    obj.irkutArrayElementClass = ownElem.syntax.name;
                    obj.resolvedClass = array;
                    obj.type = Type.OBJECT;
                    obj.className = array;
                    return Type.OBJECT;
                }
                JavaInterop.JavaType arrayClass=interop.load(array);
                if(arrayClass==null || !arrayClass.isArray() || !JavaInterop.supported(arrayClass))
                    fail(obj.token,"ИРК-JVM-0002","Неподдерживаемый Java-массив: "+obj.name);
                if(obj.arguments.size()!=1 || obj.arguments.getFirst().name()!=null ||
                    expr(obj.arguments.getFirst().value())!=Type.INT)
                    fail(obj.token,"ИРК-ТИП-0601","Размер Java-массива должен быть одним целым значением");
                obj.javaArrayComponent=arrayClass.getComponentType();
                obj.resolvedClass=array;
                obj.type=Type.OBJECT;obj.className=array;
                return Type.OBJECT;
            }
            GenericTypes.Reference constructed=GenericTypes.parse(obj.name);
            String rawName=constructed.name();
            if(constructed.nullable())fail(obj.token,"ИРК-ТИП-0601","Нельзя создавать nullable-тип через новый");
            if(constructed.collection() || !constructed.args().isEmpty())typeOf(obj.name,obj.token);
            if(constructed.shortName().equals("Массив") && constructed.args().size()==1) {
                String element=constructed.args().getFirst().canonical();
                if(!constructed.args().getFirst().nullable() &&
                   !java.util.Set.of("байт","целое16","символ","целое32","целое64","дробное32","дробное64","логическое").contains(element))
                    fail(obj.token,"ИРК-NULL-0001","Массив с не-nullable ссылками создавайте полным литералом [..]; для пустых ячеек используйте T?");
            }
            ClassSymbol cls = ownClass(rawName,obj.token);
            if (cls == null) {
                JavaInterop.JavaType target = javaClass(rawName,obj.token);
                if (target == null) fail(obj.token,"ИРК-ТИП-0601","Неизвестный класс: "+obj.name);
                List<Type> types = new ArrayList<>(); List<String> names = new ArrayList<>();
                List<JavaInterop.ArgHint> hints = new ArrayList<>();
                for (Ast.Argument argument : obj.arguments) {
                    
                    if (isFunctionalExpr(argument.value())) {
                        types.add(null); names.add(null); hints.add(functionalArgHint(argument.value()));
                    } else {
                        types.add(expr(argument.value())); names.add(argument.value().className);
                        hints.add(argHint(argument.value()));
                    }
                }
                boolean named=obj.arguments.stream().anyMatch(a->a.name()!=null);
                obj.javaConstructor = named ? null : resolveJava(obj.token,()->interop.constructor(target,types,names,hints));
                if (obj.javaConstructor==null) {
                    var binary=resolveJava(obj.token,()->interop.binaryConstructor(target,obj.arguments.stream().map(Ast.Argument::name).toList(),types,names,hints));
                    if(binary!=null){obj.javaConstructor=binary.constructor();obj.binaryConstructorPlan=binary.plan();}
                }
                if (obj.javaConstructor == null || !obj.javaConstructor.supportedArguments())
                    fail(obj.token,"ИРК-JVM-0002","Нет поддерживаемого публичного конструктора Java: "+obj.name);
                var ctorMeta = interop.readIrkutConstructorMetadata(obj.javaConstructor.owner(), obj.javaConstructor.descriptor());
                if (ctorMeta.isPresent() && ctorMeta.get().moduleInternal() && !ctorMeta.get().module().equals(moduleNow()))
                    fail(obj.token,"ИРК-ДОСТ-0002","Внутренний конструктор другого модуля недоступен: "+obj.name);
                java.util.Map<String, JavaInterop.GenericSig> ctorBindings =
                        javaReceiverBindings(target, GenericTypes.collectionSignature(obj.name), obj.token);
                for(int i=0;i<obj.arguments.size();i++) {
                    Ast.Expr actual=obj.arguments.get(i).value();
                    int parameter=obj.binaryConstructorPlan==null?i:obj.binaryConstructorPlan.parameterForArgument(i);
                    if (isFunctionalExpr(actual)) {
                        JavaInterop.JavaType paramCls = obj.javaConstructor.argumentType(parameter);
                        JavaInterop.GenericSig gParam = obj.javaConstructor.genericArgumentType(parameter);
                        analyzeFunctional(actual, resolveLambdaTargetFromJava(paramCls, gParam, ctorBindings, actual.token));
                    }
                    applyJavaLiteralNarrowing(actual,obj.javaConstructor.argumentType(parameter),actual.token);
                    if (interop.constructorParameterNullness(obj.javaConstructor,parameter) == JavaInterop.Nullness.NONNULL) {
                        checkPlatform(actual, actual.type);
                        if (actual.type == Type.NULL || actual.type.nullable()) fail(actual.token,"ИРК-NULL-0003","Аргумент Java-конструктора с @NonNull/@NullMarked может быть пустым");
                    }
                }
                obj.resolvedClass=target.getName();
                expr.type=Type.OBJECT;expr.className=target.getName();expr.genericType=GenericTypes.collectionSignature(obj.name);return expr.type;
            }
            java.util.Map<String,String> classTypes=classBindings(obj.name,cls,obj.token);
            if(cls.syntax.interfaceType||cls.syntax.abstractType||cls.syntax.enumType)
                fail(obj.token,"ИРК-ООП-0003","Нельзя создать интерфейс, абстрактный класс или перечисление: "+obj.name);
            ConstructorResolution res = resolveConstructorOverload(cls, obj.arguments, classTypes, obj.token, null, false, false);
            obj.target = res.target();
            obj.typeBindings=java.util.Map.copyOf(classTypes);
            obj.invocation = res.invocation();
            expr.type=Type.OBJECT; expr.className=cls.syntax.name;expr.genericType=typeSignature(obj.name); return Type.OBJECT;
        }
        if (expr instanceof Ast.Member member) {
            if ((member.name.equals("class") || member.name.equals("класс")) && !member.safe) {
                Ast.Name root = classReceiverRoot(member.object);
                if (root != null && lookupIfPresent(root.name) == null &&
                        (currentClass == null || resolveField(currentClass, root.name) == null)) {
                    String targetName = classReceiverText(member.object);
                    if (targetName != null) return resolveClassLiteral(targetName, member.token, member);
                }
            }
            if((member.name.equals("размер") || member.name.equals("length")) && !member.safe) {
                Type collection=expr(member.object);
                if(collection.nullable())fail(member.token,"ИРК-NULL-0001","Обращение к nullable-коллекции требует проверки на пусто");
                String signature=member.object.genericType;
                if(member.name.equals("размер") && signature!=null && GenericTypes.parse(signature).collection()) {
                    member.collectionSizeProperty=true;
                    expr.type=Type.INT;
                    return Type.INT;
                }
                JavaInterop.JavaType maybeArray=interop.load(member.object.className==null?"":member.object.className);
                if((maybeArray!=null && maybeArray.isArray()) || irkutArrayElement(member.object.className)!=null) {
                    checkPlatform(member.object, member.object.type);
                    member.javaArrayLength=true;
                    expr.type=Type.INT;
                    return Type.INT;
                }
            }
            ClassSymbol staticOwner=classReceiver(member.object);
            boolean staticJava = false;
            JavaInterop.JavaType receiverClass = null;
            if (staticOwner==null) {
                receiverClass=javaClassReceiver(member.object);
                if(receiverClass!=null) staticJava=true;
            }
            if(!staticJava && staticOwner==null) {
                Type receiver=expr(member.object);
                if (receiver.base() != Type.OBJECT && receiver.base() != Type.STRING)
                    fail(member.token,"ИРК-ТИП-0601","Доступ к полю требует объект");
                if(receiver.nullable() && !member.safe)
                    fail(member.token,"ИРК-NULL-0001","Для nullable-объекта используйте ?. либо проверку на пусто");
                receiverClass = interop.load(member.object.className==null ? "java.lang.String":member.object.className);
            }
            if(receiverClass==null && staticOwner==null && member.object.className!=null) {
                ClassSymbol declaredOwn=ownClassSilent(member.object.className);
                if(declaredOwn!=null && declaredOwn.externalParent!=null && resolveField(declaredOwn,member.name)==null)
                    receiverClass=declaredOwn.externalParent;
            }
            if(receiverClass!=null) {
                if(staticJava && member.safe)fail(member.token,"ИРК-NULL-0004","?. неприменим к имени Java-класса");
                member.javaField=interop.field(receiverClass,member.name,staticJava);
                if(member.javaField==null && !staticJava && currentClass!=null && currentClass.externalParent!=null &&
                    interop.isAssignable(receiverClass, currentClass.externalParent) &&
                    (member.object instanceof Ast.Name name && (name.name.equals("это") || name.name.equals("родитель"))))
                    member.javaField=interop.inheritedProtectedField(receiverClass,member.name,false);
                if(member.javaField==null) {
                    member.binaryProperty=interop.binaryProperty(receiverClass,member.name,staticJava);
                    if(member.binaryProperty!=null) {
                        var getter=member.binaryProperty.getter();
                        var propMeta=interop.readIrkutMethodMetadata(getter.owner(),getter.name(),getter.descriptor());
                        if(propMeta.isPresent() && propMeta.get().moduleInternal() && !propMeta.get().module().equals(moduleNow()))
                            fail(member.token,"ИРК-ДОСТ-0002","Внутреннее свойство другого модуля недоступно: "+member.name);
                        expr.type=JavaInterop.type(getter.result());
                        Type metadata=JavaInterop.metadataType(interop.readIrkutMethodMetadata(getter.owner(),getter.name(),getter.descriptor()),"returnType");
                        if(metadata!=null)expr.type=metadata;
                        expr.className=expr.type.base()==Type.OBJECT?getter.result().getName():null;
                        String generic=resolvedJavaGeneric(getter.genericResult(),javaMemberBindings(receiverClass,member.object,getter.owner(),member.token));
                        if(generic!=null) {
                            expr.type=typeOf(generic,member.token);
                            expr.className=expr.type.base()==Type.OBJECT?canonicalClass(generic,member.token):null;
                            expr.genericType=typeSignature(generic);
                        }
                        var nullness=interop.returnNullness(getter);
                        if(nullness==JavaInterop.Nullness.NULLABLE || member.safe)expr.type=expr.type.asNullable();
                        expr.platformNullable=nullness==JavaInterop.Nullness.PLATFORM && !getter.result().isPrimitive() && !member.safe;
                        lowerDenseRead(member);
                        return expr.type;
                    }
                }
                if(member.javaField==null || !JavaInterop.supported(member.javaField.result()))
                    fail(member.token,"ИРК-JVM-0002","Нет доступного Java-поля: "+member.name);
                expr.type=JavaInterop.type(member.javaField.result());
                var fieldMeta = interop.readIrkutFieldMetadata(member.javaField.owner(),member.javaField.name(),member.javaField.descriptor());
                if(fieldMeta.isPresent() && fieldMeta.get().moduleInternal() && !fieldMeta.get().module().equals(moduleNow()))
                    fail(member.token,"ИРК-ДОСТ-0002","Внутреннее поле недоступно: " + member.name);
                Type binaryType=JavaInterop.metadataType(fieldMeta,"fieldType");
                if(binaryType!=null)expr.type=binaryType;
                if(member.safe && expr.type!=Type.VOID) expr.type=expr.type.asNullable();
                expr.className=expr.type.base()==Type.OBJECT?member.javaField.result().getName():null;
                expr.platformNullable=!member.javaField.result().isPrimitive() && !member.safe;
                String genericField = resolvedJavaGeneric(interop.fieldGenericSignature(member.javaField),
                    javaMemberBindings(receiverClass, member.object, member.javaField.owner(), member.token));
                if (genericField != null) {
                    expr.type = typeOf(genericField, member.token).asNullable();
                    expr.className = expr.type.base()==Type.OBJECT ? canonicalClass(genericField, member.token) : null;
                    expr.genericType = typeSignature(genericField);
                    expr.platformNullable = false;
                }
                if(!member.javaField.result().isPrimitive()) {
                    JavaInterop.Nullness nullness=interop.fieldNullness(member.javaField);
                    if(nullness==JavaInterop.Nullness.NULLABLE) {
                        expr.type=expr.type.asNullable();expr.platformNullable=false;
                    } else if(nullness==JavaInterop.Nullness.NONNULL) {
                        expr.platformNullable=false;
                        if (genericField != null && !member.safe) expr.type=expr.type.base();
                    }
                }
                return expr.type;
            }
            if (member.object.className==null) fail(member.token,"ИРК-ТИП-0601","Нужен объект класса Иркута");
            ClassSymbol cls=staticOwner==null?ownClassSilent(member.object.className):staticOwner;
            FieldSymbol field=resolveField(cls,member.name);
            if (field==null) fail(member.token, "ИРК-ИМЯ-0001", "Неизвестное поле: " + member.name);
            if(staticOwner!=null && !field.staticMember)fail(member.token,"ИРК-ДОСТ-0002","Поле экземпляра требует объект: "+member.name);
            if(staticOwner==null && field.staticMember)fail(member.token,"ИРК-ДОСТ-0002","К общему полю обращайтесь через имя класса: "+member.name);
            if(member.safe && field.staticMember)fail(member.token,"ИРК-NULL-0004","?. неприменим к общему полю");
            checkStaticInitializationOrder(field,member.token);
            if (field.syntax.moduleInternal && !classes.get(field.ownerClass).syntax.module.equals(moduleNow()))
                fail(member.token,"ИРК-ДОСТ-0002","Внутреннее поле недоступно: "+member.name);
            if (!canAccess(field.ownerClass,field.publicAccess,field.protectedAccess,member.object))
                fail(member.token, "ИРК-ДОСТ-0001", "Поле приватное: " + member.name);
            member.field=field;
            java.util.Map<String,String> binding=inheritedBindings(member.object.genericType,
                    classes.get(member.object.className),classes.get(field.ownerClass),member.token);
            String resolvedType=substitute(fieldName(field),binding);
            expr.type=resolvedType==null?field.type:typeOf(resolvedType,member.token);
            if(member.safe)expr.type=expr.type.asNullable();
            expr.className=expr.type.base()==Type.OBJECT?(resolvedType==null?field.className:canonicalClass(resolvedType,member.token)):null;
            expr.genericType=resolvedType==null?field.genericType:typeSignature(resolvedType);lowerDenseRead(member);return expr.type;
        }
        if (expr instanceof Ast.MethodCall call) {
            ClassSymbol staticOwner=classReceiver(call.object);
            boolean staticJava=false;
            JavaInterop.JavaType receiverClass=null;
            if (staticOwner==null) {
                receiverClass=javaClassReceiver(call.object);
                if(receiverClass!=null) staticJava=true;
            }
            Type receiver = (staticJava || staticOwner!=null) ? Type.OBJECT : expr(call.object);
            if(!staticJava && staticOwner==null && (receiver.base()==Type.OBJECT || receiver.base()==Type.STRING))
                receiverClass=interop.load(receiver.base()==Type.STRING ? "java.lang.String" : call.object.className==null ? "" : call.object.className);
            if(receiver.nullable() && !call.safe) fail(call.token,"ИРК-NULL-0001","Для nullable-объекта используйте ?. либо проверку на пусто");
            if(call.memoryTypeArgument && (staticJava || staticOwner!=null || !"иркут.память.Арена".equals(call.object.className)))
                fail(call.token,"ИРК-ПАМ-0003","Запись выделить<Тип>(...) применима только к Арена");
            if(receiverClass==null && staticOwner==null && call.object.className!=null) {
                ClassSymbol declaredOwn=ownClassSilent(call.object.className);
                if(declaredOwn!=null && declaredOwn.externalParent!=null && resolveMethods(declaredOwn,call.name).isEmpty())
                    receiverClass=declaredOwn.externalParent;
            }
            if(receiverClass!=null && receiverClass.isArray() && call.indexSyntax) {
                checkPlatform(call.object, call.object.type);
                if(call.arguments.size()!=1 || call.arguments.getFirst().name()!=null ||
                   expr(call.arguments.getFirst().value())!=Type.INT)
                    fail(call.token,"ИРК-ТИП-0601","Индекс Java-массива должен быть целым");
                call.javaArrayComponent=receiverClass.getComponentType();
                expr.type=JavaInterop.type(call.javaArrayComponent);
                expr.className=expr.type.base()==Type.OBJECT?call.javaArrayComponent.getName():null;
                expr.platformNullable=!call.javaArrayComponent.isPrimitive();
                return expr.type;
            }
            if (receiverClass == null && staticOwner == null && call.indexSyntax) {
                String irkutElem = irkutArrayElement(call.object.className);
                if (irkutElem != null) {
                    if (call.arguments.size() != 1 || call.arguments.getFirst().name() != null
                            || expr(call.arguments.getFirst().value()) != Type.INT)
                        fail(call.token, "ИРК-ТИП-0601", "Индекс массива должен быть целым");
                    call.javaArrayComponent = interop.load("java.lang.Object");
                    expr.type = Type.OBJECT;
                    expr.className = irkutElem;
                    expr.platformNullable = false;
                    return expr.type;
                }
            }
            if(call.indexSyntax && !call.safe && !staticJava && staticOwner==null && memorySlice(call.object)) {
                String suffix=memoryElementPrimitive(call.object,call.token);
                if(suffix!=null) {
                    var lowered=new Ast.MethodCall(call.token,call.object,"получить_"+suffix,call.arguments);
                    Type result=expr(lowered); call.primitiveIndex=lowered;
                    expr.type=result; expr.className=lowered.className; expr.genericType=lowered.genericType;
                    return result;
                }
            }
            if(receiverClass!=null) {
                if(staticJava && call.safe)fail(call.token,"ИРК-NULL-0004","?. неприменим к статическому Java-вызову");
                List<Type> types=new ArrayList<>();List<String> names=new ArrayList<>();
                List<JavaInterop.ArgHint> hints=new ArrayList<>();
                for(Ast.Argument argument:call.arguments) {
                    
                    if (isFunctionalExpr(argument.value())) {
                        types.add(null); names.add(null); hints.add(functionalArgHint(argument.value()));
                    } else {
                        types.add(expr(argument.value())); names.add(argument.value().className);
                        hints.add(argHint(argument.value()));
                    }
                }
                CollectionResult collectionResult=null;
                if(!staticJava && call.object.genericType!=null && GenericTypes.parse(call.object.genericType).collection()) {
                    collectionResult=collectionCall(call,call.object.genericType);
                    if(collectionResult==null)fail(call.token,"ИРК-ОБОБ-0002","Неизвестный метод типизированной коллекции: "+call.name);
                }
                final JavaInterop.JavaType javaOwner=receiverClass; final boolean javaStatic=staticJava;
                boolean named=call.arguments.stream().anyMatch(a->a.name()!=null);
                call.javaMethod=named?null:resolveJava(call.token,()->interop.method(javaOwner,call.name,javaStatic,types,names,hints));
                if(call.javaMethod==null) {
                    var binary=resolveJava(call.token,()->interop.binaryMethod(javaOwner,call.name,javaStatic,call.arguments.stream().map(Ast.Argument::name).toList(),types,names,hints));
                    if(binary!=null){call.javaMethod=binary.method();call.binaryMethodPlan=binary.plan();}
                }
                if(call.javaMethod==null && !named && !javaStatic && currentClass!=null && currentClass.externalParent!=null &&
                    interop.isAssignable(javaOwner, currentClass.externalParent) &&
                    (call.object instanceof Ast.Name name && (name.name.equals("это") || name.name.equals("родитель"))))
                    call.javaMethod=resolveJava(call.token,()->interop.inheritedProtectedMethod(javaOwner,call.name,types,names,hints));
                if(call.javaMethod==null || !call.javaMethod.supportedArguments() ||
                    !JavaInterop.supported(call.javaMethod.result()))
                    fail(call.token,"ИРК-JVM-0002","Нет поддерживаемого Java-метода: "+receiverClass.getName()+"."+call.name);
                var methodMeta = interop.readIrkutMethodMetadata(call.javaMethod.owner(), call.javaMethod.name(), call.javaMethod.descriptor());
                if (methodMeta.isPresent() && methodMeta.get().moduleInternal() && !methodMeta.get().module().equals(moduleNow()))
                    fail(call.token,"ИРК-ДОСТ-0002","Внутренний метод другого модуля недоступен: "+call.name);
                java.util.Map<String, JavaInterop.GenericSig> recvBindings =
                        javaStatic ? java.util.Map.of() : javaReceiverBindings(javaOwner, call.object.genericType, call.token);
                JavaCallGenerics callGenerics = javaCallGenerics(call, javaOwner);
                for(int i=0;i<call.arguments.size();i++) {
                    Ast.Expr actual=call.arguments.get(i).value();
                    int parameter=call.binaryMethodPlan==null?i:call.binaryMethodPlan.parameterForArgument(i);
                    if (isFunctionalExpr(actual)) {
                        JavaInterop.JavaType paramCls = call.javaMethod.argumentType(parameter);
                        JavaInterop.GenericSig gParam = call.javaMethod.genericArgumentType(parameter);
                        analyzeFunctional(actual, resolveLambdaTargetFromJava(paramCls, gParam, recvBindings, actual.token));
                        continue;
                    }
                    if (collectionResult == null) applyJavaLiteralNarrowing(actual, call.javaMethod.argumentType(parameter), actual.token);
                    if (interop.parameterNullness(call.javaMethod,parameter) == JavaInterop.Nullness.NONNULL) {
                        checkPlatform(actual, actual.type);
                        if (actual.type == Type.NULL || actual.type.nullable()) fail(actual.token,"ИРК-NULL-0003","Аргумент Java-параметра с @NonNull/@NullMarked может быть пустым: "+call.name);
                    }
                    // Java parameterized types carry constraints that disappear from JVM descriptors.
                    // Enforce known type arguments before invoking the erased Java method.
                    Ast.Expr argument=call.arguments.get(i).value();
                    if(!javaParameterizedArgumentCompatible(argument,call.javaMethod.genericArgumentType(parameter)))
                        fail(argument.token,"ИРК-ОБОБ-0001","Несовместимый Java generic-аргумент: "+
                            argument.genericType+" не удовлетворяет "+call.javaMethod.genericArgumentType(parameter).typeName());
                    JavaInterop.GenericSig formal = call.javaMethod.genericArgumentType(parameter);
                    if (formal instanceof JavaInterop.TypeVarSig variable && callGenerics.bounds().containsKey(variable.name())) {
                        for (var bound : callGenerics.bounds().get(variable.name())) {
                            String constraint = javaGenericReference(interop.fromClassfileSig(bound), callGenerics.resultBindings());
                            checkJavaGenericBound(argument, constraint, argument.token);
                        }
                        continue;
                    }
                    String expectedJavaGeneric=resolvedJavaGeneric(formal, callGenerics.classBindings());
                    if(expectedJavaGeneric==null)continue;
                    Type expected=typeOf(expectedJavaGeneric,call.token);
                    if(!javaGenericValueAssignable(argument.type,expected) ||
                        (expected.base()==Type.OBJECT && !classesCompatible(argument.className,canonicalClass(expectedJavaGeneric,call.token))) ||
                        !genericAssignable(argument,typeSignature(expectedJavaGeneric),argument.token))
                        fail(argument.token,"ИРК-ОБОБ-0001","Java generic-параметр требует "+expectedJavaGeneric);
                }
                String dimensionError=ScienceDimensions.callError(call);
                if(dimensionError!=null)fail(call.token,"ИРК-ФИЗ-0001",dimensionError);
                expr.type=JavaInterop.type(call.javaMethod.result());
                Type binaryType=JavaInterop.metadataType(interop.readIrkutMethodMetadata(call.javaMethod.owner(),call.javaMethod.name(),call.javaMethod.descriptor()),"returnType");
                if(binaryType!=null)expr.type=binaryType;
                if(call.safe && expr.type!=Type.VOID) expr.type=expr.type.asNullable();
                expr.className=expr.type.base()==Type.OBJECT ? call.javaMethod.result().getName():null;
                expr.platformNullable=collectionResult==null && !call.javaMethod.result().isPrimitive() && !call.safe;
                if(call.javaMethod.owner().startsWith("иркут/время/") ||
                   call.javaMethod.owner().equals("иркут/файлы/Файлы") ||
                   call.javaMethod.owner().equals("иркут/текст/Текст") ||
                   call.javaMethod.owner().equals("иркут/основа/Аргументы") ||
                   (call.javaMethod.owner().equals("java/lang/Enum") && (call.name.equals("name") || call.name.equals("toString"))))
                    expr.platformNullable=false;
                if(call.javaMethod.owner().equals("иркут/основа/Аргументы") && call.name.equals("получить")) {
                    expr.genericType="Массив<строка>";
                }
                if(call.javaMethod.owner().equals("иркут/файлы/Чтение") && call.name.equals("прочитать_строку")) {
                    expr.type=Type.NSTRING;
                    expr.platformNullable=false;
                }
                if(call.javaMethod.owner().equals("иркут/текст/Текст") && call.name.equals("разделить")) {
                    expr.genericType="Список<строка>";
                }
                String javaGenericReturn=resolvedJavaGeneric(call.javaMethod.genericResult(),callGenerics.resultBindings());
                if(javaGenericReturn!=null) {
                    expr.type=typeOf(javaGenericReturn,call.token).asNullable();
                    // These runtime factories have an established non-null contract.
                    // Keep that contract when their ParameterizedType result is recovered.
                    if((call.javaMethod.owner().equals("иркут/текст/Текст") && call.name.equals("разделить")) ||
                       (call.javaMethod.owner().equals("иркут/основа/Аргументы") && call.name.equals("получить")))
                        expr.type=expr.type.base();
                    expr.className=expr.type.base()==Type.OBJECT?canonicalClass(javaGenericReturn,call.token):null;
                    expr.genericType=typeSignature(javaGenericReturn);
                    expr.platformNullable=false;
                }
                if(collectionResult!=null) {
                    expr.type=collectionResult.type();
                    if(call.safe && expr.type!=Type.VOID)expr.type=expr.type.asNullable();
                    expr.className=collectionResult.className();
                    expr.genericType=collectionResult.genericType();
                }
                if(!call.javaMethod.result().isPrimitive() && collectionResult==null) {
                    JavaInterop.Nullness nullness=interop.returnNullness(call.javaMethod);
                    if(nullness==JavaInterop.Nullness.NULLABLE) {
                        expr.type=expr.type.asNullable();
                        expr.platformNullable=false;
                    } else if(nullness==JavaInterop.Nullness.NONNULL) {
                        expr.platformNullable=false;
                        if (javaGenericReturn != null && !call.safe) expr.type=expr.type.base();
                    }
                }
                return expr.type;
            }
            if (receiver.base()!=Type.OBJECT || call.object.className==null)
                fail(call.token, "ИРК-ТИП-0601", "Вызов метода требует объект класса Иркута");
            ClassSymbol cls=staticOwner==null?classes.get(call.object.className):staticOwner;
            java.util.Map<String,String> methodBindings=staticOwner!=null?java.util.Map.of():classBindings(call.object.genericType,cls,call.token);
            List<FunctionSymbol> choices=resolveMethods(cls,call.name);
            if (choices.isEmpty()) fail(call.token, "ИРК-ИМЯ-0001", "Неизвестный метод: " + call.name);
            List<Type> args=new ArrayList<>();
            java.util.Set<String> seenArguments=new java.util.HashSet<>();
            for (Ast.Argument arg:call.arguments) {
                if(arg.name()!=null && !seenArguments.add(arg.name()))
                    fail(arg.token(),"ИРК-ФУН-0007","Повторный аргумент: "+arg.name());
                if (isFunctionalExpr(arg.value())) {
                    args.add(null);
                } else {
                    Type actual=expr(arg.value());
                    if(actual==Type.VOID)fail(arg.token(),"ИРК-ТИП-0601","Аргумент не может быть ничего");
                    args.add(actual);
                }
            }
            FunctionSymbol chosen=null;
            int[] chosenMapping=null;
            int bestDefaults=Integer.MAX_VALUE;
            java.util.Map<String,String> chosenBindings=java.util.Map.of();
            int bestCost=Integer.MAX_VALUE;
            boolean ambiguous=false;
            for(FunctionSymbol candidate:choices) {
                if(staticOwner!=null && !candidate.staticMember || staticOwner==null && candidate.staticMember) continue;
                int n=candidate.parameters.size();
                if(args.size()>n)continue;
                boolean good=true;
                int cost=0,defaults=0,position=0;
                boolean[] used=new boolean[n];
                int[] mapping=new int[args.size()];
                java.util.Map<String,String> ownerBindings=staticOwner!=null?java.util.Map.of():
                        inheritedBindings(call.object.genericType,cls,classes.get(candidate.ownerClass),call.token);
                java.util.Map<String,String> bindings=new java.util.LinkedHashMap<>(ownerBindings);
                java.util.Set<String> ownParams=new java.util.LinkedHashSet<>(candidate.syntax.typeParameters);
                for(int i=0;i<args.size();i++) {
                    Ast.Argument supplied=call.arguments.get(i);
                    int at;
                    if(supplied.name()==null)at=position++;
                    else {
                        at=-1;
                        for(int j=0;j<n;j++)if(candidate.syntax.parameters.get(j).name.equals(supplied.name())){at=j;break;}
                    }
                    if(at<0 || at>=n || used[at]){good=false;break;}
                    used[at]=true;mapping[i]=at;
                    String formal=substitute(parameterName(candidate.syntax.parameters.get(at)),ownerBindings);
                    if (supplied.value() instanceof Ast.Lambda lam) {
                        String requiredName=substitute(formal,bindings);
                        LambdaTarget lt = resolveLambdaTargetFromName(requiredName, call.token);
                        if (lt == null || lt.paramTypes().size() != lam.parameters.size()) { good = false; break; }
                        continue;
                    }
                    if (supplied.value() instanceof Ast.MethodRef) {
                        String requiredName=substitute(formal,bindings);
                        LambdaTarget lt = resolveLambdaTargetFromName(requiredName, call.token);
                        if (lt == null) { good = false; break; }
                        continue;
                    }
                    if(!ownParams.isEmpty() && referencesTypeVar(formal,ownParams) &&
                        !inferBinding(formal,expressionTypeName(supplied.value()),bindings,ownParams)) {good=false;break;}
                    String requiredName=substitute(formal,bindings);
                    Type requiredType=typeOf(requiredName,call.token);
                    if(args.get(i)!=candidate.parameters.get(at))cost++;
                    if(!assignable(args.get(i),requiredType) ||
                        (requiredType.base()==Type.OBJECT && !classesCompatible(supplied.value().className,canonicalClass(requiredName,call.token)))
                        || !genericAssignable(supplied.value(),typeSignature(requiredName),call.token)){good=false;break;}
                }
                if(!good)continue;
                for(int i=0;i<n;i++)if(!used[i]){
                    if(candidate.syntax.parameters.get(i).defaultValue==null){good=false;break;}
                    defaults++;
                }
                if(good && !satisfiesBounds(candidate.syntax.typeParameters,candidate.syntax.typeBounds,bindings,call.token))good=false;
                if(good){
                    if(cost<bestCost || cost==bestCost && defaults<bestDefaults){
                        chosen=candidate;chosenMapping=mapping;bestCost=cost;bestDefaults=defaults;
                        ambiguous=false;chosenBindings=java.util.Map.copyOf(bindings);
                    }else if(cost==bestCost && defaults==bestDefaults)ambiguous=true;
                }
            }
            if(ambiguous) fail(call.token,"ИРК-ФУН-0005","Неоднозначный вызов метода: "+call.name);
            if(chosen==null) fail(call.token,"ИРК-ФУН-0006","Нет подходящего метода: "+call.name);
            for (int i = 0; i < call.arguments.size(); i++) {
                checkPlatform(call.arguments.get(i).value(), typeOf(substitute(parameterName(chosen.syntax.parameters.get(chosenMapping[i])), chosenBindings), call.token));
                if (isFunctionalExpr(call.arguments.get(i).value())) {
                    String requiredName = substitute(parameterName(chosen.syntax.parameters.get(chosenMapping[i])), chosenBindings);
                    analyzeFunctional(call.arguments.get(i).value(), resolveLambdaTargetFromName(requiredName, call.arguments.get(i).token()));
                }
            }
            if(chosen.returnType==null) ensureAnalyzed(chosen);
            if(chosen.syntax.moduleInternal && !chosen.syntax.module.equals(moduleNow()))
                fail(call.token,"ИРК-ДОСТ-0002","Внутренний метод недоступен: "+call.name);
            if(!canAccess(chosen.ownerClass,chosen.publicAccess,chosen.protectedAccess,call.object))
                fail(call.token,"ИРК-ДОСТ-0001","Метод приватный: "+call.name);
            if(call.object instanceof Ast.Name obj && obj.name.equals("родитель") && chosen.syntax.abstractMethod)
                fail(call.token,"ИРК-ООП-0002","Нельзя вызвать абстрактный метод через родитель: "+call.name);
            call.target=chosen;
            call.typeBindings=chosenBindings;
            call.invocation=planInvocation(chosen,call.arguments,chosenMapping);
            String returnName=substitute(returnName(chosen),chosenBindings);
            expr.type=returnName==null?chosen.returnType:typeOf(returnName,call.token);
            if(call.safe && expr.type!=Type.VOID)expr.type=expr.type.asNullable();
            expr.className=expr.type.base()==Type.OBJECT?(returnName==null?chosen.returnClass:canonicalClass(returnName,call.token)):null;
            expr.genericType=returnName==null?chosen.genericReturn:typeSignature(returnName); return expr.type;
        }
        if (expr instanceof Ast.Call call) {
            Type castTarget = switch(call.name) {
                case "байт" -> Type.BYTE;
                case "целое16" -> Type.SHORT;
                case "символ" -> Type.CHAR;
                case "целое32" -> Type.INT;
                case "целое64" -> Type.LONG;
                case "дробное32" -> Type.FLOAT;
                case "дробное64" -> Type.DOUBLE;
                default -> null;
            };
            if(castTarget!=null) {
                if(call.arguments.size()!=1 || call.arguments.getFirst().name()!=null)
                    fail(call.token,"ИРК-ФУН-0006","Числовое преобразование требует один позиционный аргумент");
                Type actual=expr(call.arguments.getFirst().value());
                if(!actual.numeric() && actual!=Type.CHAR && actual!=Type.STRING)
                    fail(call.token,"ИРК-ТИП-0601","Числовое преобразование требует число, символ или строку");
                call.builtinNumericCast=castTarget;
                expr.type=castTarget;
                return castTarget;
            }
            if(call.name.equals("проверить_не_пусто")) {
                if(call.arguments.size()!=1 || call.arguments.getFirst().name()!=null)
                    fail(call.token,"ИРК-ФУН-0006","проверить_не_пусто принимает ровно одно значение");
                Ast.Expr value=call.arguments.getFirst().value();
                Type input=expr(value);
                if(input==Type.NULL || input==Type.VOID || input==Type.FUNCTION || input==Type.NFUNCTION)
                    fail(call.token,"ИРК-ОБОБ-0001","Невозможно определить T для проверить_не_пусто");
                call.builtinCheckNotNull=true;
                expr.type=input.base();
                expr.className=value.className;
                expr.genericType=value.genericType;
                expr.platformNullable=false;
                return expr.type;
            }
            if(call.name.equals("прочитать_строку")) {
                if(!call.arguments.isEmpty())fail(call.token,"ИРК-ФУН-0006","прочитать_строку() не принимает аргументов");
                call.builtinReadLine=true;
                expr.type=Type.NSTRING;
                return expr.type;
            }
            List<Type> args = new ArrayList<>();
            java.util.Set<String> namedSeen = new java.util.HashSet<>();
            for (Ast.Argument argument : call.arguments) {
                if (argument.name() != null && !namedSeen.add(argument.name()))
                    fail(argument.token(), "ИРК-ФУН-0007", "Повторный именованный аргумент: " + argument.name());
                if (isFunctionalExpr(argument.value())) {
                    args.add(null);
                } else {
                    Type actual = expr(argument.value());
                    if (actual == Type.VOID) fail(argument.token(), "ИРК-ТИП-0601", "Аргумент не может иметь тип ничего");
                    args.add(actual);
                }
            }
            Symbol callee = lookupIfPresent(call.name);
            if(callee!=null) {
                for (int i = 0; i < call.arguments.size(); i++) {
                    if (isFunctionalExpr(call.arguments.get(i).value())) {
                        args.set(i, analyzeFunctional(call.arguments.get(i).value(), null));
                    }
                }
                String signature=callee.type==Type.FUNCTION?"java.util.function.IntUnaryOperator":callee.className;
                String expected=switch(signature==null?"":signature) {
                    case "java.lang.Runnable" -> "";
                    case "java.util.function.IntSupplier" -> "";
                    case "java.util.function.IntConsumer", "java.util.function.IntUnaryOperator" -> "I";
                    case "java.util.function.IntBinaryOperator" -> "II";
                    default -> null;
                };
                if(expected==null || call.arguments.size()!=expected.length() ||
                    call.arguments.stream().anyMatch(a->a.name()!=null) || args.stream().anyMatch(t->t!=Type.INT))
                    fail(call.token,"ИРК-ФУН-0006","Некорректный вызов значения функции: "+call.name);
                call.callee=callee;
                expr.type=signature.equals("java.lang.Runnable")||signature.equals("java.util.function.IntConsumer")?Type.VOID:Type.INT;
                return expr.type;
            }
            List<FunctionSymbol> sameName = functions.get(call.name);
            if(sameName!=null) sameName=sameName.stream().filter(f -> f.syntax.module.equals(moduleNow()) ||
                importsNow().contains(f.syntax.module+"."+f.syntax.name) ||
                importsNow().contains(f.syntax.module+".*")).toList();
            if (sameName == null || sameName.isEmpty()) fail(call.token, "ИРК-ИМЯ-0001", "Неизвестная или не подключённая функция: " + call.name);
            FunctionSymbol selected = null;
            int[] selectedMap = null;
            int bestConversions = Integer.MAX_VALUE;
            int bestDefaults = Integer.MAX_VALUE;
            boolean ambiguous = false;
            java.util.Map<String,String> selectedBindings=java.util.Map.of();
            for (FunctionSymbol candidate : sameName) {
                java.util.Map<String,String> bindings=new java.util.LinkedHashMap<>();
                int n = candidate.parameters.size();
                if (args.size() > n) continue;
                int[] mapping = new int[args.size()];
                boolean[] used = new boolean[n];
                int position = 0, conversions = 0;
                boolean valid = true;
                for (int i = 0; i < args.size(); i++) {
                    Ast.Argument argument = call.arguments.get(i);
                    int idx;
                    if (argument.name() == null) idx = position++;
                    else {
                        idx = -1;
                        for (int j = 0; j < n; j++) if (candidate.syntax.parameters.get(j).name.equals(argument.name())) { idx = j; break; }
                    }
                    if(idx<0 || idx>=n || used[idx]) { valid=false;break; }
                    String formal=parameterName(candidate.syntax.parameters.get(idx));
                    if (argument.value() instanceof Ast.Lambda lam) {
                        String expectedName = substitute(formal, bindings);
                        LambdaTarget lt = resolveLambdaTargetFromName(expectedName, call.token);
                        if (lt == null || lt.paramTypes().size() != lam.parameters.size()) { valid = false; break; }
                        used[idx] = true;
                        mapping[i] = idx;
                        continue;
                    }
                    if (argument.value() instanceof Ast.MethodRef) {
                        String expectedName = substitute(formal, bindings);
                        LambdaTarget lt = resolveLambdaTargetFromName(expectedName, call.token);
                        if (lt == null) { valid = false; break; }
                        used[idx] = true;
                        mapping[i] = idx;
                        continue;
                    }
                    if(!candidate.syntax.typeParameters.isEmpty() &&
                        candidate.syntax.typeParameters.stream().anyMatch(t->formal.equals(t)||formal.startsWith(t+"?")||formal.contains("<"+t)||formal.contains(","+t)) &&
                        !inferBinding(formal,expressionTypeName(call.arguments.get(i).value()),bindings,
                            new java.util.LinkedHashSet<>(candidate.syntax.typeParameters))) {valid=false;break;}
                    String expectedName=substitute(formal,bindings);
                    Type expected=typeOf(expectedName,call.token);
                    if (!assignable(args.get(i),expected)
                        || (expected.base()==Type.OBJECT && !classesCompatible(call.arguments.get(i).value().className,canonicalClass(expectedName,call.token)))
                        || !genericAssignable(call.arguments.get(i).value(),typeSignature(expectedName),call.token)) {
                        valid = false;
                        break;
                    }
                    if (args.get(i) != candidate.parameters.get(idx)) conversions++;
                    used[idx] = true;
                    mapping[i] = idx;
                }
                if (!valid) continue;
                int defaults = 0;
                for (int i = 0; i < n; i++) {
                    if (!used[i]) {
                        if (candidate.syntax.parameters.get(i).defaultValue == null) { valid = false; break; }
                        defaults++;
                    }
                }
                if (!valid) continue;
                if (conversions < bestConversions || conversions == bestConversions && defaults < bestDefaults) {
                    selected = candidate;
                    selectedMap = mapping;
                    selectedBindings=java.util.Map.copyOf(bindings);
                    bestConversions = conversions;
                    bestDefaults = defaults;
                    ambiguous = false;
                } else if (conversions == bestConversions && defaults == bestDefaults) ambiguous = true;
            }
            if (ambiguous) fail(call.token, "ИРК-ФУН-0005", "Неоднозначная перегрузка функции: " + call.name);
            if (selected == null) fail(call.token, "ИРК-ФУН-0006", "Нет подходящей сигнатуры функции: " + call.name);
            for (int i = 0; i < call.arguments.size(); i++) {
                checkPlatform(call.arguments.get(i).value(), typeOf(substitute(parameterName(selected.syntax.parameters.get(selectedMap[i])), selectedBindings), call.token));
                if (isFunctionalExpr(call.arguments.get(i).value())) {
                    String expectedName = substitute(parameterName(selected.syntax.parameters.get(selectedMap[i])), selectedBindings);
                    analyzeFunctional(call.arguments.get(i).value(), resolveLambdaTargetFromName(expectedName, call.arguments.get(i).token()));
                }
            }
            if (selected.returnType == null) ensureAnalyzed(selected);
            if(!satisfiesBounds(selected.syntax.typeParameters,selected.syntax.typeBounds,selectedBindings,call.token))
                fail(call.token,"ИРК-ОБОБ-0004","Аргументы не удовлетворяют ограничениям функции: "+call.name);
            call.target = selected;
            call.typeBindings=selectedBindings;
            List<Symbol> temps = new ArrayList<>();
            for (int i = 0; i < call.arguments.size(); i++) {
                Type expected = selected.parameters.get(selectedMap[i]);
                Symbol temp = new Symbol("$arg" + nextSlot, expected, false, nextSlot);
                nextSlot += expected.slots;
                symbols.add(temp);
                temps.add(temp);
            }
            call.invocation = new irkut.ir.InvocationPlan(selected, call.arguments, selectedMap, temps);
            if(!selected.syntax.typeParameters.isEmpty() && selectedBindings.size()!=selected.syntax.typeParameters.size())
                fail(call.token,"ИРК-ОБОБ-0001","Не удалось вывести все параметры типа функции: "+call.name);
            String resolvedReturn=substitute(returnName(selected),selectedBindings);
            expr.type=resolvedReturn==null?selected.returnType:typeOf(resolvedReturn,call.token);
            expr.className=expr.type.base()==Type.OBJECT?(resolvedReturn==null?selected.returnClass:canonicalClass(resolvedReturn,call.token)):null;
            expr.genericType=resolvedReturn==null?selected.genericReturn:typeSignature(resolvedReturn);
            return expr.type;
        }
        if (expr instanceof Ast.Literal literal) {
            Type type;
            if (literal.value == null) type = Type.NULL;
            else if (literal.value instanceof Boolean) type = Type.BOOL;
            else if (literal.value instanceof Character) type = Type.CHAR;
            else if (literal.value instanceof String) type = Type.STRING;
            else if (literal.value instanceof Float value) {
                if (!Float.isFinite(value)) fail(expr.token, "ИРК-ТИП-0601", "Числовой литерал за пределами дробное32");
                type = Type.FLOAT;
            } else if (literal.value instanceof Double value) {
                if (!Double.isFinite(value)) fail(expr.token, "ИРК-ТИП-0601", "Числовой литерал за пределами дробное64");
                type = Type.DOUBLE;
            } else {
                BigInteger number = (BigInteger) literal.value;
                if (number.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) <= 0) type = Type.INT;
                else if (number.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) <= 0) type = Type.LONG;
                else throw new DiagnosticException("ИРК-ТИП-0601", sourceNow(), expr.token.startByte(), expr.token.endByte(), expr.token.line(), expr.token.column(), expr.token.endLine(), expr.token.endColumn(), "Числовой литерал слишком велик");
            }
            expr.type = type;
            return type;
        }
        if (expr instanceof Ast.Name name) {
            if(name.staticClass!=null) fail(name.token,"ИРК-ТИП-0601","Имя класса не является значением: "+name.name);
            if(name.name.equals("родитель") && currentClass!=null &&
                (currentClass.parent!=null || currentClass.externalParent!=null)) {
                expr.type=Type.OBJECT;expr.className=currentClass.parent!=null?currentClass.parent.syntax.name:
                    currentClass.externalParent.getName();return expr.type;
            }
            name.symbol = lookupIfPresent(name.name);
            if (name.symbol != null) {
                expr.type = name.symbol.type; expr.className=name.symbol.className;expr.genericType=name.symbol.genericType; return expr.type;
            }
            if (currentClass!=null && resolveField(currentClass,name.name)!=null) {
                name.field=resolveField(currentClass,name.name);
                if(currentFunction!=null && currentFunction.staticMember && !name.field.staticMember)
                    fail(name.token,"ИРК-ДОСТ-0002","Поле экземпляра требует объект: "+name.name);
                checkStaticInitializationOrder(name.field,name.token);
                if(name.field.syntax.moduleInternal && !classes.get(name.field.ownerClass).syntax.module.equals(moduleNow()))
                    fail(name.token,"ИРК-ДОСТ-0002","Внутреннее поле недоступно: "+name.name);
                if(!canAccess(name.field.ownerClass,name.field.publicAccess,name.field.protectedAccess,null))
                    fail(name.token,"ИРК-ДОСТ-0001","Поле родителя приватное: "+name.name);
                expr.type=name.field.type; expr.className=name.field.className;expr.genericType=name.field.genericType; return expr.type;
            }
            JavaInterop.JavaType external=javaClass(name.name,name.token);
            if(external!=null) {
                fail(name.token,"ИРК-ТИП-0601","Имя Java-класса не является значением: "+name.name);
            }
            fail(name.token,"ИРК-ИМЯ-0001","Неизвестное имя: "+name.name);
            return Type.VOID;
        }
        if (expr instanceof Ast.Unary unary) {
            if (unary.operator.equals("-") && unary.value instanceof Ast.Literal lit && lit.value instanceof BigInteger value) {
                if (value.equals(BigInteger.valueOf(Integer.MAX_VALUE).add(BigInteger.ONE))) {
                    expr.type = Type.INT;
                    return Type.INT;
                }
                if (value.equals(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE))) {
                    expr.type = Type.LONG;
                    return Type.LONG;
                }
            }
            Type operand = expr(unary.value);
            if (unary.operator.equals("не") || unary.operator.equals("!")) {
                if (operand != Type.BOOL) fail(unary.token, "ИРК-ТИП-0601", "Логическое НЕ требует логическое");
                expr.type = Type.BOOL;
            } else if (unary.operator.equals("~")) {
                if (!operand.integral()) fail(unary.token, "ИРК-ТИП-0601", "Побитовое НЕ (~) требует целое число");
                expr.type = operand == Type.LONG ? Type.LONG : Type.INT;
            } else {
                if (!operand.numeric() && operand != Type.CHAR) fail(unary.token, "ИРК-ТИП-0601", "Унарный оператор требует число");
                expr.type = (operand == Type.BYTE || operand == Type.SHORT || operand == Type.CHAR) ? Type.INT : operand;
            }
            return expr.type;
        }
        Ast.Binary binary = (Ast.Binary) expr;
        Type left = expr(binary.left), right = expr(binary.right);
        if (left == Type.VOID || right == Type.VOID)
            fail(binary.token, "ИРК-ТИП-0601", "Значение типа ничего нельзя использовать в выражении");
        String op = binary.operator;
        if (left == Type.OBJECT && binary.left.className != null &&
                java.util.Set.of("иркут.математика.Вектор2", "иркут.математика.Вектор3", "иркут.математика.Вектор4",
                        "иркут.математика.Вектор", "иркут.математика.Кватернион", "иркут.математика.Тензор",
                        "иркут.математика.Матрица2", "иркут.математика.Матрица3", "иркут.математика.Матрица4", "иркут.математика.Матрица",
                        "иркут.математика.Дробь", "иркут.математика.Комплексное", "иркут.математика.АвтоДифф", "иркут.математика.Полином", "иркут.физика.Величина").contains(binary.left.className)
                && java.util.Set.of("+", "-", "*", "/").contains(op) && !(op.equals("+") && right == Type.STRING)) {
            String method = switch (op) { case "+" -> "сложить"; case "-" -> "вычесть"; case "*" -> "умножить"; default -> "разделить"; };
            var owner = interop.load(binary.left.className);
            var resolved = resolveJava(binary.token, () -> interop.method(owner, method, false,
                    java.util.List.of(right), java.util.Collections.singletonList(binary.right.className), java.util.List.of(argHint(binary.right))));
            if (resolved == null || !resolved.supportedArguments() || !JavaInterop.supported(resolved.result()))
                fail(binary.token,"ИРК-ТИП-0601","Оператор "+op+" недоступен для "+binary.left.className+" и данного правого операнда");
            if(right==Type.NULL || right.nullable())fail(binary.token,"ИРК-NULL-0003","Оператор требует непустой операнд");
            checkPlatform(binary.left,left);
            applyJavaLiteralNarrowing(binary.right,resolved.argumentType(0),binary.right.token);
            checkPlatform(binary.right,binary.right.type);
            var call = new Ast.MethodCall(binary.token,binary.left,method,java.util.List.of(new Ast.Argument(binary.right.token,null,binary.right)));
            call.javaMethod=resolved;
            call.type=JavaInterop.type(resolved.result());
            call.className=call.type.base()==Type.OBJECT?resolved.result().getName():null;
            call.platformNullable=!resolved.result().isPrimitive() && interop.returnNullness(resolved)!=JavaInterop.Nullness.NONNULL;
            binary.libraryOperator=call;
            if("иркут.физика.Величина".equals(binary.left.className) &&
                    (op.equals("+")||op.equals("-")) && ScienceDimensions.incompatible(binary.left,binary.right))
                fail(binary.token,"ИРК-ФИЗ-0001","Несовместимые физические размерности");
            expr.type=call.type;expr.className=call.className;expr.platformNullable=call.platformNullable;
            return expr.type;
        }
        if(op.equals("??")) {
            if(!left.nullable() && left!=Type.NULL)
                fail(binary.token,"ИРК-NULL-0002","Слева от ?? ожидается nullable-значение");
            if(left==Type.NULL) {
                if(right==Type.NULL) fail(binary.token,"ИРК-ТИП-0601","Невозможно вывести тип выражения пусто ?? пусто");
                expr.type=right;expr.className=binary.right.className;expr.genericType=binary.right.genericType;return expr.type;
            }
            if(!assignable(right,left.base()) && !assignable(right,left))
                fail(binary.token,"ИРК-ТИП-0601","Правая часть ?? несовместима с типом "+left.base());
            if(left.base()==Type.OBJECT && !classesCompatible(binary.right.className,binary.left.className))
                fail(binary.token,"ИРК-ТИП-0601","Разные классы в выражении ??");
            if(right!=Type.NULL && !genericAssignable(binary.right,binary.left.genericType,binary.token))
                fail(binary.token,"ИРК-ОБОБ-0001","Несовместимые параметры коллекций в ??");
            expr.type=(right.nullable()||right==Type.NULL)?left:left.base();
            expr.className=binary.left.className;
            expr.genericType=binary.left.genericType;
            return expr.type;
        }
        if (List.of("и", "или", "&&", "||").contains(op)) {
            if (left != Type.BOOL || right != Type.BOOL) fail(binary.token, "ИРК-ТИП-0601", "Логический оператор требует логические значения");
            expr.type = Type.BOOL;
        } else if (List.of("===", "!==").contains(op)) {
            if(!(left.reference() && right.reference()))
                fail(binary.token,"ИРК-ТИП-0601","Тождественность ссылок требует ссылочные типы");
            expr.type=Type.BOOL;
        } else if (List.of("==", "!=").contains(op)) {
            if (left == Type.FUNCTION || right == Type.FUNCTION)
                fail(binary.token, "ИРК-РЕАЛ-0001", "Сравнение значений функций пока не реализовано");
            if (left != right && !((left.numeric() || left == Type.CHAR) && (right.numeric() || right == Type.CHAR) && commonNumber(left, right) != null)
                && !(left.reference() && right.reference() && (left==Type.NULL || right==Type.NULL ||
                     left.base()==right.base() || left.base()==Type.OBJECT || right.base()==Type.OBJECT))) {
                fail(binary.token, "ИРК-ТИП-0601", "Несовместимые типы сравнения");
            }
            expr.type = Type.BOOL;
        } else if (List.of("<", "<=", ">", ">=").contains(op)) {
            if (commonNumber(left, right) == null) fail(binary.token, "ИРК-ТИП-0601", "Сравнение порядка требует совместимые числа");
            expr.type = Type.BOOL;
        } else if (op.equals("+") && (left == Type.STRING || right == Type.STRING)) {
            expr.type = Type.STRING;
        } else if (List.of("|", "&", "^").contains(op)) {
            if (left == Type.BOOL && right == Type.BOOL) {
                expr.type = Type.BOOL;
            } else {
                if (!left.integral() || !right.integral())
                    fail(binary.token, "ИРК-ТИП-0601", "Побитовый оператор требует целые числа");
                expr.type = (left == Type.LONG || right == Type.LONG) ? Type.LONG : Type.INT;
            }
        } else if (List.of("<<", ">>", ">>>").contains(op)) {
            if (!left.integral() || !right.integral())
                fail(binary.token, "ИРК-ТИП-0601", "Оператор сдвига требует целые числа");
            expr.type = left == Type.LONG ? Type.LONG : Type.INT;
        } else if (op.equals("**")) {
            if (!(left.numeric() || left == Type.CHAR) || !(right.numeric() || right == Type.CHAR))
                fail(binary.token,"ИРК-ТИП-0601","Возведение в степень требует числовые операнды");
            expr.type=Type.DOUBLE;
        } else if (op.equals("/")) {
            Type common=commonNumber(left,right);
            if(common==null) fail(binary.token,"ИРК-ТИП-0601","Дробное деление требует совместимые числа");
            expr.type=common==Type.FLOAT?Type.FLOAT:Type.DOUBLE;
        } else if (List.of("+", "-", "*", "//", "%").contains(op)) {
            Type common = commonNumber(left, right);
            if (common == null || (List.of("//", "%").contains(op) && (common == Type.DOUBLE || common == Type.FLOAT))) {
                fail(binary.token, "ИРК-ТИП-0601", "Несовместимые числовые операнды");
            }
            expr.type = common;
        } else fail(binary.token, "ИРК-СИН-0001", "Оператор ещё не поддерживается: " + op);
        return expr.type;
    }

    public static Type commonNumber(Type a, Type b) {
        if ((!a.numeric() && a != Type.CHAR) || (!b.numeric() && b != Type.CHAR)) return null;
        Type pa = (a == Type.BYTE || a == Type.SHORT || a == Type.CHAR) ? Type.INT : a;
        Type pb = (b == Type.BYTE || b == Type.SHORT || b == Type.CHAR) ? Type.INT : b;
        if (pa == pb) return pa;
        if (pa == Type.INT && pb == Type.LONG || pa == Type.LONG && pb == Type.INT) return Type.LONG;
        if (pa == Type.INT && pb == Type.FLOAT || pa == Type.FLOAT && pb == Type.INT) return Type.FLOAT;
        if (pa == Type.INT && pb == Type.DOUBLE || pa == Type.DOUBLE && pb == Type.INT) return Type.DOUBLE;
        if (pa == Type.FLOAT && pb == Type.DOUBLE || pa == Type.DOUBLE && pb == Type.FLOAT) return Type.DOUBLE;
        return null;
    }

    public static boolean assignable(Type source, Type target) {
        if (source == target) return true;
        if (target.nullable()) return source == Type.NULL || assignable(source, target.base());
        return switch (source) {
            case BYTE -> target == Type.SHORT || target == Type.INT || target == Type.LONG || target == Type.FLOAT || target == Type.DOUBLE;
            case SHORT -> target == Type.INT || target == Type.LONG || target == Type.FLOAT || target == Type.DOUBLE;
            case CHAR -> target == Type.INT || target == Type.LONG || target == Type.FLOAT || target == Type.DOUBLE;
            case INT -> target == Type.LONG || target == Type.FLOAT || target == Type.DOUBLE;
            case FLOAT -> target == Type.DOUBLE;
            default -> false;
        };
    }

    private static String inferredType(Ast.Expr value) {
        if(value.genericType!=null)return value.genericType;
        String result=switch(value.type.base()) {
            case BYTE->"байт";
            case SHORT->"целое16";
            case CHAR->"символ";
            case INT->"целое32";
            case LONG->"целое64";
            case DOUBLE->"дробное64";
            case FLOAT->"дробное32";
            case BOOL->"логическое";
            case STRING->"строка";
            case OBJECT->value.className;
            default->null;
        };
        return result==null?null:result+(value.type.nullable()?"?":"");
    }
    private Type analyzeList(Ast.ListLiteral list) {
        if(list.expectedType!=null) {
            GenericTypes.Reference expected=GenericTypes.parse(list.expectedType);
            if(!expected.collection() || !(expected.shortName().equals("Список") || expected.shortName().equals("Массив")) || expected.args().size()!=1)
                fail(list.token,"ИРК-ОБОБ-0003","Литерал [] требует Список<T> или Массив<T>");
        }
        String element=list.expectedType==null?null:GenericTypes.parse(list.expectedType).args().get(0).canonical();
        for(Ast.Expr item:list.items) {
            if(item instanceof Ast.ListLiteral nested && element!=null)nested.expectedType=element;
            Type actual=expr(item);
            if(actual==Type.VOID)fail(item.token,"ИРК-ОБОБ-0003","Нельзя поместить ничего в список");
            if(element==null) {
                element=inferredType(item);
                if(element==null)fail(item.token,"ИРК-ОБОБ-0003","Невозможно вывести тип элемента списка");
            }
            Type target=typeOf(element,item.token);
            actual=contextualFloatLiteral(item,actual,target,item.token);
            checkPlatform(item, target);
            if(!assignable(actual,target) || !classesCompatible(item.className,target.base()==Type.OBJECT?canonicalClass(element,item.token):null)
                    || !genericAssignable(item,GenericTypes.collectionSignature(element),item.token))
                fail(item.token,"ИРК-ОБОБ-0001","Несовместимые элементы в литерале списка; требуется "+element);
        }
        if(element==null)fail(list.token,"ИРК-ОБОБ-0003","Пустой [] требует объявленного типа Список<T>");
        String collectionKind=list.expectedType==null?"Список":GenericTypes.parse(list.expectedType).shortName();
        list.genericType=collectionKind+"<"+element+">";
        if(javaClass("иркут.коллекции."+collectionKind,list.token)==null)
            fail(list.token,"ИРК-JVM-0002","Отсутствует стандартная библиотека коллекций");
        list.className="иркут.коллекции."+collectionKind;
        list.type=Type.OBJECT;
        return list.type;
    }
    private record CollectionResult(Type type,String className,String genericType) {}
    private Type elementType(GenericTypes.Reference ref,Token token) {return typeOf(ref.canonical(),token);}
    private String elementClass(GenericTypes.Reference ref,Token token) {
        return elementType(ref,token).base()==Type.OBJECT ? canonicalClass(ref.name(),token):null;
    }
    private CollectionResult collectionCall(Ast.MethodCall call,String signature) {
        GenericTypes.Reference ref=GenericTypes.parse(signature);
        String kind=ref.shortName();
        List<GenericTypes.Reference> expected=new ArrayList<>();
        GenericTypes.Reference result=null;
        boolean optional=false;
        Type fixed=null;
        GenericTypes.Reference integer=new GenericTypes.Reference("целое32",List.of(),false);
        switch(kind+"."+call.name) {
            case "Список.добавить" -> {expected.add(ref.args().get(0));fixed=Type.VOID;}
            case "Список.содержит" -> {expected.add(ref.args().get(0));fixed=Type.BOOL;}
            case "Список.установить", "Массив.установить" -> {expected.add(integer);expected.add(ref.args().get(0));fixed=Type.VOID;}
            case "Список.получить", "Список.удалить", "Список.удалить_по_индексу", "Массив.получить" -> {expected.add(integer);result=ref.args().get(0);}
            case "Словарь.положить", "Словарь.установить" -> {expected.add(ref.args().get(0));expected.add(ref.args().get(1));fixed=Type.VOID;}
            case "Словарь.получить" -> {expected.add(ref.args().get(0));result=ref.args().get(1);}
            case "Словарь.найти", "Словарь.удалить" -> {expected.add(ref.args().get(0));result=ref.args().get(1);optional=true;}
            case "Словарь.содержит_ключ" -> {expected.add(ref.args().get(0));fixed=Type.BOOL;}
            case "Множество.добавить", "Множество.содержит", "Множество.удалить" -> {expected.add(ref.args().get(0));fixed=Type.BOOL;}
            case "Список.размер", "Словарь.размер", "Множество.размер", "Массив.размер" -> fixed=Type.INT;
            case "Список.пустой", "Словарь.пустой", "Множество.пустое" -> fixed=Type.BOOL;
            case "Список.очистить", "Словарь.очистить", "Множество.очистить" -> fixed=Type.VOID;
            default -> {return null;}
        }
        if(call.arguments.size()!=expected.size())fail(call.token,"ИРК-ОБОБ-0002","Неверное число аргументов коллекции: "+call.name);
        for(int i=0;i<expected.size();i++) {
            Ast.Argument passed=call.arguments.get(i);
            if(passed.name()!=null) fail(passed.token(),"ИРК-ОБОБ-0002","Именованные параметры коллекций не поддерживаются");
            Ast.Expr actual=passed.value();
            GenericTypes.Reference wanted=expected.get(i);
            Type target=elementType(wanted,call.token);
            contextualFloatLiteral(actual,actual.type,target,passed.token());
            checkPlatform(actual, target);
            if(!assignable(actual.type,target) || !classesCompatible(actual.className,elementClass(wanted,call.token))
                    || !genericAssignable(actual,typeSignature(wanted.canonical()),actual.token))
                fail(passed.token(),"ИРК-ОБОБ-0001","Аргумент "+(i+1)+" требует "+wanted.canonical());
        }
        if(result==null)return new CollectionResult(fixed,null,null);
        Type value=elementType(result,call.token);
        if(optional)value=value.asNullable();
        return new CollectionResult(value,elementClass(result,call.token),typeSignature(result.canonical()));
    }
    private boolean referencesTypeVar(String formal,java.util.Set<String> variables) {
        GenericTypes.Reference type=GenericTypes.parse(formal);
        if(variables.contains(type.name()))return true;
        for(GenericTypes.Reference part:type.args())if(referencesTypeVar(part.canonical(),variables))return true;
        return false;
    }
    // Bind variables only in the declaration that owns the member. A type variable
    // named T in an unrelated ancestor (or in a method) is a different symbol.
    private Map<String,String> javaMemberBindings(JavaInterop.JavaType receiver, Ast.Expr expression,
                                                  String owner, Token token) {
        List<JavaTypeView> views = new ArrayList<>();
        ClassSymbol own = expression.className == null ? null : ownClassSilent(expression.className);
        if (own != null) collectOwnJavaViews(own, classBindings(expression.genericType, own, token),
            views, new HashSet<>(), new HashSet<>());
        else collectJavaViews(receiver, javaArguments(expression.genericType, Map.of(), token), views, new HashSet<>());
        return views.stream().filter(v -> v.owner().internalName().equals(owner))
            .findFirst().map(v -> new LinkedHashMap<>(v.bindings())).orElseGet(LinkedHashMap::new);
    }

    private String resolvedJavaGeneric(JavaInterop.GenericSig generic, Map<String,String> bindings) {
        if (generic instanceof JavaInterop.TypeVarSig || generic instanceof JavaInterop.ClassSig cs && !cs.typeArgs().isEmpty())
            return javaGenericReference(generic, bindings);
        return null;
    }

    private record JavaCallGenerics(Map<String,String> classBindings, Map<String,String> resultBindings,
                                    Map<String,List<java.lang.classfile.Signature.RefTypeSig>> bounds) {}

    private JavaCallGenerics javaCallGenerics(Ast.MethodCall call, JavaInterop.JavaType receiver) {
        Map<String,String> scoped = call.javaMethod.isStatic() ? new LinkedHashMap<>() :
            javaMemberBindings(receiver, call.object, call.javaMethod.owner(), call.token);
        Map<String,List<java.lang.classfile.Signature.RefTypeSig>> bounds = new LinkedHashMap<>();
        var signature = interop.genericMethodSignature(call.javaMethod);
        if (signature != null) for (var parameter : signature.typeParameters()) {
            scoped.remove(parameter.identifier()); // method variables shadow class variables
            List<java.lang.classfile.Signature.RefTypeSig> constraints = new ArrayList<>();
            parameter.classBound().ifPresent(constraints::add);
            constraints.addAll(parameter.interfaceBounds());
            bounds.put(parameter.identifier(), constraints);
        }
        Map<String,String> inferred = new LinkedHashMap<>(scoped);
        Set<String> conflicting = new HashSet<>();
        Set<String> unbounded=new HashSet<>();
        for(var entry:bounds.entrySet()) if(entry.getValue().stream().allMatch(b->
            "java.lang.Object".equals(javaGenericReference(interop.fromClassfileSig(b),Map.of())))) unbounded.add(entry.getKey());
        for (int i=0; i<call.arguments.size(); i++) {
            var formal=call.javaMethod.genericArgumentType(call.binaryMethodPlan==null?i:call.binaryMethodPlan.parameterForArgument(i));
            Ast.Expr argument=call.arguments.get(i).value();
            if(isFunctionalExpr(argument) || argument.type==Type.NULL) continue;
            String actual=inferredType(argument);
            if(actual!=null) inferJavaTypeVariables(formal,GenericTypes.parse(actual),formal instanceof JavaInterop.TypeVarSig?bounds.keySet():unbounded,inferred,conflicting);
        }
        // A disagreement does not justify choosing one arbitrary argument type.
        for (String name : conflicting) inferred.remove(name);
        return new JavaCallGenerics(scoped, inferred, bounds);
    }

    private void inferJavaTypeVariables(JavaInterop.GenericSig formal,GenericTypes.Reference actual,
            Set<String> variables,Map<String,String> inferred,Set<String> conflicting) {
        if(formal instanceof JavaInterop.TypeVarSig var && variables.contains(var.name())) {
            String value=actual.canonical();
            String previous=inferred.putIfAbsent(var.name(),value);
            if(previous!=null && !previous.equals(value)) conflicting.add(var.name());
        } else if(formal instanceof JavaInterop.ClassSig cls && !cls.typeArgs().isEmpty()
                && cls.typeArgs().size()==actual.args().size()) {
            var raw=genericJavaClass(actual.name());
            if(raw==null || !raw.getName().equals(cls.rawBinaryName())) return;
            for(int i=0;i<cls.typeArgs().size();i++)
                inferJavaTypeVariables(cls.typeArgs().get(i),actual.args().get(i),variables,inferred,conflicting);
        }
    }

    // Erased reference slots receive boxed values. Numeric widening would box
    // the original primitive (Integer instead of Long), violating the signature.
    private static boolean javaGenericValueAssignable(Type actual, Type expected) {
        if (actual == Type.NULL) return true;
        if (expected.base().numeric() || expected.base()==Type.CHAR || expected.base()==Type.BOOL)
            return actual.base()==expected.base() && (!actual.nullable() || expected.nullable());
        return assignable(actual, expected);
    }

    private void checkJavaGenericBound(Ast.Expr argument, String expected, Token token) {
        if (expected == null || argument.type == Type.NULL) return;
        String actual = inferredType(argument);
        if (actual == null) return;
        JavaInterop.JavaType upper = genericJavaClass(GenericTypes.raw(expected));
        JavaInterop.JavaType given = genericJavaClass(GenericTypes.raw(actual));
        if (upper != null && (given != null ? !interop.isAssignable(upper, given) :
                !classesCompatible(argument.className, upper.getName())))
            fail(token,"ИРК-ОБОБ-0001","Java generic-параметр требует ограничение "+expected);
        if (typeSignature(expected) != null) {
            JavaInterop.GenericSig required = irkutArgToGenericSig(GenericTypes.parse(expected), token);
            boolean matches = given != null ? matchesJavaGeneric(GenericTypes.parse(actual), required)
                : genericAssignable(argument,typeSignature(expected),token);
            if (!matches) fail(token,"ИРК-ОБОБ-0001","Java generic-параметр требует "+expected);
        }
    }

    private String javaGenericReference(JavaInterop.GenericSig type, java.util.Map<String, String> bindings) {
        if (type instanceof JavaInterop.TypeVarSig variable) return bindings.get(variable.name());
        if (type instanceof JavaInterop.BaseSig bs) {
            return switch (bs.primitive().getName()) {
                case "byte" -> "байт";
                case "short" -> "целое16";
                case "char" -> "символ";
                case "int" -> "целое32";
                case "long" -> "целое64";
                case "float" -> "дробное32";
                case "double" -> "дробное64";
                case "boolean" -> "логическое";
                default -> null;
            };
        }
        if (type instanceof JavaInterop.ClassSig cs) {
            if (cs.typeArgs().isEmpty()) {
                return "java.lang.String".equals(cs.rawBinaryName()) ? "строка" : cs.rawBinaryName();
            }
            java.util.List<String> args = new java.util.ArrayList<>();
            for (JavaInterop.GenericSig arg : cs.typeArgs()) {
                String resolved = javaGenericReference(arg, bindings);
                if (resolved == null) return null;
                args.add(resolved);
            }
            return cs.rawBinaryName() + "<" + String.join(",", args) + ">";
        }
        return null;
    }

    private String javaViewReference(JavaInterop.GenericSig type, java.util.Map<String, String> bindings) {
        if (type instanceof JavaInterop.TypeVarSig variable) return bindings.get(variable.name());
        if (type instanceof JavaInterop.ArraySig as) {
            String element=javaViewReference(as.component(),bindings); return element==null?null:element+"[]";
        }
        if (type instanceof JavaInterop.WildcardSig ws) {
            return null;
        }
        if (type instanceof JavaInterop.BaseSig bs) {
            return switch (bs.primitive().getName()) {
                case "byte" -> "байт";
                case "short" -> "целое16";
                case "char" -> "символ";
                case "int" -> "целое32";
                case "long" -> "целое64";
                case "float" -> "дробное32";
                case "double" -> "дробное64";
                case "boolean" -> "логическое";
                case "void" -> "ничего";
                default -> bs.primitive().getName();
            };
        }
        if (type instanceof JavaInterop.ClassSig cs) {
            if (cs.typeArgs().isEmpty()) {
                return "java.lang.String".equals(cs.rawBinaryName()) ? "строка" : cs.rawBinaryName();
            }
            java.util.List<String> args = new java.util.ArrayList<>();
            for (JavaInterop.GenericSig arg : cs.typeArgs()) {
                String resolved = javaViewReference(arg, bindings);
                if (resolved == null) return null;
                args.add(resolved);
            }
            return cs.rawBinaryName() + "<" + String.join(",", args) + ">";
        }
        return null;
    }

    private boolean javaParameterizedArgumentCompatible(Ast.Expr argument, JavaInterop.GenericSig required) {
        if (!(required instanceof JavaInterop.ClassSig cs) || cs.typeArgs().isEmpty() || argument.genericType == null) return true;
        GenericTypes.Reference actual;
        try { actual = GenericTypes.parse(argument.genericType); }
        catch (IllegalArgumentException error) { return false; }
        return matchesJavaGeneric(actual, required);
    }

    private JavaInterop.JavaType genericJavaClass(String name) {
        return switch (name) {
            case "строка" -> interop.load("java.lang.String");
            case "байт" -> interop.load("java.lang.Byte");
            case "целое16" -> interop.load("java.lang.Short");
            case "символ" -> interop.load("java.lang.Character");
            case "целое32" -> interop.load("java.lang.Integer");
            case "целое64" -> interop.load("java.lang.Long");
            case "дробное32" -> interop.load("java.lang.Float");
            case "дробное64" -> interop.load("java.lang.Double");
            case "логическое" -> interop.load("java.lang.Boolean");
            default -> {
                JavaInterop.JavaType direct = interop.load(name);
                if (direct != null) yield direct;
                try { yield interop.resolve(name, importsNow()); }
                catch (IllegalArgumentException ignored) { yield null; }
            }
        };
    }

    private boolean matchesJavaGeneric(GenericTypes.Reference actual, JavaInterop.GenericSig required) {
        if (required instanceof JavaInterop.WildcardSig wildcard) {
            JavaInterop.JavaType given = genericJavaClass(actual.name());
            if (given == null) {
                ClassSymbol own = ownClassSilent(actual.name());
                if (own != null) {
                    if (wildcard.kind() == JavaInterop.WildcardSig.WildcardKind.EXTENDS) {
                        if (wildcard.bound() instanceof JavaInterop.ClassSig bcs) {
                            if (!"java.lang.Object".equals(bcs.rawBinaryName()) && !isSubclass(own, bcs.rawBinaryName(), new java.util.HashSet<>())) return false;
                            if (!bcs.typeArgs().isEmpty()) return false;
                        }
                    }
                    return wildcard.kind() != JavaInterop.WildcardSig.WildcardKind.SUPER;
                }
                if (actual.name().startsWith("[")) {
                    return wildcard.kind() == JavaInterop.WildcardSig.WildcardKind.UNBOUNDED
                        || (wildcard.kind() == JavaInterop.WildcardSig.WildcardKind.EXTENDS
                            && wildcard.bound() instanceof JavaInterop.ClassSig bcs
                            && "java.lang.Object".equals(bcs.rawBinaryName()));
                }
                return false;
            }
            if (wildcard.kind() == JavaInterop.WildcardSig.WildcardKind.EXTENDS) {
                if (wildcard.bound() instanceof JavaInterop.ClassSig bcs) {
                    JavaInterop.JavaType expected = interop.load(bcs.rawBinaryName());
                    if (expected != null && !interop.isAssignable(expected, given)) return false;
                    if (!bcs.typeArgs().isEmpty() && !matchesJavaGeneric(actual, bcs)) return false;
                }
            } else if (wildcard.kind() == JavaInterop.WildcardSig.WildcardKind.SUPER) {
                if (wildcard.bound() instanceof JavaInterop.ClassSig bcs) {
                    JavaInterop.JavaType expected = interop.load(bcs.rawBinaryName());
                    if (expected != null && !interop.isAssignable(given, expected)) return false;
                    if (!bcs.typeArgs().isEmpty() && !matchesJavaGeneric(actual, bcs)) return false;
                }
            }
            return true;
        }
        if (required instanceof JavaInterop.TypeVarSig) {
            return true;
        }
        if (required instanceof JavaInterop.ClassSig cs) {
            JavaInterop.JavaType raw = interop.load(cs.rawBinaryName());
            if (raw == null) return false;
            JavaInterop.JavaType given = genericJavaClass(actual.name());
            if (given == null || !interop.isAssignable(raw, given)) return false;
            if (cs.typeArgs().isEmpty()) {
                return given.equals(raw) && actual.args().isEmpty();
            }
            if (!given.equals(raw)) {
                GenericTypes.Reference projected = projectJavaGeneric(actual, given, raw, new java.util.HashSet<>());
                if (projected == null) return false;
                actual = projected;
            }
            List<JavaInterop.GenericSig> expected = cs.typeArgs();
            if (expected.size() != actual.args().size()) return false;
            for (int i = 0; i < expected.size(); i++) {
                if (!matchesJavaGeneric(actual.args().get(i), expected.get(i))) return false;
            }
            return true;
        }
        return false;
    }

    private GenericTypes.Reference projectJavaGeneric(GenericTypes.Reference actual, JavaInterop.JavaType owner,
                                                       JavaInterop.JavaType requested, java.util.Set<String> visited) {
        if (owner.equals(requested)) return actual;
        if (!visited.add(owner.internalName()) || owner.model() == null) return null;
        var csig = JavaInterop.classSignatureOf(owner.model());
        if (csig == null) return null;
        java.util.Map<String, String> bindings = new java.util.LinkedHashMap<>();
        var ownerVars = csig.typeParameters();
        for (int i = 0; i < ownerVars.size() && i < actual.args().size(); i++) {
            bindings.put(ownerVars.get(i).identifier(), actual.args().get(i).canonical());
        }
        java.util.List<JavaInterop.GenericSig> parents = new java.util.ArrayList<>();
        parents.add(interop.fromClassfileSig(csig.superclassSignature()));
        for (var isig : csig.superinterfaceSignatures()) parents.add(interop.fromClassfileSig(isig));
        for (JavaInterop.GenericSig parent : parents) {
            if (!(parent instanceof JavaInterop.ClassSig cs)) continue;
            JavaInterop.JavaType raw = interop.load(cs.rawBinaryName());
            if (raw == null || !interop.isAssignable(requested, raw)) continue;
            java.util.List<GenericTypes.Reference> projectedArgs = new java.util.ArrayList<>();
            boolean complete = true;
            for (JavaInterop.GenericSig argument : cs.typeArgs()) {
                String resolved = javaGenericReference(argument, bindings);
                if (resolved == null) { complete = false; break; }
                try { projectedArgs.add(GenericTypes.parse(resolved)); }
                catch (IllegalArgumentException exception) { complete = false; break; }
            }
            if (!complete) continue;
            GenericTypes.Reference ancestor = new GenericTypes.Reference(raw.getName(), projectedArgs, false);
            GenericTypes.Reference projected = projectJavaGeneric(ancestor, raw, requested, visited);
            if (projected != null) return projected;
        }
        return null;
    }

    private boolean inferBinding(String formal,String actual, java.util.Map<String,String> bindings,
                                 java.util.Set<String> params) {
        if(actual==null)return false;
        GenericTypes.Reference left=GenericTypes.parse(formal),right=GenericTypes.parse(actual);
        if(params.contains(left.name()) && left.args().isEmpty()) {
            String candidate=right.canonical();
            if(left.nullable() && candidate.endsWith("?"))candidate=candidate.substring(0,candidate.length()-1);
            String previous=bindings.putIfAbsent(left.name(),candidate);
            return previous==null || previous.equals(candidate);
        }
        if(left.args().size()!=right.args().size())return false;
        if(!left.name().equals(right.name())) {
            ClassSymbol l=ownClassSilent(left.name()),r=ownClassSilent(right.name());
            if(l==null || l!=r) {
                var lj=interop.resolve(left.name(),importsNow());var rj=interop.resolve(right.name(),importsNow());
                if(lj==null || !lj.equals(rj))return false;
            }
        }
        for(int i=0;i<left.args().size();i++)
            if(!inferBinding(left.args().get(i).canonical(),right.args().get(i).canonical(),bindings,params))return false;
        return true;
    }
    private String expressionTypeName(Ast.Expr expression) {
        return expression.genericType==null?inferredType(expression):expression.genericType;
    }
    private boolean genericAssignable(Ast.Expr expression,String required,Token token) {
        if(required==null)return true;
        if(genericCompatible(expression.genericType,required))return true;
        if(expression.className==null)return false;
        ClassSymbol concrete=ownClassSilent(expression.className);
        GenericTypes.Reference expected;
        try {expected=GenericTypes.parse(required);}
        catch(IllegalArgumentException ignored){return false;}
        JavaInterop.JavaType javaTarget=genericJavaClass(expected.name());
        if(javaTarget!=null && !expected.args().isEmpty()) {
            List<JavaTypeView> views=new ArrayList<>();
            if(concrete!=null)collectOwnJavaViews(concrete,classBindings(expression.genericType,concrete,token),views,new HashSet<>(),new HashSet<>());
            else collectJavaViews(interop.load(expression.className),javaArguments(expression.genericType,Map.of(),token),views,new HashSet<>());
            if(javaTarget.model()==null)return false;
            var sig=JavaInterop.classSignatureOf(javaTarget.model());
            if(sig==null || sig.typeParameters().size()!=expected.args().size())return false;
            for(var view:views)if(view.owner().equals(javaTarget)) {
                boolean match=true;
                for(int i=0;i<expected.args().size();i++) {
                    String actual=view.bindings().get(sig.typeParameters().get(i).identifier());
                    if(actual==null || !sameGenericArgument(GenericTypes.parse(actual),expected.args().get(i))) {match=false;break;}
                }
                if(match)return true;
            }
            return false;
        }
        ClassSymbol declared=ownClassSilent(expected.name());
        if(concrete==null || declared==null || declared.syntax.typeParameters.size()!=expected.args().size())return false;
        java.util.Map<String,String> bindings=inheritedBindings(expression.genericType,concrete,declared,token);
        for(int i=0;i<expected.args().size();i++) {
            String variable=declared.syntax.typeParameters.get(i);
            if(!expected.args().get(i).canonical().equals(bindings.get(variable)))return false;
        }
        return true;
    }
    private boolean sameGenericArgument(GenericTypes.Reference a,GenericTypes.Reference b) {
        if(a.nullable()!=b.nullable() || a.args().size()!=b.args().size())return false;
        if(!a.name().equals(b.name())) {
            var left=genericJavaClass(a.name());var right=genericJavaClass(b.name());
            if(left==null || !left.equals(right))return false;
        }
        for(int i=0;i<a.args().size();i++)if(!sameGenericArgument(a.args().get(i),b.args().get(i)))return false;
        return true;
    }
    private static boolean genericCompatible(String actual,String required) {
        return required==null || actual!=null && actual.equals(required);
    }

    private Type typeOf(String text, Token token) {
        if(java.util.Set.of("()->ничего","()->целое32","(целое32)->ничего","(целое32,целое32)->целое32").contains(text))
            return Type.OBJECT;
        if(text.endsWith("[]") || text.endsWith("[]?")) {
            String element=text.endsWith("?")?text.substring(0,text.length()-3):text.substring(0,text.length()-2);
            Type base=typeOf(element,token);
            if(base==Type.VOID || base.nullable() && (base.base().numeric() || base.base()==Type.CHAR || base.base()==Type.BOOL))
                fail(token,"ИРК-ТИП-0601","Недопустимый тип элемента Java-массива: "+element);
            return text.endsWith("?")?Type.NOBJECT:Type.OBJECT;
        }
        GenericTypes.Reference generic;
        try { generic=GenericTypes.parse(text); }
        catch(IllegalArgumentException ex) { fail(token,"ИРК-ТИП-0601",ex.getMessage()); return Type.VOID; }
        if(generic.collection()) {
            int required=generic.shortName().equals("Словарь")?2:1;
            if(generic.args().size()!=required)
                fail(token,"ИРК-ТИП-0601","Ожидается "+required+" аргумент(а) типа для "+generic.shortName());
            if(javaClass(generic.name(),token)==null)
                fail(token,"ИРК-ИМЯ-0001","Подключите коллекцию через подключить иркут.коллекции.*");
            if(generic.shortName().equals("Словарь")) {
                String key=generic.args().getFirst().shortName();
                if(java.util.Set.of("Список","Словарь","Множество","Массив","дробное64","дробное32").contains(key))
                    fail(token,"ИРК-ОБОБ-0001","Недопустимый изменяемый или дробный тип ключа словаря: "+key);
            }
            for(GenericTypes.Reference arg:generic.args()) {
                Type element=typeOf(arg.canonical(),token);
                if(element==Type.VOID)fail(token,"ИРК-ТИП-0601","Элемент коллекции не может иметь тип ничего");
            }
            return generic.nullable()?Type.NOBJECT:Type.OBJECT;
        }
        ClassSymbol own=ownClass(generic.name(),token);
        if(own!=null) {
            if(generic.args().size()!=own.syntax.typeParameters.size())
                fail(token,own.syntax.typeParameters.isEmpty()?"ИРК-РЕАЛ-0001":"ИРК-ОБОБ-0001",
                    "Класс "+own.syntax.name+" ожидает "+own.syntax.typeParameters.size()+" параметров типа");
            java.util.Map<String,String> boundArguments=new java.util.LinkedHashMap<>();
            for(int i=0;i<generic.args().size();i++) {
                GenericTypes.Reference arg=generic.args().get(i);
                if(typeOf(arg.canonical(),token)==Type.VOID)fail(token,"ИРК-ОБОБ-0001","Тип ничего недопустим как аргумент обобщения");
                boundArguments.put(own.syntax.typeParameters.get(i),arg.canonical());
            }
            if(!satisfiesBounds(own.syntax.typeParameters,own.syntax.typeBounds,boundArguments,token))
                fail(token,"ИРК-ОБОБ-0004","Нарушено ограничение типа класса: "+text);
            return generic.nullable()?Type.NOBJECT:Type.OBJECT;
        }
        if(!generic.args().isEmpty()) {
            JavaInterop.JavaType external=javaClass(generic.name(),token);
            int externalTypeParamCount = (external != null && external.model() != null && JavaInterop.classSignatureOf(external.model()) != null) ? JavaInterop.classSignatureOf(external.model()).typeParameters().size() : 0;
            if(external==null || externalTypeParamCount!=generic.args().size())
                fail(token,"ИРК-ОБОБ-0001","Неподдерживаемый Java generic-тип или число параметров: "+text);
            for(GenericTypes.Reference arg:generic.args())if(typeOf(arg.canonical(),token)==Type.VOID)
                fail(token,"ИРК-ОБОБ-0001","Параметр Java generic не может иметь тип ничего");
            return generic.nullable()?Type.NOBJECT:Type.OBJECT;
        }
        if(text.endsWith("?")) {
            Type base=typeOf(text.substring(0,text.length()-1),token);
            if(base==Type.VOID || base==Type.NULL || base.nullable()) fail(token,"ИРК-ТИП-0601","Недопустимый nullable-тип: "+text);
            return base.asNullable();
        }
        if(typeVariable(text))return Type.OBJECT;
        return switch (text) {
            case "байт" -> Type.BYTE;
            case "целое16" -> Type.SHORT;
            case "символ" -> Type.CHAR;
            case "целое32" -> Type.INT;
            case "целое64" -> Type.LONG;
            case "дробное64" -> Type.DOUBLE;
            case "дробное32" -> Type.FLOAT;
            case "логическое" -> Type.BOOL;
            case "строка" -> Type.STRING;
            case "ничего" -> Type.VOID;
            case "(целое32)->целое32" -> Type.FUNCTION;
            case "()->ничего", "()->целое32", "(целое32)->ничего", "(целое32,целое32)->целое32" -> Type.OBJECT;
            default -> {
                if (ownClass(text,token)!=null || javaClass(text,token)!=null) yield Type.OBJECT;
                throw new DiagnosticException("ИРК-ТИП-0601", sourceNow(), token.startByte(), token.endByte(), token.line(), token.column(), token.endLine(), token.endColumn(), "Тип пока не реализован: " + text);
            }
        };
    }


    private void fail(Token token, String code, String message) {
        throw new DiagnosticException(code, sourceNow(), token.startByte(), token.endByte(), token.line(), token.column(), token.endLine(), token.endColumn(), message);
    }
}
