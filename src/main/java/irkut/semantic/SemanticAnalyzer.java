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

public final class SemanticAnalyzer {
    public enum Type {
        INT("I", 1), LONG("J", 2), FLOAT("F", 1), DOUBLE("D", 2), STRING("Ljava/lang/String;", 1), BOOL("Z", 1), FUNCTION("Ljava/util/function/IntUnaryOperator;", 1), OBJECT("Ljava/lang/Object;", 1), VOID("V", 0),
        NULL("Ljava/lang/Object;", 1), NINT("Ljava/lang/Integer;",1), NLONG("Ljava/lang/Long;",1), NFLOAT("Ljava/lang/Float;",1),
        NDOUBLE("Ljava/lang/Double;",1), NBOOL("Ljava/lang/Boolean;",1),
        NSTRING("Ljava/lang/String;",1), NOBJECT("Ljava/lang/Object;",1), NFUNCTION("Ljava/util/function/IntUnaryOperator;",1);
        public final String descriptor;
        public final int slots;
        Type(String descriptor, int slots) { this.descriptor = descriptor; this.slots = slots; }
        public boolean numeric() { return this == INT || this == LONG || this == FLOAT || this == DOUBLE; }
        public boolean nullable() { return this==NINT||this==NLONG||this==NFLOAT||this==NDOUBLE||this==NBOOL||this==NSTRING||this==NOBJECT||this==NFUNCTION; }
        public boolean reference() {return this==STRING||this==OBJECT||this==FUNCTION||nullable()||this==NULL;}
        public Type base() {return switch(this) {case NINT->INT;case NLONG->LONG;case NFLOAT->FLOAT;case NDOUBLE->DOUBLE;case NBOOL->BOOL;case NSTRING->STRING;case NOBJECT->OBJECT;case NFUNCTION->FUNCTION;default->this;};}
        public Type asNullable() {return switch(this) {case INT->NINT;case LONG->NLONG;case FLOAT->NFLOAT;case DOUBLE->NDOUBLE;case BOOL->NBOOL;case STRING->NSTRING;case OBJECT->NOBJECT;case FUNCTION->NFUNCTION;default->this;};}
    }

    public static final class Symbol {
        public final String name;
        public final Type type;
        public final boolean mutable;
        public final int slot;
        public final String className;
        public String genericType;
        public boolean narrowedFromNullable;
        public boolean mutableCapture;
        public boolean declaredUninitialized;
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
        public Type returnType;
        public List<Symbol> locals = List.of();
        public int maxLocals;
        public Symbol returnTemp;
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
    public static final class ClassSymbol {
        public final Ast.Klass syntax;
        public final java.util.Map<String, FieldSymbol> fields = new java.util.LinkedHashMap<>();
        public final java.util.Map<String, List<FunctionSymbol>> methods = new java.util.LinkedHashMap<>();
        public FunctionSymbol constructor;
        public ClassSymbol parent;
        public Class<?> externalParent;
        public JavaInterop.ResolvedConstructor externalSuperConstructor;
        public final List<Class<?>> externalInterfaces = new ArrayList<>();
        public final List<ClassSymbol> interfaces = new ArrayList<>();
        public final List<Bridge> bridges = new ArrayList<>();
        public final List<Ast.Lambda> lambdas = new ArrayList<>();
        public final List<Symbol> instanceInitializerTemps = new ArrayList<>();
        public final List<Symbol> staticInitializerTemps = new ArrayList<>();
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
            return switch(element) {
                case "целое32" -> "[I";case "целое64" -> "[J";
                case "дробное32" -> "[F";case "дробное64" -> "[D";
                case "логическое" -> "[Z";
                default -> "[L"+element+";";
            };
        }
        if(name.startsWith("["))return name;
        if(java.util.Set.of("целое32","целое64","дробное32","дробное64","логическое").contains(name))return name;
        if(name.equals("строка"))return "java.lang.String";
        name=GenericTypes.raw(name);
        if(typeVariable(name))return erasedBound(name,token);
        ClassSymbol cls=ownClass(name,token);
        if(cls!=null)return cls.syntax.name;
        Class<?> external=javaClass(name,token);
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
    private Class<?> javaClass(String name, Token token) {
        try {
            Class<?> found=interop.resolve(GenericTypes.raw(name), importsNow());
            if(found!=null && !java.lang.reflect.Modifier.isPublic(found.getModifiers()) &&
                    !found.getPackageName().equals(moduleNow()))
                fail(token,"ИРК-ДОСТ-0002","Недоступный из другого JVM-пакета класс: "+found.getName());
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
        Class<?> external=javaClass(declared,token);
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
                    || java.util.Set.of("целое32","целое64","дробное64","логическое","ничего").contains(ref.name()))
                fail(token,"ИРК-ОБОБ-0004","Граница должна быть именем ссылочного класса или интерфейса: "+bound);
            ClassSymbol own=ownClassSilent(ref.name());
            Class<?> java=javaClass(ref.name(),token);
            if(own==null && java==null)
                fail(token,"ИРК-ОБОБ-0004","Неизвестная граница типа: "+bound);
            resolved.put(name,own==null?java.getName():own.syntax.name);
        }
        return java.util.Map.copyOf(resolved);
    }
    private Class<?> boxedArgument(String canonical,Token token) {
        return switch(canonical) {
            case "целое32" -> Integer.class;
            case "целое64" -> Long.class;
            case "дробное64" -> Double.class;
            case "дробное32" -> Float.class;
            case "логическое" -> Boolean.class;
            case "строка" -> String.class;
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
        Class<?> expectedClass=javaClass(bound,token);
        Class<?> actualClass=boxedArgument(source,token);
        return expectedClass!=null && actualClass!=null && expectedClass.isAssignableFrom(actualClass);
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
        for(Bridge b:cls.bridges)if(signature(b.erased()).equals(signature(erased)))return;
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

    private int loopDepth;

    public SemanticAnalyzer(String file) { this(file, Thread.currentThread().getContextClassLoader()); }
    public SemanticAnalyzer(String file, ClassLoader loader) { this.file = file; this.interop = new JavaInterop(loader); }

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
            if (cls.syntax.interfaceType && (!cls.syntax.fields.isEmpty() || cls.syntax.constructor!=null))
                fail(cls.syntax.token,"ИРК-ООП-0001","Интерфейс не может содержать поля или конструкторы в текущем профиле");
            for (Ast.Field field : cls.syntax.fields) {
                if(field.staticMember && field.init==null && !field.computed())
                    fail(field.token,"ИРК-ИНИЦ-0801","Общее поле требует инициализатор: "+field.name);
                Type type = field.declaredType == null ? literalOrNewType(field.init) : typeOf(field.declaredType, field.token);
                String className = type.base() == Type.OBJECT ? canonicalClass(field.declaredType == null && field.init instanceof Ast.NewObject obj ? obj.name : field.declaredType,field.token) : null;
                if (type == Type.VOID || type==Type.NULL) fail(field.token, "ИРК-ТИП-0601", "Тип поля требует конкретное объявление");
                FieldSymbol sym = new FieldSymbol(cls.syntax.name, field, type, className);
                sym.genericType=typeSignature(field.declaredType);
                if (cls.fields.putIfAbsent(field.name, sym) != null)
                    fail(field.token, "ИРК-ИМЯ-0002", "Повторное поле: " + field.name);
                field.symbol = sym;
            }
        }
        for (ClassSymbol cls : classes.values()) {
            currentClass = cls;
            for (Ast.Function method : cls.syntax.methods) {
                method.ownerClass = cls.syntax.name;
                FunctionSymbol sym = register(method, cls.methods);
            }
            if (cls.syntax.constructor != null) {
                cls.syntax.constructor.ownerClass = cls.syntax.name;
                cls.constructor = register(cls.syntax.constructor, cls.methods);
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
        for (FunctionSymbol function : functionOrder) ensureAnalyzed(function);
        validateOverridesAndContracts();
        for (ClassSymbol cls : classes.values()) {
            currentClass = cls;
            for (Ast.Field field : cls.syntax.fields) {
                if (field.init == null) continue;
                initializingStaticField=field.staticMember?field.symbol:null;
                if(field.init instanceof Ast.ListLiteral list)list.expectedType=field.declaredType;
                int symbolCountBefore=symbols.size();
                Type from = expr(field.init);
                (field.staticMember?cls.staticInitializerTemps:cls.instanceInitializerTemps)
                        .addAll(symbols.subList(symbolCountBefore,symbols.size()));
                from=contextualFloatLiteral(field.init,from,field.symbol.type,field.token);
                if(field.init.platformNullable && !field.symbol.type.nullable())
                    fail(field.token,"ИРК-NULL-0003","Java platform-значение требует nullable-поле");
                if (!assignable(from, field.symbol.type) || !classesCompatible(field.init.className, field.symbol.className) || !genericAssignable(field.init,field.symbol.genericType,field.token))
                    fail(field.token, "ИРК-ТИП-0601", "Несовместимая инициализация поля: " + field.name);
                initializingStaticField=null;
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
        } else if(expression instanceof Ast.ListLiteral list) {
            for(Ast.Expr child:list.items)collectStaticUses(child,uses);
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
        if(cls.syntax.constructor==null) fail(cls.syntax.token,"ИРК-ИНИЦ-0001","Неизменяемые свойства без начального значения требуют конструктор");
        java.util.Set<String> assigned=new java.util.LinkedHashSet<>();
        java.util.List<Ast.Stmt> statements=cls.syntax.constructor.body.statements();
        boolean initializationPhase=true;
        for(Ast.Stmt statement:statements) {
            if(statement instanceof Ast.SuperCall) continue;
            String fieldName=null;
            if(statement instanceof Ast.MemberAssign a && a.member.object instanceof Ast.Name name && name.name.equals("это") && a.operator.equals("=")) fieldName=a.member.name;
            else if(statement instanceof Ast.Assign a && a.operator.equals("=")) fieldName=a.name;
            if(required.contains(fieldName)) {
                if(!initializationPhase || !assigned.add(fieldName))
                    fail(cls.syntax.constructor.token,"ИРК-ИНИЦ-0001","Свойство пусть инициализируется ровно один раз в начале конструктора: "+fieldName);
            } else initializationPhase=false;
        }
        if(!assigned.containsAll(required)) fail(cls.syntax.constructor.token,"ИРК-ИНИЦ-0001","Конструктор не инициализирует свойства: "+required);
        for(Ast.Stmt statement:statements) {
            if(nestedWritesRequired(statement,required))
                fail(cls.syntax.constructor.token,"ИРК-ИНИЦ-0001","Повторная или условная инициализация неизменяемого свойства");
        }
    }
    private boolean nestedWritesRequired(Ast.Stmt statement,java.util.Set<String> required) {
        if(statement instanceof Ast.If a) return nestedWritesRequired(a.thenBlock(),required)
                || a.elseBlock()!=null && nestedWritesRequired(a.elseBlock(),required);
        if(statement instanceof Ast.While a) return nestedWritesRequired(a.body(),required);
        if(statement instanceof Ast.ForRange a) return nestedWritesRequired(a.body,required);
        if(statement instanceof Ast.ForEach a) return nestedWritesRequired(a.body,required);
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
        sym.genericReturn=typeSignature(function.declaredReturnType);
        List<FunctionSymbol> candidates = container.computeIfAbsent(function.name, key -> new ArrayList<>());
        for (FunctionSymbol old : candidates) if (old.parameters.equals(paramTypes)) fail(function.token, "ИРК-ИМЯ-0002", "Повторная сигнатура: " + function.name);
        candidates.add(sym); functionOrder.add(sym); function.symbol = sym;
        return sym;
    }

    private boolean classesCompatible(String src, String dest) {
        if (src==null || dest==null || dest.equals(src)) return true;
        Class<?> from=src==null?null:interop.load(src), to=interop.load(dest);
        if(to!=null) {
            if (from!=null) return to.isAssignableFrom(from);
            if (to==Object.class) return true;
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
        Class<?> javaDest=interop.load(dest);
        if(javaDest!=null) {
            if(cls.externalParent!=null && javaDest.isAssignableFrom(cls.externalParent))return true;
            for(Class<?> implemented:cls.externalInterfaces)if(javaDest.isAssignableFrom(implemented))return true;
        }
        if(cls.syntax.name.equals(dest) || (cls.syntax.module+"."+cls.syntax.name).equals(dest))return true;
        if(isSubclass(cls.parent,dest,seen))return true;
        for(ClassSymbol i:cls.interfaces) if(isSubclass(i,dest,seen)) return true;
        return false;
    }
    private ClassSymbol declaredParent(ClassSymbol cls) { return cls == null ? null : cls.parent; }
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
                    Class<?> javaParent=javaClass(cls.syntax.parent,cls.syntax.token);
                    if(javaParent==null || javaParent.isInterface() || javaParent.isPrimitive() || javaParent.isArray() ||
                        java.lang.reflect.Modifier.isFinal(javaParent.getModifiers()) || javaParent.isSealed())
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
                    Class<?> javaInterface=javaClass(name,cls.syntax.token);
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
        for(ClassSymbol cls:classes.values()) {
            currentClass=cls;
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
                java.lang.reflect.Method javaInherited=externalInheritedMethod(cls,method);
                if(javaInherited!=null) {
                    int flags=javaInherited.getModifiers();
                    if(java.lang.reflect.Modifier.isFinal(flags) || java.lang.reflect.Modifier.isStatic(flags))
                        fail(method.syntax.token,"ИРК-ООП-0002","Нельзя переопределить final/static Java-метод: "+method.syntax.name);
                    if(java.lang.reflect.Modifier.isPublic(flags) && !method.publicAccess ||
                       java.lang.reflect.Modifier.isProtected(flags) && !method.publicAccess && !method.protectedAccess)
                        fail(method.syntax.token,"ИРК-ДОСТ-0001","Нельзя сузить доступ Java-метода: "+method.syntax.name);
                    if(!javaMethodDescriptor(javaInherited).equals(exactMethodDescriptor(method)))
                        fail(method.syntax.token,"ИРК-ООП-0002","Несовместимый JVM-дескриптор Java override: "+method.syntax.name);
                }
                boolean classInherited=inherited.stream().anyMatch(fn->!classes.get(fn.ownerClass).syntax.interfaceType) || javaInherited!=null;
                boolean defaultInherited=inherited.stream().anyMatch(fn->!fn.syntax.abstractMethod);
                if(method.syntax.overrideMethod && inherited.isEmpty() && javaInherited==null)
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
            if(cls.syntax.interfaceType)continue;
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
            if(cls.externalParent!=null) validateExternalConstructors(cls);
            if(!cls.externalInterfaces.isEmpty()) validateExternalContracts(cls);
            if(cls.parent!=null) {
                Ast.SuperCall supercall=explicitSuper(cls.syntax.constructor);
                if(cls.parent.constructor!=null && cls.parent.constructor.parameters.size()>0 && supercall==null)
                    fail(cls.syntax.token,"ИРК-ООП-0004","Требуется явный вызов родитель(...) в конструкторе "+cls.syntax.name);
                if(supercall!=null) {
                    int expected=cls.parent.constructor==null?0:cls.parent.constructor.parameters.size();
                    if(supercall.arguments().size()!=expected)
                        fail(supercall.token(),"ИРК-ООП-0004","Неверное число аргументов родитель(...)");
                }
            }
        }
        currentClass=null;
    }
    private java.lang.reflect.Method externalInheritedMethod(ClassSymbol cls,FunctionSymbol method) {
        if(cls.externalParent==null)return null;
        String desc=exactMethodDescriptor(method);
        int at=desc.indexOf(')');
        String params=desc.substring(0,at+1);
        for(Class<?> parent=cls.externalParent;parent!=null;parent=parent.getSuperclass())
            for(java.lang.reflect.Method candidate:parent.getDeclaredMethods()) {
                if(!candidate.getName().equals(method.syntax.name) ||
                    !JavaInterop.methodDescriptor(candidate.getReturnType(),candidate.getParameterTypes()).startsWith(params))continue;
                if(java.lang.reflect.Modifier.isPrivate(candidate.getModifiers()))continue;
                if(!java.lang.reflect.Modifier.isPublic(candidate.getModifiers()) &&
                    !java.lang.reflect.Modifier.isProtected(candidate.getModifiers()))continue;
                return candidate;
            }
        return null;
    }
    private String javaMethodDescriptor(java.lang.reflect.Method method) {
        return JavaInterop.methodDescriptor(method.getReturnType(),method.getParameterTypes());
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
        Ast.SuperCall call=explicitSuper(cls.syntax.constructor);
        List<Type> args=new ArrayList<>(); List<String> names=new ArrayList<>();
        if(call==null) {
            cls.externalSuperConstructor=resolveJava(cls.syntax.token,()->interop.subclassConstructor(cls.externalParent,args,names));
            if(cls.externalSuperConstructor==null || !cls.externalSuperConstructor.parameters().isEmpty())
                fail(cls.syntax.token,"ИРК-ООП-0004","Родителю Java необходим доступный конструктор без параметров или родитель(...): "+cls.externalParent.getName());
        }
    }
    private boolean implementsJavaContract(ClassSymbol cls,java.lang.reflect.Method wanted) {
        String signature=javaMethodDescriptor(wanted);
        for(ClassSymbol own=cls;own!=null;own=own.parent)
            for(FunctionSymbol function:own.methods.getOrDefault(wanted.getName(),List.of())) {
                if(function.staticMember || function.syntax.abstractMethod || !function.publicAccess)continue;
                if(exactMethodDescriptor(function).equals(signature))return true;
            }
        Class<?> javaBase=cls.externalParent;
        if(javaBase==null && cls.parent!=null)javaBase=cls.parent.externalParent;
        if(javaBase!=null)for(java.lang.reflect.Method method:javaBase.getMethods())
            if(method.getName().equals(wanted.getName()) && javaMethodDescriptor(method).equals(signature) &&
                !java.lang.reflect.Modifier.isAbstract(method.getModifiers()) &&
                java.lang.reflect.Modifier.isPublic(method.getModifiers()))return true;
        return false;
    }
    private void validateExternalContracts(ClassSymbol cls) {
        for(Class<?> iface:cls.externalInterfaces)for(java.lang.reflect.Method javaMethod:iface.getMethods()) {
            if(javaMethod.isDefault() || java.lang.reflect.Modifier.isStatic(javaMethod.getModifiers()) ||
                !java.lang.reflect.Modifier.isAbstract(javaMethod.getModifiers()))continue;
            String expected=javaMethodDescriptor(javaMethod);
            if(!implementsJavaContract(cls,javaMethod) && !cls.syntax.abstractType)
                fail(cls.syntax.token,"ИРК-ООП-0003","Класс не реализует метод Java-интерфейса "+iface.getName()+"."+javaMethod.getName()+expected);
        }
        if(cls.externalParent!=null && !cls.syntax.abstractType) {
            for(java.lang.reflect.Method method:cls.externalParent.getMethods()) {
                if(!java.lang.reflect.Modifier.isAbstract(method.getModifiers()) ||
                    java.lang.reflect.Modifier.isStatic(method.getModifiers()))continue;
                if(!implementsJavaContract(cls,method))
                    fail(cls.syntax.token,"ИРК-ООП-0003","Не реализован абстрактный Java-метод: "+method.getName()+javaMethodDescriptor(method));
            }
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
        if(ctor==null)return null;
        Ast.SuperCall found=null;
        for(int i=0;i<ctor.body.statements().size();i++)if(ctor.body.statements().get(i) instanceof Ast.SuperCall call) {
            if(i!=0||found!=null)fail(call.token(),"ИРК-ООП-0004","родитель(...) должен быть первой инструкцией конструктора");
            found=call;
        }
        return found;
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
        }
        try {
            for (int i = 0; i < function.syntax.parameters.size(); i++) {
                Ast.Parameter param = function.syntax.parameters.get(i);
                if (scopes.getLast().containsKey(param.name)) fail(param.token, "ИРК-ИМЯ-0002", "Повторный параметр: " + param.name);
                Type type = function.parameters.get(i);
                Symbol symbol = new Symbol(param.name, type, false, nextSlot, type.base() == Type.OBJECT ? canonicalClass(param.typeName,param.token) : null);
                symbol.genericType=typeSignature(param.typeName);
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
                    Type actual = expr(param.defaultValue);
                    Type expected = function.parameters.get(i);
                    actual=contextualFloatLiteral(param.defaultValue,actual,expected,param.token);
                    if (actual == Type.VOID || !assignable(actual, expected) || !genericAssignable(param.defaultValue,typeSignature(param.typeName),param.token))
                        fail(param.token, "ИРК-ФУН-0008", "Значение по умолчанию несовместимо с типом параметра: " + param.name);
                }
                parametersInScope.put(param.name, param.symbol);
            }
            if (function.syntax.expressionBody != null) {
                Type expressionType = expr(function.syntax.expressionBody);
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
    private Type contextualFloatLiteral(Ast.Expr initializer, Type actual, Type target, Token where) {
        if(target!=Type.FLOAT || actual!=Type.DOUBLE) return actual;
        Ast.Literal literal=null;
        if(initializer instanceof Ast.Literal value) literal=value;
        else if(initializer instanceof Ast.Unary unary && (unary.operator.equals("-")||unary.operator.equals("+"))
                && unary.value instanceof Ast.Literal value) literal=value;
        if(literal==null || !(literal.value instanceof Double number)) return actual;
        if(Float.isInfinite(number.floatValue()))
            fail(where,"ИРК-ЧИС-0001","Литерал не помещается в дробное32");
        literal.type=Type.FLOAT;
        initializer.type=Type.FLOAT;
        return Type.FLOAT;
    }

    private void analyze(Ast.Stmt stmt) {
        if (stmt instanceof Ast.SuperCall call) {
            if(currentFunction==null || !currentFunction.syntax.constructor || currentClass==null ||
                (currentClass.parent==null && currentClass.externalParent==null))
                fail(call.token(),"ИРК-ООП-0004","родитель(...) допустим только в конструкторе подкласса");
            Ast.SuperCall expected=explicitSuper(currentFunction.syntax);
            if(expected!=call)fail(call.token(),"ИРК-ООП-0004","родитель(...) должен быть первой инструкцией конструктора");
            if(currentClass.externalParent!=null) {
                List<Type> types=new ArrayList<>(); List<String> names=new ArrayList<>();
                for(Ast.Argument arg:call.arguments()) {
                    if(arg.name()!=null)fail(arg.token(),"ИРК-ООП-0004","Именованные Java super-аргументы не поддерживаются");
                    types.add(expr(arg.value()));names.add(arg.value().className);
                }
                currentClass.externalSuperConstructor=resolveJava(call.token(),()->
                    interop.subclassConstructor(currentClass.externalParent,types,names));
                if(currentClass.externalSuperConstructor==null || !currentClass.externalSuperConstructor.supportedArguments())
                    fail(call.token(),"ИРК-ООП-0004","Нет доступного Java-конструктора родителя для переданных аргументов");
                return;
            }
            FunctionSymbol superCtor=currentClass.parent.constructor;
            for(int i=0;i<call.arguments().size();i++) {
                Ast.Argument arg=call.arguments().get(i);
                if(arg.name()!=null)fail(arg.token(),"ИРК-ООП-0004","Именованные аргументы родитель пока не поддерживаются");
                Type actual=expr(arg.value());
                String requiredName=substitute(superCtor.syntax.parameters.get(i).typeName,
                    inheritedBindings(null,currentClass,currentClass.parent,arg.token()));
                Type required=typeOf(requiredName,arg.token());
                if(!assignable(actual,required) || required==Type.OBJECT && !classesCompatible(arg.value().className,canonicalClass(requiredName,arg.token())) ||
                        !genericAssignable(arg.value(),typeSignature(requiredName),arg.token()))
                    fail(arg.token(),"ИРК-ТИП-0601","Несовместимый параметр родитель(...)");
            }
            return;
        }
        if (stmt instanceof Ast.Return ret) {
            if (currentFunction == null) fail(ret.token(), "ИРК-ФУН-0004", "вернуть допустимо только внутри функции");
            if(ret.value() instanceof Ast.ListLiteral list)list.expectedType=currentFunction.syntax.declaredReturnType;
            Type type = ret.value() == null ? Type.VOID : expr(ret.value());
            if(ret.value()!=null && currentFunction.returnType!=null)
                type=contextualFloatLiteral(ret.value(),type,currentFunction.returnType,ret.token());
            if (ret.value() != null && type == Type.VOID)
                fail(ret.token(), "ИРК-ФУН-0002", "Значение типа ничего нельзя возвращать выражением");
            if (currentFunction.returnType != null && ret.value()!=null && ret.value().platformNullable && !currentFunction.returnType.nullable())
                fail(ret.token(),"ИРК-NULL-0003","Нельзя возвращать Java platform-значение как гарантированно непустое");
            if (currentFunction.returnType != null && (!assignable(type, currentFunction.returnType)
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
            Class<?> arrayClass=interop.load(assign.receiver.className==null?"":assign.receiver.className);
            if(arrayClass!=null && arrayClass.isArray()) {
                if(assign.receiver.platformNullable)
                    fail(assign.token,"ИРК-NULL-0001","Java-массив может быть пусто; используйте проверить_не_пусто");
                if(receiver.nullable())fail(assign.token,"ИРК-NULL-0001","Нельзя индексировать nullable Java-массив");
                if(expr(assign.index)!=Type.INT)fail(assign.token,"ИРК-ТИП-0601","Индекс Java-массива должен быть целым");
                Class<?> component=arrayClass.getComponentType();
                Type actual=expr(assign.value);
                if(interop.parameterScore(component,actual,assign.value.className)==Integer.MAX_VALUE)
                    fail(assign.token,"ИРК-ТИП-0601","Несовместимое значение элемента Java-массива");
                assign.javaArrayComponent=component;
                return;
            }
            if(receiver.nullable())fail(assign.token,"ИРК-NULL-0001","Индексное присваивание nullable-коллекции недопустимо без проверки");
            String signature=assign.receiver.genericType;
            if(signature==null)fail(assign.token,"ИРК-ОБОБ-0002","Индексное присваивание требует типизированную коллекцию");
            String kind=GenericTypes.parse(signature).shortName();
            String setter=switch(kind) {case "Список", "Массив"->"установить";case "Словарь"->"положить";
                default->null;};
            if(setter==null)fail(assign.token,"ИРК-ОБОБ-0002","Множество не поддерживает индексное присваивание");
            if(assign.value instanceof Ast.ListLiteral list) {
                GenericTypes.Reference generic=GenericTypes.parse(signature);
                list.expectedType=(kind.equals("Список")||kind.equals("Массив"))?generic.args().getFirst().canonical():generic.args().get(1).canonical();
            }
            assign.lowered=new Ast.MethodCall(assign.token,assign.receiver,setter,
                List.of(new Ast.Argument(assign.index.token,null,assign.index),new Ast.Argument(assign.value.token,null,assign.value)));
            expr(assign.lowered);
            return;
        }
        if (stmt instanceof Ast.ExpressionStmt statement) {
            if (!(statement.value() instanceof Ast.Call) && !(statement.value() instanceof Ast.MethodCall)) fail(statement.token(), "ИРК-СИН-0001", "Самостоятельным выражением допустим только вызов функции");
            expr(statement.value());
            return;
        }
        if (stmt instanceof Ast.Var variable) {
            if (scopes.getLast().containsKey(variable.name)) {
                fail(variable.token, "ИРК-ИМЯ-0002", "Повторное объявление: " + variable.name);
            }
            if(variable.init instanceof Ast.ListLiteral list && variable.declaredType!=null)
                list.expectedType=variable.declaredType;
            Type sourceType = variable.init == null ? null : expr(variable.init);
            Type targetType = variable.declaredType == null || variable.declaredType.equals("число")
                    ? (sourceType == null ? Type.VOID : variable.init.platformNullable ? sourceType.asNullable() : sourceType)
                    : typeOf(variable.declaredType, variable.token);
            if(sourceType == null && (variable.declaredType == null || variable.declaredType.equals("число")))
                fail(variable.token,"ИРК-ТИП-0601","Переменной без инициализатора требуется конкретный тип");
            if(variable.init != null) {
                if(variable.init.platformNullable && !targetType.nullable())
                    fail(variable.token,"ИРК-NULL-0003","Java возвращает значение с неизвестной nullability; объявите T? и обработайте пусто");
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
            if(assign.member.collectionSizeProperty)
                fail(assign.token,"ИРК-ТИП-0602","Размер коллекции доступен только для чтения");
            if (assign.member.javaField!=null) {
                if(assign.member.javaField.isFinal())
                    fail(assign.token,"ИРК-ДОСТ-0001","Запрещена запись в final-поле Java: "+assign.member.name);
                if(!assign.operator.equals("="))
                    fail(assign.token,"ИРК-РЕАЛ-0001","Составное присваивание Java-полю пока не поддерживается");
                Type value=expr(assign.value);
                Class<?> required=assign.member.javaField.result();
                if(interop.parameterScore(required,value,assign.value.className)==Integer.MAX_VALUE)
                    fail(assign.token,"ИРК-ТИП-0601","Несовместимое значение для Java-поля: "+assign.member.name);
                return;
            }
            FieldSymbol field = assign.member.field;
            if (!field.mutable && !(currentFunction!=null && currentFunction.syntax.constructor
                    && currentClass!=null && currentClass.syntax.name.equals(field.ownerClass)
                    && field.syntax.init==null && assign.operator.equals("=")))
                fail(assign.token, "ИРК-ТИП-0602", "Поле объявлено через пусть: " + field.name);
            if(assign.value instanceof Ast.ListLiteral list)list.expectedType=assign.member.genericType;
            Type value = expr(assign.value);
            value=contextualFloatLiteral(assign.value,value,type,assign.token);
            if (assign.operator.equals("=") && (!assignable(value, type) || !classesCompatible(assign.value.className, assign.member.className) || (value!=Type.NULL && !genericAssignable(assign.value,assign.member.genericType,assign.token))))
                fail(assign.token, "ИРК-ТИП-0601", "Несовместимое присваивание полю: " + field.name);
            if (!assign.operator.equals("=") && !(type.numeric() && assignable(value,type)
                    && (!assign.operator.equals("/=") || type==Type.FLOAT || type==Type.DOUBLE))
                    && !(type == Type.STRING && value == Type.STRING && assign.operator.equals("+=")))
                fail(assign.token, "ИРК-ТИП-0601", "Недопустимое составное присваивание полю");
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
            Type value = expr(assign.value);
            value=contextualFloatLiteral(assign.value,value,symbol.type,assign.token);
            if (assign.operator.equals("=")) {
                if (!assignable(value, symbol.type) || !classesCompatible(assign.value.className, symbol.className) || (value!=Type.NULL && !genericAssignable(assign.value,symbol.genericType,assign.token)))
                    fail(assign.token, "ИРК-ТИП-0601", "Несовместимые типы присваивания");
            } else {
                if (assign.operator.equals("/=")) {
                    if ((symbol.type != Type.DOUBLE && symbol.type != Type.FLOAT) || !assignable(value,symbol.type))
                        fail(assign.token, "ИРК-ТИП-0601", "Для /= требуется совместимое дробное64 значение");
                } else if (!(symbol.type.numeric() && assignable(value,symbol.type))
                        && !(assign.operator.equals("+=") && symbol.type == Type.STRING)) {
                    fail(assign.token, "ИРК-ТИП-0601", "Недопустимое составное присваивание");
                }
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
            Class<?> exception=javaClass(thrown.value().className,thrown.token());
            if(exception==null || !java.lang.Throwable.class.isAssignableFrom(exception))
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
                Class<?> cls=javaClass(var.symbol.className,resource.token());
                if(cls==null || !AutoCloseable.class.isAssignableFrom(cls))
                    fail(resource.token(),"ИРК-РЕС-0001","Ресурс должен реализовывать java.lang.AutoCloseable");
            }
            return;
        }
        if (stmt instanceof Ast.TryCatch attempt) {
            block(attempt.body);
            java.util.List<Class<?>> previous=new ArrayList<>();
            for(Ast.Catch handler:attempt.catches) {
                Class<?> cls=javaClass(handler.typeName,handler.token);
                if(cls==null || !java.lang.Throwable.class.isAssignableFrom(cls))
                    fail(handler.token,"ИРК-ИСКЛ-0001","поймать требует тип-наследник java.lang.Throwable");
                for(Class<?> prior:previous) if(prior.isAssignableFrom(cls))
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
            String generic=loop.collection.genericType;
            if(collection!=Type.OBJECT || generic==null)
                fail(loop.token,"ИРК-ЦИКЛ-0002","для ... в принимает Список<T>, Массив<T> или Множество<T>");
            GenericTypes.Reference ref=GenericTypes.parse(generic);
            if(!java.util.Set.of("Список","Массив","Множество").contains(ref.shortName()) || ref.args().size()!=1)
                fail(loop.token,"ИРК-ЦИКЛ-0002","Неподдерживаемая коллекция для перебора: "+generic);
            GenericTypes.Reference item=ref.args().getFirst();
            Type itemType=elementType(item,loop.token);
            scopes.add(new HashMap<>());
            try {
                Symbol variable=new Symbol(loop.name,itemType,false,nextSlot,elementClass(item,loop.token));
                variable.genericType=typeSignature(item.canonical());
                nextSlot+=itemType.slots;
                scopes.getLast().put(loop.name,variable);symbols.add(variable);loop.variable=variable;
                Symbol iterator=new Symbol("$irk$iterator$"+nextSlot,Type.OBJECT,false,nextSlot++);
                symbols.add(iterator);loop.iterator=iterator;
                if (ref.shortName().equals("Массив")) {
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
                                 java.util.LinkedHashSet<Symbol> captured) {
        if (expression instanceof Ast.Name name) {
            if(name.symbol!=null && !locals.contains(name.symbol)) captured.add(name.symbol);
        } else if (expression instanceof Ast.Call call) {
            if (call.callee != null && !locals.contains(call.callee)) captured.add(call.callee);
            for (Ast.Argument argument : call.arguments) collectCaptures(argument.value(), locals, captured);
        } else if (expression instanceof Ast.MethodCall call) {
            collectCaptures(call.object,locals,captured);
            for(Ast.Argument argument:call.arguments)collectCaptures(argument.value(),locals,captured);
        } else if (expression instanceof Ast.Member member) {
            collectCaptures(member.object,locals,captured);
        } else if (expression instanceof Ast.NewObject object) {
            for(Ast.Argument argument:object.arguments)collectCaptures(argument.value(),locals,captured);
        } else if (expression instanceof Ast.ListLiteral list) {
            for(Ast.Expr item:list.items)collectCaptures(item,locals,captured);
        } else if (expression instanceof Ast.Interpolated formatted) {
            for(Ast.Expr part:formatted.parts)collectCaptures(part,locals,captured);
        } else if (expression instanceof Ast.Unary unary) {
            collectCaptures(unary.value, locals, captured);
        } else if (expression instanceof Ast.Binary binary) {
            collectCaptures(binary.left, locals, captured);
            collectCaptures(binary.right, locals, captured);
        }
    }

    private boolean lambdaHasValueReturn(Ast.Block block) {
        if(block==null)return false;
        for(Ast.Stmt statement:block.statements()) {
            if(statement instanceof Ast.Return ret && ret.value()!=null)return true;
            if(statement instanceof Ast.If condition && (lambdaHasValueReturn(condition.thenBlock()) ||
                    lambdaHasValueReturn(condition.elseBlock())))return true;
            if(statement instanceof Ast.Block nested && lambdaHasValueReturn(nested))return true;
        }
        return false;
    }

    private void collectStatementCaptures(Ast.Stmt stmt,java.util.Set<Symbol> locals,
                                          java.util.LinkedHashSet<Symbol> captures) {
        if(stmt instanceof Ast.Var var && var.init != null)collectCaptures(var.init,locals,captures);
        else if(stmt instanceof Ast.Assign assign){
            if(assign.symbol!=null && !locals.contains(assign.symbol))captures.add(assign.symbol);
            collectCaptures(assign.value,locals,captures);
        }
        else if(stmt instanceof Ast.Return ret && ret.value()!=null)collectCaptures(ret.value(),locals,captures);
        else if(stmt instanceof Ast.ExpressionStmt expr)collectCaptures(expr.value(),locals,captures);
        else if(stmt instanceof Ast.Print print){
            if(print.value()!=null)collectCaptures(print.value(),locals,captures);
            if(print.end()!=null)collectCaptures(print.end(),locals,captures);
        }
        else if(stmt instanceof Ast.If condition){
            collectCaptures(condition.condition(),locals,captures);
            collectStatementCaptures(condition.thenBlock(),locals,captures);
            if(condition.elseBlock()!=null)collectStatementCaptures(condition.elseBlock(),locals,captures);
        }
        else if(stmt instanceof Ast.While loop){
            collectCaptures(loop.condition(),locals,captures);
            collectStatementCaptures(loop.body(),locals,captures);
        }
        else if(stmt instanceof Ast.Block block){
            for(Ast.Stmt inside:block.statements())collectStatementCaptures(inside,locals,captures);
        }
    }

    private Type analyzeLambda(Ast.Lambda lambda) {
        if(lambda.parameters.size()>2)
            fail(lambda.token,"ИРК-РЕАЛ-0001","Лямбды пока поддерживают до двух параметров целое32");
        for(Ast.Parameter parameter:lambda.parameters)
            if(parameter.typeName!=null && !parameter.typeName.equals("целое32"))
                fail(parameter.token,"ИРК-РЕАЛ-0001","Параметры лямбды текущего профиля должны быть целое32");
        List<Map<String,Symbol>> savedScopes=scopes;
        List<Symbol> savedSymbols=symbols;
        int savedSlot=nextSlot;
        FunctionSymbol savedFunction=currentFunction;
        List<Type> savedReturns=returnTypes;
        java.util.List<String> savedReturnClasses=returnClasses,savedReturnGenerics=returnGenerics;
        boolean savedCleanup=hasCleanup;
        scopes=new ArrayList<>(savedScopes);
        scopes.add(new HashMap<>());
        symbols=new ArrayList<>();nextSlot=0;
        try {
            lambda.generatedName="$irk$lambda$"+lambdaOrder.size();
            lambdaOrder.add(lambda);
            if(currentClass!=null)currentClass.lambdas.add(lambda);
            for(Ast.Parameter parameter:lambda.parameters){
                if(scopes.getLast().containsKey(parameter.name))
                    fail(parameter.token,"ИРК-ИМЯ-0002","Повторный параметр лямбды: "+parameter.name);
                Symbol symbol=new Symbol(parameter.name,Type.INT,false,nextSlot++);
                scopes.getLast().put(parameter.name,symbol);
                symbols.add(symbol);parameter.symbol=symbol;
            }
            if(!lambda.parameters.isEmpty())lambda.parameterSymbol=lambda.parameters.getFirst().symbol;
            Type targetReturn;
            if(lambda.blockBody!=null) {
                targetReturn=lambdaHasValueReturn(lambda.blockBody)?Type.INT:Type.VOID;
                Ast.Function synthetic=new Ast.Function(lambda.token,lambda.generatedName,List.of(),
                        targetReturn==Type.VOID?"ничего":"целое32",lambda.blockBody,null);
                currentFunction=new FunctionSymbol(synthetic,List.of(),targetReturn);
                returnTypes=new ArrayList<>();returnClasses=new ArrayList<>();returnGenerics=new ArrayList<>();
                hasCleanup=false;
                for(Ast.Stmt statement:lambda.blockBody.statements())analyze(statement);
                ControlFlow.Result flow=new ControlFlow().analyze(lambda.blockBody);
                if(flow.unreachable()!=null)fail(flow.unreachable(),"ИРК-ПОТОК-0001","Недостижимая инструкция лямбды");
                if(targetReturn!=Type.VOID && flow.canFallThrough())
                    fail(lambda.token,"ИРК-ФУН-0001","Не все пути лямбды возвращают значение");
                if(hasCleanup)fail(lambda.token,"ИРК-РЕАЛ-0001","Лямбда с наконец пока не поддерживается");
            } else targetReturn=expr(lambda.body);
            if(targetReturn!=Type.INT && targetReturn!=Type.VOID)
                fail(lambda.token,"ИРК-РЕАЛ-0001","Результат лямбды текущего профиля должен быть целое32 или ничего");
            int arity=lambda.parameters.size();
            if(arity==2 && targetReturn==Type.VOID)
                fail(lambda.token,"ИРК-РЕАЛ-0001","Лямбда (целое32,целое32)->ничего пока не поддерживается");
            lambda.resultType=targetReturn;
            lambda.samInterface=arity==0?(targetReturn==Type.VOID?"java/lang/Runnable":"java/util/function/IntSupplier"):
                arity==1?(targetReturn==Type.VOID?"java/util/function/IntConsumer":"java/util/function/IntUnaryOperator"):
                "java/util/function/IntBinaryOperator";
            lambda.samMethod=arity==0?(targetReturn==Type.VOID?"run":"getAsInt"):
                arity==1?(targetReturn==Type.VOID?"accept":"applyAsInt"):"applyAsInt";
            java.util.LinkedHashSet<Symbol> captures=new java.util.LinkedHashSet<>();
            if(currentClass!=null && savedFunction!=null && !savedFunction.staticMember) {
                Symbol receiver=null;
                for(int i=savedScopes.size()-1;i>=0;i--)if(savedScopes.get(i).containsKey("это")){
                    receiver=savedScopes.get(i).get("это");break;
                }
                if(receiver!=null)captures.add(receiver);
            }
            java.util.Set<Symbol> localSet=new java.util.HashSet<>(symbols);
            if(lambda.blockBody!=null)collectStatementCaptures(lambda.blockBody,localSet,captures);
            else collectCaptures(lambda.body,localSet,captures);
            for(Symbol captured:captures)if(captured.mutable){
                if(captured.type!=Type.INT && captured.type!=Type.BOOL)
                    fail(lambda.token,"ИРК-РЕАЛ-0001","Изменяемый захват пока поддерживает целое32 и логическое: "+captured.name);
                captured.mutableCapture=true;
            }
            lambda.captures=List.copyOf(captures);
            if(lambda.blockBody!=null)new DefiniteAssignment(sourceNow()).verify(lambda.blockBody,symbols);
            else new DefiniteAssignment(sourceNow()).verifyExpression(lambda.body,symbols);
            lambda.locals=List.copyOf(symbols);
            lambda.maxLocals=nextSlot;
            lambda.type=arity==1 && targetReturn==Type.INT?Type.FUNCTION:Type.OBJECT;
            lambda.className=lambda.type==Type.OBJECT?lambda.samInterface.replace('/','.'):null;
            return lambda.type;
        } finally {
            scopes=savedScopes;symbols=savedSymbols;nextSlot=savedSlot;
            currentFunction=savedFunction;returnTypes=savedReturns;
            returnClasses=savedReturnClasses;returnGenerics=savedReturnGenerics;hasCleanup=savedCleanup;
        }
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
        if (expr instanceof Ast.ListLiteral list) return analyzeList(list);
        if (expr instanceof Ast.Lambda lambda) return analyzeLambda(lambda);
        if (expr instanceof Ast.NewObject obj) {
            if(obj.name.endsWith("[]")) {
                typeOf(obj.name,obj.token);
                String array=canonicalClass(obj.name,obj.token);
                Class<?> arrayClass=interop.load(array);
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
                   !java.util.Set.of("целое32","целое64","дробное64","логическое").contains(element))
                    fail(obj.token,"ИРК-NULL-0001","Массив с не-nullable ссылками создавайте полным литералом [..]; для пустых ячеек используйте T?");
            }
            ClassSymbol cls = ownClass(rawName,obj.token);
            if (cls == null) {
                Class<?> target = javaClass(rawName,obj.token);
                if (target == null) fail(obj.token,"ИРК-ТИП-0601","Неизвестный класс: "+obj.name);
                List<Type> types = new ArrayList<>(); List<String> names = new ArrayList<>();
                for (Ast.Argument argument : obj.arguments) {
                    if (argument.name()!=null) fail(argument.token(),"ИРК-JVM-0002","Именованные аргументы Java-конструкторов не поддерживаются");
                    types.add(expr(argument.value()));names.add(argument.value().className);
                }
                obj.javaConstructor = resolveJava(obj.token,()->interop.constructor(target,types,names));
                if(obj.javaConstructor!=null)for(int i=0;i<obj.arguments.size();i++) {
                    Ast.Expr actual=obj.arguments.get(i).value();
                    if(interop.constructorParameterNullness(obj.javaConstructor,i)==JavaInterop.Nullness.NONNULL &&
                        (actual.type==Type.NULL || actual.type.nullable() || actual.platformNullable))
                        fail(actual.token,"ИРК-NULL-0003","Аргумент Java-конструктора с @NonNull/@NullMarked может быть пустым");
                }
                if (obj.javaConstructor == null || !obj.javaConstructor.supportedArguments())
                    fail(obj.token,"ИРК-JVM-0002","Нет поддерживаемого публичного конструктора Java: "+obj.name);
                obj.resolvedClass=target.getName();
                expr.type=Type.OBJECT;expr.className=target.getName();expr.genericType=GenericTypes.collectionSignature(obj.name);return expr.type;
            }
            java.util.Map<String,String> classTypes=classBindings(obj.name,cls,obj.token);
            if(cls.syntax.interfaceType||cls.syntax.abstractType)fail(obj.token,"ИРК-ООП-0003","Нельзя создать интерфейс или абстрактный класс: "+obj.name);
            if (cls.constructor == null) {
                if (!obj.arguments.isEmpty()) fail(obj.token, "ИРК-ФУН-0006", "Конструктор без параметров: " + obj.name);
            } else {
                FunctionSymbol constructor=cls.constructor;
                java.util.Set<String> suppliedNames=new java.util.HashSet<>();
                for(Ast.Argument arg:obj.arguments)if(arg.name()!=null && !suppliedNames.add(arg.name()))
                    fail(arg.token(),"ИРК-ФУН-0007","Повторный именованный аргумент конструктора: "+arg.name());
                int count=constructor.parameters.size();
                if(obj.arguments.size()>count)
                    fail(obj.token,"ИРК-ФУН-0006","Слишком много аргументов конструктора: "+obj.name);
                int position=0;
                int[] mapping=new int[obj.arguments.size()];
                boolean[] used=new boolean[count];
                for(int i=0;i<obj.arguments.size();i++) {
                    Ast.Argument arg=obj.arguments.get(i);
                    int at;
                    if(arg.name()==null)at=position++;
                    else {
                        at=-1;
                        for(int j=0;j<count;j++)if(constructor.syntax.parameters.get(j).name.equals(arg.name())){at=j;break;}
                    }
                    if(at<0||at>=count||used[at])
                        fail(arg.token(),"ИРК-ФУН-0007","Неизвестный или повторный параметр конструктора: "+arg.name());
                    used[at]=true;mapping[i]=at;
                    Type actual=expr(arg.value());
                    String parameterName=substitute(constructor.syntax.parameters.get(at).typeName,classTypes);
                    Type expected=typeOf(parameterName,arg.token());
                    if(arg.value().platformNullable && !expected.nullable())
                        fail(arg.token(),"ИРК-NULL-0003","Java platform-аргумент требует nullable-параметр");
                    if(!assignable(actual,expected) || (expected.base()==Type.OBJECT &&
                        !classesCompatible(arg.value().className,canonicalClass(parameterName,arg.token()))) ||
                        !genericAssignable(arg.value(),typeSignature(parameterName),arg.token()))
                        fail(arg.token(),"ИРК-ТИП-0601","Несовместимый тип параметра конструктора");
                }
                for(int i=0;i<count;i++)if(!used[i] && constructor.syntax.parameters.get(i).defaultValue==null)
                    fail(obj.token,"ИРК-ФУН-0006","Отсутствует обязательный параметр конструктора: "+constructor.syntax.parameters.get(i).name);
                obj.target=constructor;
                obj.invocation=planInvocation(constructor,obj.arguments,mapping);
            }
            expr.type=Type.OBJECT; expr.className=cls.syntax.name;expr.genericType=typeSignature(obj.name); return Type.OBJECT;
        }
        if (expr instanceof Ast.Member member) {
            if(member.name.equals("размер") && !member.safe) {
                Type collection=expr(member.object);
                if(collection.nullable())fail(member.token,"ИРК-NULL-0001","Обращение к nullable-коллекции требует проверки на пусто");
                String signature=member.object.genericType;
                if(signature!=null && GenericTypes.parse(signature).collection()) {
                    member.collectionSizeProperty=true;
                    expr.type=Type.INT;
                    return Type.INT;
                }
                Class<?> maybeArray=interop.load(member.object.className==null?"":member.object.className);
                if(maybeArray!=null && maybeArray.isArray()) {
                    if(member.object.platformNullable)
                        fail(member.token,"ИРК-NULL-0001","Java-массив может быть пусто; используйте проверить_не_пусто");
                    member.javaArrayLength=true;
                    expr.type=Type.INT;
                    return Type.INT;
                }
            }
            ClassSymbol staticOwner=classReceiver(member.object);
            boolean staticJava = false;
            Class<?> receiverClass = null;
            if (staticOwner==null && member.object instanceof Ast.Name name && lookupIfPresent(name.name)==null &&
                (currentClass==null || resolveField(currentClass,name.name)==null)) {
                receiverClass=javaClass(name.name,name.token);
                if(receiverClass!=null){name.javaClass=receiverClass.getName();name.type=Type.OBJECT;name.className=name.javaClass;staticJava=true;}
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
                    receiverClass.isAssignableFrom(currentClass.externalParent) &&
                    (member.object instanceof Ast.Name name && (name.name.equals("это") || name.name.equals("родитель"))))
                    member.javaField=interop.inheritedProtectedField(receiverClass,member.name,false);
                if(member.javaField==null || !JavaInterop.supported(member.javaField.result()))
                    fail(member.token,"ИРК-JVM-0002","Нет доступного Java-поля: "+member.name);
                expr.type=JavaInterop.type(member.javaField.result());
                if(member.safe && expr.type!=Type.VOID) expr.type=expr.type.asNullable();
                expr.className=expr.type.base()==Type.OBJECT?member.javaField.result().getName():null;
                expr.platformNullable=!member.javaField.result().isPrimitive() && !member.safe;
                if(!member.javaField.result().isPrimitive()) {
                    JavaInterop.Nullness nullness=interop.fieldNullness(member.javaField);
                    if(nullness==JavaInterop.Nullness.NULLABLE) {
                        expr.type=expr.type.asNullable();expr.platformNullable=false;
                    } else if(nullness==JavaInterop.Nullness.NONNULL)expr.platformNullable=false;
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
            if (!canAccess(field.ownerClass,field.publicAccess,field.protectedAccess,member.object))
                fail(member.token, "ИРК-ДОСТ-0001", "Поле приватное: " + member.name);
            member.field=field;
            java.util.Map<String,String> binding=inheritedBindings(member.object.genericType,
                    classes.get(member.object.className),classes.get(field.ownerClass),member.token);
            String resolvedType=substitute(field.syntax.declaredType,binding);
            expr.type=resolvedType==null?field.type:typeOf(resolvedType,member.token);
            if(member.safe)expr.type=expr.type.asNullable();
            expr.className=expr.type.base()==Type.OBJECT?canonicalClass(resolvedType,member.token):null;
            expr.genericType=typeSignature(resolvedType);return expr.type;
        }
        if (expr instanceof Ast.MethodCall call) {
            ClassSymbol staticOwner=classReceiver(call.object);
            boolean staticJava=false;
            Class<?> receiverClass=null;
            if (staticOwner==null && call.object instanceof Ast.Name name && lookupIfPresent(name.name)==null &&
                (currentClass==null || resolveField(currentClass,name.name)==null)) {
                receiverClass=javaClass(name.name,name.token);
                if(receiverClass!=null){name.javaClass=receiverClass.getName();name.type=Type.OBJECT;name.className=name.javaClass;staticJava=true;}
            }
            Type receiver = (staticJava || staticOwner!=null) ? Type.OBJECT : expr(call.object);
            if(!staticJava && staticOwner==null && (receiver.base()==Type.OBJECT || receiver.base()==Type.STRING))
                receiverClass=interop.load(receiver.base()==Type.STRING ? "java.lang.String" : call.object.className==null ? "" : call.object.className);
            if(receiver.nullable() && !call.safe) fail(call.token,"ИРК-NULL-0001","Для nullable-объекта используйте ?. либо проверку на пусто");
            if(receiverClass==null && staticOwner==null && call.object.className!=null) {
                ClassSymbol declaredOwn=ownClassSilent(call.object.className);
                if(declaredOwn!=null && declaredOwn.externalParent!=null && resolveMethods(declaredOwn,call.name).isEmpty())
                    receiverClass=declaredOwn.externalParent;
            }
            if(receiverClass!=null && receiverClass.isArray() && call.indexSyntax) {
                if(call.object.platformNullable)
                    fail(call.token,"ИРК-NULL-0001","Java-массив может быть пусто; используйте проверить_не_пусто");
                if(call.arguments.size()!=1 || call.arguments.getFirst().name()!=null ||
                   expr(call.arguments.getFirst().value())!=Type.INT)
                    fail(call.token,"ИРК-ТИП-0601","Индекс Java-массива должен быть целым");
                call.javaArrayComponent=receiverClass.getComponentType();
                expr.type=JavaInterop.type(call.javaArrayComponent);
                expr.className=expr.type.base()==Type.OBJECT?call.javaArrayComponent.getName():null;
                expr.platformNullable=!call.javaArrayComponent.isPrimitive();
                return expr.type;
            }
            if(receiverClass!=null) {
                if(staticJava && call.safe)fail(call.token,"ИРК-NULL-0004","?. неприменим к статическому Java-вызову");
                List<Type> types=new ArrayList<>();List<String> names=new ArrayList<>();
                for(Ast.Argument argument:call.arguments) {
                    if(argument.name()!=null) fail(argument.token(),"ИРК-JVM-0002","Именованные аргументы Java-методов не поддерживаются");
                    types.add(expr(argument.value()));names.add(argument.value().className);
                }
                CollectionResult collectionResult=null;
                if(!staticJava && call.object.genericType!=null && GenericTypes.parse(call.object.genericType).collection()) {
                    collectionResult=collectionCall(call,call.object.genericType);
                    if(collectionResult==null)fail(call.token,"ИРК-ОБОБ-0002","Неизвестный метод типизированной коллекции: "+call.name);
                }
                final Class<?> javaOwner=receiverClass; final boolean javaStatic=staticJava;
                call.javaMethod=resolveJava(call.token,()->interop.method(javaOwner,call.name,javaStatic,types,names));
                if(call.javaMethod==null && !javaStatic && currentClass!=null && currentClass.externalParent!=null &&
                    javaOwner.isAssignableFrom(currentClass.externalParent) &&
                    (call.object instanceof Ast.Name name && (name.name.equals("это") || name.name.equals("родитель"))))
                    call.javaMethod=resolveJava(call.token,()->interop.inheritedProtectedMethod(javaOwner,call.name,types,names));
                if(call.javaMethod==null || !call.javaMethod.supportedArguments() ||
                    !JavaInterop.supported(call.javaMethod.result()))
                    fail(call.token,"ИРК-JVM-0002","Нет поддерживаемого Java-метода: "+receiverClass.getName()+"."+call.name);
                for(int i=0;i<call.arguments.size();i++) {
                    Ast.Expr actual=call.arguments.get(i).value();
                    if(interop.parameterNullness(call.javaMethod,i)==JavaInterop.Nullness.NONNULL &&
                        (actual.type==Type.NULL || actual.type.nullable() || actual.platformNullable))
                        fail(actual.token,"ИРК-NULL-0003","Аргумент Java-параметра с @NonNull/@NullMarked может быть пустым: "+call.name);
                    // Java parameterized types carry constraints that disappear from JVM descriptors.
                    // Enforce known type arguments before invoking the erased Java method.
                    Ast.Expr argument=call.arguments.get(i).value();
                    if(!javaParameterizedArgumentCompatible(argument,call.javaMethod.genericArgumentType(i)))
                        fail(argument.token,"ИРК-ОБОБ-0001","Несовместимый Java generic-аргумент: "+
                            argument.genericType+" не удовлетворяет "+call.javaMethod.genericArgumentType(i).getTypeName());
                    String expectedJavaGeneric=resolvedJavaGeneric(call.javaMethod.genericArgumentType(i),
                        javaOwner,call.object.genericType);
                    if(expectedJavaGeneric==null)continue;
                    Type expected=typeOf(expectedJavaGeneric,call.token);
                    if(!assignable(argument.type,expected) ||
                        (expected.base()==Type.OBJECT && !classesCompatible(argument.className,canonicalClass(expectedJavaGeneric,call.token))) ||
                        !genericAssignable(argument,typeSignature(expectedJavaGeneric),argument.token))
                        fail(argument.token,"ИРК-ОБОБ-0001","Java generic-параметр требует "+expectedJavaGeneric);
                }
                expr.type=JavaInterop.type(call.javaMethod.result());
                if(call.safe && expr.type!=Type.VOID) expr.type=expr.type.asNullable();
                expr.className=expr.type.base()==Type.OBJECT ? call.javaMethod.result().getName():null;
                expr.platformNullable=collectionResult==null && !call.javaMethod.result().isPrimitive() && !call.safe;
                if(call.javaMethod.owner().startsWith("иркут/время/") ||
                   call.javaMethod.owner().equals("иркут/файлы/Файлы") ||
                   call.javaMethod.owner().equals("иркут/текст/Текст") ||
                   call.javaMethod.owner().equals("иркут/основа/Аргументы"))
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
                String javaGenericReturn=resolvedJavaGeneric(call.javaMethod.genericResult(),javaOwner,call.object.genericType);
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
                Type actual=expr(arg.value());
                if(actual==Type.VOID)fail(arg.token(),"ИРК-ТИП-0601","Аргумент не может быть ничего");
                args.add(actual);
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
                    String formal=substitute(candidate.syntax.parameters.get(at).typeName,ownerBindings);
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
            if(chosen.returnType==null) ensureAnalyzed(chosen);
            if(!canAccess(chosen.ownerClass,chosen.publicAccess,chosen.protectedAccess,call.object))
                fail(call.token,"ИРК-ДОСТ-0001","Метод приватный: "+call.name);
            if(call.object instanceof Ast.Name obj && obj.name.equals("родитель") && chosen.syntax.abstractMethod)
                fail(call.token,"ИРК-ООП-0002","Нельзя вызвать абстрактный метод через родитель: "+call.name);
            call.target=chosen;
            call.invocation=planInvocation(chosen,call.arguments,chosenMapping);
            String returnName=substitute(chosen.syntax.declaredReturnType,chosenBindings);
            expr.type=returnName==null?chosen.returnType:typeOf(returnName,call.token);
            if(call.safe && expr.type!=Type.VOID)expr.type=expr.type.asNullable();
            expr.className=expr.type.base()==Type.OBJECT?canonicalClass(returnName==null?chosen.returnClass:returnName,call.token):null;
            expr.genericType=typeSignature(returnName); return expr.type;
        }
        if (expr instanceof Ast.Call call) {
            Type castTarget = switch(call.name) {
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
                if(!actual.numeric() && actual!=Type.STRING)
                    fail(call.token,"ИРК-ТИП-0601","Числовое преобразование требует число или строку");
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
                Type actual = expr(argument.value());
                if (actual == Type.VOID) fail(argument.token(), "ИРК-ТИП-0601", "Аргумент не может иметь тип ничего");
                args.add(actual);
            }
            Symbol callee = lookupIfPresent(call.name);
            if(callee!=null) {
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
                    String formal=candidate.syntax.parameters.get(idx).typeName;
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
            if (selected.returnType == null) ensureAnalyzed(selected);
            if(!satisfiesBounds(selected.syntax.typeParameters,selected.syntax.typeBounds,selectedBindings,call.token))
                fail(call.token,"ИРК-ОБОБ-0004","Аргументы не удовлетворяют ограничениям функции: "+call.name);
            call.target = selected;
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
            String resolvedReturn=substitute(selected.syntax.declaredReturnType,selectedBindings);
            expr.type=resolvedReturn==null?selected.returnType:typeOf(resolvedReturn,call.token);
            expr.className=expr.type.base()==Type.OBJECT?canonicalClass(resolvedReturn==null?selected.returnClass:resolvedReturn,call.token):null;
            expr.genericType=resolvedReturn==null?selected.genericReturn:typeSignature(resolvedReturn);
            return expr.type;
        }
        if (expr instanceof Ast.Literal literal) {
            Type type;
            if (literal.value == null) type = Type.NULL;
            else if (literal.value instanceof Boolean) type = Type.BOOL;
            else if (literal.value instanceof String) type = Type.STRING;
            else if (literal.value instanceof Double value) {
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
                if(!canAccess(name.field.ownerClass,name.field.publicAccess,name.field.protectedAccess,null))
                    fail(name.token,"ИРК-ДОСТ-0001","Поле родителя приватное: "+name.name);
                expr.type=name.field.type; expr.className=name.field.className;expr.genericType=name.field.genericType; return expr.type;
            }
            Class<?> external=javaClass(name.name,name.token);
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
            } else {
                if (!operand.numeric()) fail(unary.token, "ИРК-ТИП-0601", "Унарный оператор требует число");
                expr.type = operand;
            }
            return expr.type;
        }
        Ast.Binary binary = (Ast.Binary) expr;
        Type left = expr(binary.left), right = expr(binary.right);
        if (left == Type.VOID || right == Type.VOID)
            fail(binary.token, "ИРК-ТИП-0601", "Значение типа ничего нельзя использовать в выражении");
        String op = binary.operator;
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
            if (left != right && !(left.numeric() && right.numeric() && commonNumber(left, right) != null)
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
        if (!a.numeric() || !b.numeric()) return null;
        if (a == b) return a;
        if (a == Type.INT && b == Type.LONG || a == Type.LONG && b == Type.INT) return Type.LONG;
        if (a == Type.INT && b == Type.DOUBLE || a == Type.DOUBLE && b == Type.INT) return Type.DOUBLE;
        if (a == Type.FLOAT && b == Type.DOUBLE || a == Type.DOUBLE && b == Type.FLOAT) return Type.DOUBLE;
        return null;
    }

    public static boolean assignable(Type source, Type target) {
        return source == target || source == Type.INT && (target == Type.LONG || target == Type.DOUBLE)
               || source == Type.FLOAT && target == Type.DOUBLE
               || target.nullable() && (source==Type.NULL || assignable(source,target.base()));
    }

    private static String inferredType(Ast.Expr value) {
        if(value.genericType!=null)return value.genericType;
        String result=switch(value.type.base()) {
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
    private String resolvedJavaGeneric(java.lang.reflect.Type generic,Class<?> receiver,String receiverGeneric) {
        // Preserve generic arguments on Java method results such as List<Integer>.
        // Without this information, a later call through List<? extends Number>
        // would see only erased java.util.List and could not be type-checked.
        if(generic instanceof java.lang.reflect.ParameterizedType)
            return javaGenericReference(generic,java.util.Map.of());
        if(!(generic instanceof java.lang.reflect.TypeVariable<?> variable) ||
           !(variable.getGenericDeclaration() instanceof Class<?> declaration))return null;
        java.util.Map<String,String> substitutions=new java.util.LinkedHashMap<>();
        if(receiverGeneric!=null) {
            GenericTypes.Reference actual;
            try {actual=GenericTypes.parse(receiverGeneric);}catch(IllegalArgumentException ignored){return null;}
            Class<?> owner=interop.load(actual.name());
            if(owner==null)try {owner=interop.resolve(actual.name(),importsNow());}
                catch(IllegalArgumentException ignored){owner=null;}
            if(owner==receiver && owner.getTypeParameters().length==actual.args().size())
                for(int i=0;i<actual.args().size();i++)
                    substitutions.put(owner.getTypeParameters()[i].getName(),actual.args().get(i).canonical());
        }
        return resolveInheritedJavaVariable(receiver,substitutions,declaration,variable.getName(),new java.util.HashSet<>());
    }
    private String resolveInheritedJavaVariable(Class<?> current,java.util.Map<String,String> bindings,
                                                Class<?> declaration,String variable,java.util.Set<Class<?>> visited) {
        if(current==null || !visited.add(current))return null;
        if(current==declaration)return bindings.get(variable);
        java.util.List<java.lang.reflect.Type> supers=new java.util.ArrayList<>();
        if(current.getGenericSuperclass()!=null)supers.add(current.getGenericSuperclass());
        supers.addAll(java.util.List.of(current.getGenericInterfaces()));
        for(java.lang.reflect.Type parent:supers) {
            Class<?> raw;
            java.lang.reflect.Type[] args;
            if(parent instanceof java.lang.reflect.ParameterizedType parametrized &&
               parametrized.getRawType() instanceof Class<?> javaClass) {
                raw=javaClass;args=parametrized.getActualTypeArguments();
            } else if(parent instanceof Class<?> javaClass) {
                raw=javaClass;args=new java.lang.reflect.Type[0];
            } else continue;
            if(!declaration.isAssignableFrom(raw))continue;
            java.util.Map<String,String> inherited=new java.util.LinkedHashMap<>();
            java.lang.reflect.TypeVariable<?>[] params=raw.getTypeParameters();
            for(int i=0;i<params.length && i<args.length;i++) {
                String replacement=javaGenericReference(args[i],bindings);
                if(replacement!=null)inherited.put(params[i].getName(),replacement);
            }
            String resolved=resolveInheritedJavaVariable(raw,inherited,declaration,variable,visited);
            if(resolved!=null)return resolved;
        }
        return null;
    }
    private String javaGenericReference(java.lang.reflect.Type type,java.util.Map<String,String> bindings) {
        if(type instanceof java.lang.reflect.TypeVariable<?> variable)return bindings.get(variable.getName());
        if(type instanceof Class<?> cls) {
            if(cls==String.class)return "строка";
            if(cls==Integer.class)return "java.lang.Integer";
            if(cls==Long.class)return "java.lang.Long";
            if(cls==Double.class)return "java.lang.Double";
            if(cls==Float.class)return "java.lang.Float";
            if(cls==Boolean.class)return "java.lang.Boolean";
            if(cls.isPrimitive())return switch(cls.getName()) {
                case "int"->"целое32";case "long"->"целое64";case "float"->"дробное32";
                case "double"->"дробное64";case "boolean"->"логическое";default->null;
            };
            return cls.getName();
        }
        if(type instanceof java.lang.reflect.ParameterizedType parameterized &&
           parameterized.getRawType() instanceof Class<?> raw) {
            java.util.List<String> args=new java.util.ArrayList<>();
            for(java.lang.reflect.Type arg:parameterized.getActualTypeArguments()) {
                String resolved=javaGenericReference(arg,bindings);
                if(resolved==null)return null;
                args.add(resolved);
            }
            return raw.getName()+"<"+String.join(",",args)+">";
        }
        return null;
    }
    // Check known Java type arguments recursively. Java generics are invariant except
    // at explicit wildcard positions. Raw/untracked arguments remain unchecked, as in Java.
    private boolean javaParameterizedArgumentCompatible(Ast.Expr argument,java.lang.reflect.Type required) {
        if(!(required instanceof java.lang.reflect.ParameterizedType) || argument.genericType==null)return true;
        GenericTypes.Reference actual;
        try {actual=GenericTypes.parse(argument.genericType);}
        catch(IllegalArgumentException error){return false;}
        return matchesJavaGeneric(actual,required);
    }
    private Class<?> genericJavaClass(String name) {
        return switch(name) {
            case "строка" -> String.class;
            case "целое32" -> Integer.class;
            case "целое64" -> Long.class;
            case "дробное32" -> Float.class;
            case "дробное64" -> Double.class;
            case "логическое" -> Boolean.class;
            default -> interop.load(name);
        };
    }
    private boolean matchesJavaGeneric(GenericTypes.Reference actual,java.lang.reflect.Type required) {
        if(required instanceof java.lang.reflect.WildcardType wildcard) {
            Class<?> given=genericJavaClass(actual.name());
            if(given==null)return false;
            for(java.lang.reflect.Type upper:wildcard.getUpperBounds()) {
                if(upper instanceof Class<?> expected && !expected.isAssignableFrom(given))return false;
                if(upper instanceof java.lang.reflect.ParameterizedType && !matchesJavaGeneric(actual,upper))return false;
            }
            for(java.lang.reflect.Type lower:wildcard.getLowerBounds()) {
                if(lower instanceof Class<?> expected && !given.isAssignableFrom(expected))return false;
                if(lower instanceof java.lang.reflect.ParameterizedType && !matchesJavaGeneric(actual,lower))return false;
            }
            return true;
        }
        if(required instanceof java.lang.reflect.TypeVariable<?> variable) {
            for(java.lang.reflect.Type bound:variable.getBounds())
                if(!matchesJavaGeneric(actual,new SimpleUpperBoundWildcard(bound)))return false;
            return true;
        }
        if(required instanceof java.lang.reflect.ParameterizedType parameterized) {
            if(!(parameterized.getRawType() instanceof Class<?> raw))return false;
            Class<?> given=genericJavaClass(actual.name());
            if(given==null || !raw.isAssignableFrom(given))return false;
            if(given!=raw) {
                // Project subclass generic arguments onto the declared Java interface
                // (e.g. ArrayList<Integer> -> List<Integer>).
                GenericTypes.Reference projected=projectJavaGeneric(actual,given,raw,new java.util.HashSet<>());
                if(projected==null)return false;
                actual=projected;
            }
            java.lang.reflect.Type[] expected=parameterized.getActualTypeArguments();
            if(expected.length!=actual.args().size())return false;
            for(int i=0;i<expected.length;i++)
                if(!matchesJavaGeneric(actual.args().get(i),expected[i]))return false;
            return true;
        }
        if(required instanceof Class<?> cls) {
            Class<?> given=genericJavaClass(actual.name());
            return given==cls && actual.args().isEmpty();
        }
        return false;
    }
    private GenericTypes.Reference projectJavaGeneric(GenericTypes.Reference actual,Class<?> owner,
                                                       Class<?> requested,java.util.Set<Class<?>> visited) {
        if(owner==requested)return actual;
        if(!visited.add(owner))return null;
        java.util.Map<String,String> bindings=new java.util.LinkedHashMap<>();
        java.lang.reflect.TypeVariable<?>[] ownerVars=owner.getTypeParameters();
        for(int i=0;i<ownerVars.length && i<actual.args().size();i++)
            bindings.put(ownerVars[i].getName(),actual.args().get(i).canonical());
        java.util.List<java.lang.reflect.Type> parents=new java.util.ArrayList<>();
        if(owner.getGenericSuperclass()!=null)parents.add(owner.getGenericSuperclass());
        parents.addAll(java.util.List.of(owner.getGenericInterfaces()));
        for(java.lang.reflect.Type parent:parents) {
            Class<?> raw;
            java.lang.reflect.Type[] args;
            if(parent instanceof java.lang.reflect.ParameterizedType parameterized &&
               parameterized.getRawType() instanceof Class<?> rawClass) {
                raw=rawClass;args=parameterized.getActualTypeArguments();
            } else if(parent instanceof Class<?> rawClass) {
                raw=rawClass;args=new java.lang.reflect.Type[0];
            } else continue;
            if(!requested.isAssignableFrom(raw))continue;
            java.util.List<GenericTypes.Reference> projectedArgs=new java.util.ArrayList<>();
            boolean complete=true;
            for(java.lang.reflect.Type argument:args) {
                String resolved=javaGenericReference(argument,bindings);
                if(resolved==null) {complete=false;break;}
                try {projectedArgs.add(GenericTypes.parse(resolved));}
                catch(IllegalArgumentException exception){complete=false;break;}
            }
            if(!complete)continue;
            GenericTypes.Reference ancestor=new GenericTypes.Reference(raw.getName(),projectedArgs,false);
            GenericTypes.Reference projected=projectJavaGeneric(ancestor,raw,requested,visited);
            if(projected!=null)return projected;
        }
        return null;
    }

    private record SimpleUpperBoundWildcard(java.lang.reflect.Type upper) implements java.lang.reflect.WildcardType {
        @Override public java.lang.reflect.Type[] getUpperBounds(){return new java.lang.reflect.Type[]{upper};}
        @Override public java.lang.reflect.Type[] getLowerBounds(){return new java.lang.reflect.Type[0];}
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
        if(!left.name().equals(right.name()) || left.args().size()!=right.args().size())return false;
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
        ClassSymbol declared=ownClassSilent(expected.name());
        if(concrete==null || declared==null || declared.syntax.typeParameters.size()!=expected.args().size())return false;
        java.util.Map<String,String> bindings=inheritedBindings(expression.genericType,concrete,declared,token);
        for(int i=0;i<expected.args().size();i++) {
            String variable=declared.syntax.typeParameters.get(i);
            if(!expected.args().get(i).canonical().equals(bindings.get(variable)))return false;
        }
        return true;
    }
    private static boolean genericCompatible(String actual,String required) {
        return required==null || actual!=null && actual.equals(required);
    }
    private void checkGeneric(Token token,String actual,String required,Type actualType) {
        if(actualType!=Type.NULL && !genericCompatible(actual,required))
            fail(token,"ИРК-ОБОБ-0001","Несовместимые параметры коллекций: "+actual+" и "+required);
    }

    private Type typeOf(String text, Token token) {
        if(java.util.Set.of("()->ничего","()->целое32","(целое32)->ничего","(целое32,целое32)->целое32").contains(text))
            return Type.OBJECT;
        if(text.endsWith("[]") || text.endsWith("[]?")) {
            String element=text.endsWith("?")?text.substring(0,text.length()-3):text.substring(0,text.length()-2);
            Type base=typeOf(element,token);
            if(base==Type.VOID || base.nullable() && base.base().numeric())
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
            Class<?> external=javaClass(generic.name(),token);
            if(external==null || external.getTypeParameters().length!=generic.args().size())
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

    private Symbol lookup(String name, Token token) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Symbol symbol = scopes.get(i).get(name);
            if (symbol != null) return symbol;
        }
        throw new DiagnosticException("ИРК-ИМЯ-0001", sourceNow(), token.startByte(), token.endByte(), token.line(), token.column(), token.endLine(), token.endColumn(), "Неизвестное имя: " + name);
    }

    private void fail(Token token, String code, String message) {
        throw new DiagnosticException(code, sourceNow(), token.startByte(), token.endByte(), token.line(), token.column(), token.endLine(), token.endColumn(), message);
    }
}
