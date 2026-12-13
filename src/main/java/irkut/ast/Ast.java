package irkut.ast;

import irkut.lexer.Token;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.FunctionSymbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.List;

public final class Ast {
    private Ast() {}

    public record Program(String module, List<String> imports, List<Stmt> statements) {
        public Program(String module, List<Stmt> statements) { this(module, List.of(), statements); }
    }

    public record AnnotationUse(Token token,String typeName,java.util.Map<String,Object> values) {}

    public sealed interface Stmt permits Var, Assign, MemberAssign, Print, If, While, Block, Function, Klass, Return, ExpressionStmt, SuperCall, ThisCall, IndexAssign, ForRange, ForEach, Break, Continue, Throw, TryCatch, Using, WhenStmt {}

    public record EnumEntry(Token token, String name, List<Argument> arguments) {
        public EnumEntry { arguments = List.copyOf(arguments); }
    }

    public static final class Klass implements Stmt {
        public final Token token;
        public String name;
        public List<AnnotationUse> annotations=List.of();
        public List<String> typeParameters = List.of();
        public java.util.Map<String,String> typeBounds = java.util.Map.of();
        public java.util.Map<String,String> resolvedBounds = java.util.Map.of();
        public String module = "";
        public String sourceFile;
        public List<String> imports = List.of();
        public final List<Field> fields;
        public final List<Function> methods;
        public final Function constructor;
        public final List<Function> constructors;
        public final String parent;
        public final List<String> interfaces;
        public final boolean interfaceType;
        public final boolean abstractType;
        public final boolean finalType;
        public boolean enumType;
        public boolean valueType;
        public boolean denseType;
        public String denseLayout;
        public boolean anonymousType;
        public List<EnumEntry> enumEntries = List.of();
        public final java.util.List<Klass> nestedTypes = new java.util.ArrayList<>();
        public String enclosingName;
        public boolean publicAccess = true;
        public boolean protectedAccess;
        public boolean moduleInternal;
        public Klass(Token token, String name, List<Field> fields, List<Function> methods, Function constructor,
                     String parent, List<String> interfaces, boolean interfaceType, boolean abstractType, boolean finalType) {
            this(token, name, fields, methods, constructor == null ? List.of() : List.of(constructor),
                    parent, interfaces, interfaceType, abstractType, finalType);
        }
        public Klass(Token token, String name, List<Field> fields, List<Function> methods, List<Function> constructors,
                     String parent, List<String> interfaces, boolean interfaceType, boolean abstractType, boolean finalType) {
            this.token = token; this.name = name;
            this.fields = List.copyOf(fields); this.methods = List.copyOf(methods);
            this.constructors = List.copyOf(constructors);
            this.constructor = this.constructors.isEmpty() ? null : this.constructors.getFirst();
            this.parent = parent; this.interfaces = List.copyOf(interfaces);
            this.interfaceType = interfaceType; this.abstractType = abstractType; this.finalType = finalType;
        }
    }
    public static final class Field {
        public List<AnnotationUse> annotations=List.of();
        public final Token token;
        public final String name;
        public final boolean property;
        public final boolean mutable;
        public final String declaredType;
        public final Expr init;
        public irkut.semantic.SemanticAnalyzer.FieldSymbol symbol;
        public Function getter;
        public Function setter;
        public boolean publicAccess;
        public boolean protectedAccess;
        public boolean moduleInternal;
        public boolean staticMember;
        public boolean valueComponent;
        public boolean denseComponent;
        public boolean computed() { return getter != null || setter != null; }
        public Field(Token token, String name, boolean property, boolean mutable, String declaredType, Expr init) {
            this.token = token; this.name = name; this.property = property; this.mutable = mutable;
            this.declaredType = declaredType; this.init = init;
        }
    }
    public static final class MemberAssign implements Stmt {
        public final Token token;
        public final Member member;
        public IndexAssign denseAssignment;
        public final String operator;
        public final Expr value;
        public MemberAssign(Token token, Member member, String operator, Expr value) {
            this.token = token; this.member = member; this.operator = operator; this.value = value;
        }
    }
    public record NativeSpec(String library, String symbol, boolean critical, boolean borrowed, boolean globalPointer, int pointerSource, boolean criticalSpecified) {}

    public static final class Function implements Stmt {
        public NativeSpec nativeSpec;
        public List<AnnotationUse> annotations=List.of();
        public final Token token;
        public final String name;
        public List<String> typeParameters = List.of();
        public java.util.Map<String,String> typeBounds = java.util.Map.of();
        public java.util.Map<String,String> resolvedBounds = java.util.Map.of();
        public String module = "";
        public String sourceFile;
        public List<String> imports = List.of();
        public final List<Parameter> parameters;
        public final String declaredReturnType;
        public final Block body;
        public final Expr expressionBody;
        public FunctionSymbol symbol;
        public String ownerClass;
        public boolean constructor;
        public boolean abstractMethod;
        public boolean finalMethod;
        public boolean tailRequired;
        public boolean inlineRequired;
        public boolean overrideMethod;
        public boolean publicAccess = true;
        public boolean protectedAccess;
        public boolean moduleInternal;
        public boolean staticMember;
        public boolean valueConstructor;
        public Function(Token token, String name, List<Parameter> parameters, String declaredReturnType, Block body, Expr expressionBody) {
            this.token = token;
            this.name = name;
            this.parameters = List.copyOf(parameters);
            this.declaredReturnType = declaredReturnType;
            this.body = body;
            this.expressionBody = expressionBody;
        }
    }

    public static final class Parameter {
        public List<AnnotationUse> annotations=List.of();
        public final Token token;
        public final String name;
        public final String typeName;
        public final Expr defaultValue;
        public Symbol symbol;
        public String resolvedTypeName;
        public Parameter(Token token, String name, String typeName, Expr defaultValue) {
            this.token = token;
            this.name = name;
            this.typeName = typeName;
            this.defaultValue = defaultValue;
        }
    }

    public static final class IndexAssign implements Stmt {
        public final Token token;
        public final Expr receiver;
        public final Expr index;
        public final String operator;
        public final Expr value;
        public MethodCall lowered;
        public MethodCall getterCall;
        public irkut.interop.JavaInterop.JavaType javaArrayComponent;
        public Symbol receiverTemp;
        public Symbol indexTemp;
        public Symbol valueTemp;
        public IndexAssign(Token token,Expr receiver,Expr index,Expr value) {
            this(token,receiver,index,"=",value);
        }
        public IndexAssign(Token token,Expr receiver,Expr index,String operator,Expr value) {
            this.token=token;this.receiver=receiver;this.index=index;this.operator=operator;this.value=value;
        }
    }
    public static final class ForRange implements Stmt {
        public final Token token;
        public final String name;
        public final Expr first;
        public final Expr last;
        public final Block body;
        public Symbol variable;
        public Symbol limit;
        public ForRange(Token token, String name, Expr first, Expr last, Block body) {
            this.token=token;this.name=name;this.first=first;this.last=last;this.body=body;
        }
    }
    public static final class ForEach implements Stmt {
        public final Token token;
        public final String name;
        public final Expr collection;
        public final Block body;
        public Symbol variable;
        public Symbol iterator;
        // Index for direct iteration over Irkut or Java arrays; absent for generic Iterable loops.
        public Symbol index;
        public irkut.interop.JavaInterop.JavaType javaArrayComponent;
        public String irkutArrayElementClass;
        public ForEach(Token token,String name,Expr collection,Block body) {
            this.token=token;this.name=name;this.collection=collection;this.body=body;
        }
    }
    public record Throw(Token token, Expr value) implements Stmt {}
    public static final class TryCatch implements Stmt {
        public final Token token;
        public final Block body;
        public final List<Catch> catches;
        public final Block finallyBlock;
        public Symbol exceptionTemp;
        public Symbol closeExceptionTemp;
        public boolean resourceCleanup;
        public TryCatch(Token token,Block body,List<Catch> catches) { this(token,body,catches,null); }
        public TryCatch(Token token,Block body,List<Catch> catches,Block finallyBlock) {
            this.token=token;this.body=body;this.catches=List.copyOf(catches);this.finallyBlock=finallyBlock;
        }
    }
    public static final class Catch {
        public final Token token;
        public final String name;
        public final String typeName;
        public final Block body;
        public Symbol symbol;
        public String jvmClass;
        public Catch(Token token,String name,String typeName,Block body) {
            this.token=token;this.name=name;this.typeName=typeName;this.body=body;
        }
    }
    public record Resource(Token token, String name, Expr initialValue) {}
    public static final class Using implements Stmt {
        public final Token token;
        public final List<Resource> resources;
        public final Block body;
        public Block lowered;
        public Using(Token token,List<Resource> resources,Block body) {
            this.token=token;this.resources=List.copyOf(resources);this.body=body;
        }
    }
    public record Break(Token token) implements Stmt {}
    public record Continue(Token token) implements Stmt {}
    public record Return(Token token, Expr value) implements Stmt {}
    public static final class SuperCall implements Stmt {
        public final Token token;
        public final List<Argument> arguments;
        public FunctionSymbol target;
        public irkut.ir.InvocationPlan invocation;
        public irkut.interop.JavaInterop.ResolvedConstructor javaConstructor;
        public SuperCall(Token token, List<Argument> arguments) {
            this.token = token;
            this.arguments = List.copyOf(arguments);
        }
        public Token token() { return token; }
        public List<Argument> arguments() { return arguments; }
    }
    public static final class ThisCall implements Stmt {
        public final Token token;
        public final List<Argument> arguments;
        public FunctionSymbol target;
        public irkut.ir.InvocationPlan invocation;
        public ThisCall(Token token, List<Argument> arguments) {
            this.token = token;
            this.arguments = List.copyOf(arguments);
        }
        public Token token() { return token; }
        public List<Argument> arguments() { return arguments; }
    }
    public static final class WhenPattern {
        public final Token token;
        public final boolean typeCheck;
        public final String targetType;
        public final Expr value;
        public String jvmInternal;
        public Type targetSemanticType;
        public boolean alwaysFalse;
        public boolean alwaysTrue;
        public WhenPattern(Token token, Expr value) {
            this.token = token; this.typeCheck = false; this.targetType = null; this.value = value;
        }
        public WhenPattern(Token token, String targetType) {
            this.token = token; this.typeCheck = true; this.targetType = targetType; this.value = null;
        }
    }
    public static final class WhenCase {
        public final Token token;
        public final List<WhenPattern> patterns;
        public final boolean isElse;
        public final Block blockBody;
        public final Expr exprBody;
        public WhenCase(Token token, List<WhenPattern> patterns, boolean isElse, Block blockBody, Expr exprBody) {
            this.token = token; this.patterns = List.copyOf(patterns); this.isElse = isElse;
            this.blockBody = blockBody; this.exprBody = exprBody;
        }
    }
    public static final class WhenStmt implements Stmt {
        public final Token token;
        public final Expr subject;
        public final List<WhenCase> cases;
        public Symbol subjectTemp;
        public WhenStmt(Token token, Expr subject, List<WhenCase> cases) {
            this.token = token; this.subject = subject; this.cases = List.copyOf(cases);
        }
    }
    public record ExpressionStmt(Token token, Expr value) implements Stmt {}


    public static final class Var implements Stmt {
        public final Token token;
        public final boolean mutable;
        public final String name;
        public final String declaredType;
        public final Expr init;
        public Symbol symbol;
        public Var(Token token, boolean mutable, String name, String declaredType, Expr init) {
            this.token = token;
            this.mutable = mutable;
            this.name = name;
            this.declaredType = declaredType;
            this.init = init;
        }
    }

    public static final class Assign implements Stmt {
        public final Token token;
        public final String name;
        public final String operator;
        public final Expr value;
        public Symbol symbol;
        public irkut.semantic.SemanticAnalyzer.FieldSymbol field;
        public Assign(Token token, String name, String operator, Expr value) {
            this.token = token;
            this.name = name;
            this.operator = operator;
            this.value = value;
        }
    }

    public record Print(Token token, Expr value, Expr end) implements Stmt {}
    public record If(Token token, Expr condition, Block thenBlock, Block elseBlock) implements Stmt {}
    public record While(Token token, Expr condition, Block body) implements Stmt {}
    public record Block(List<Stmt> statements) implements Stmt {}

    public abstract static sealed class Expr permits Literal, Interpolated, Name, Unary, Binary, Call, Lambda, NewObject, Member, MethodCall, ListLiteral, ClassLiteral, TypeTest, TypeCast, WhenExpr, AnonymousClass, MethodRef {
        public final Token token;
        public Type type;
        public String className;
        public boolean platformNullable;
        public boolean implicitPlatformCheck;
        public String genericType;
        public java.util.Map<String,String> typeBindings = java.util.Map.of();
        protected Expr(Token token) { this.token = token; }
    }
    public static final class WhenExpr extends Expr {
        public final Expr subject;
        public final List<WhenCase> cases;
        public Symbol subjectTemp;
        public WhenExpr(Token token, Expr subject, List<WhenCase> cases) {
            super(token); this.subject = subject; this.cases = List.copyOf(cases);
        }
    }
    public static final class AnonymousClass extends Expr {
        public final String superTypeName;
        public final List<Argument> superArguments;
        public final Klass klass;
        public List<Symbol> captures = List.of();
        public irkut.semantic.SemanticAnalyzer.ClassSymbol resolvedClass;
        public FunctionSymbol resolvedSuperCtor;
        public irkut.ir.InvocationPlan superInvocation;
        public irkut.interop.JavaInterop.ResolvedConstructor javaSuperConstructor;
        public AnonymousClass(Token token, String superTypeName, List<Argument> superArguments, Klass klass) {
            super(token);
            this.superTypeName = superTypeName;
            this.superArguments = List.copyOf(superArguments);
            this.klass = klass;
        }
    }
    public static final class MethodRef extends Expr {
        public final Expr receiver;
        public final String memberName;
        public final boolean constructorRef;
        public Lambda desugared;
        public Expr boundReceiverExpr;
        public Symbol boundReceiverTemp;
        public MethodRef(Token token, Expr receiver, String memberName, boolean constructorRef) {
            super(token);
            this.receiver = receiver;
            this.memberName = memberName;
            this.constructorRef = constructorRef;
        }
    }
    public static final class TypeTest extends Expr {
        public final Expr value;
        public final String targetType;
        public String jvmInternal;
        public Type targetSemanticType;
        public boolean alwaysFalse;
        public boolean alwaysTrue;
        public TypeTest(Token token, Expr value, String targetType) {
            super(token); this.value = value; this.targetType = targetType;
        }
    }
    public static final class TypeCast extends Expr {
        public final Expr value;
        public final String targetType;
        public final boolean safe;
        public String jvmInternal;
        public Type targetSemanticType;
        public boolean needsNullCheck;
        public boolean primitiveCast;
        public boolean unboxCast;
        public boolean boxCast;
        public boolean alwaysNull;
        public TypeCast(Token token, Expr value, String targetType, boolean safe) {
            super(token); this.value = value; this.targetType = targetType; this.safe = safe;
        }
    }
    public static final class ClassLiteral extends Expr {
        public final String typeName;
        public String jvmInternal;
        public String primitiveOwner;
        public ClassLiteral(Token token, String typeName) { super(token); this.typeName = typeName; }
    }
    public static final class ListLiteral extends Expr {
        public final List<Expr> items;
        public String expectedType;
        public ListLiteral(Token token,List<Expr> items) {super(token);this.items=List.copyOf(items);}
    }
    public static final class NewObject extends Expr {
        public final String name;
        public final List<Argument> arguments;
        public irkut.semantic.SemanticAnalyzer.FunctionSymbol target;
        public irkut.ir.InvocationPlan invocation;
        public irkut.interop.JavaInterop.ResolvedConstructor javaConstructor;
        public irkut.interop.JavaInterop.BinaryCallPlan binaryConstructorPlan;
        public String resolvedClass;
        public irkut.interop.JavaInterop.JavaType javaArrayComponent;
        public String irkutArrayElementClass;
        public NewObject(Token token, String name, List<Argument> arguments) {
            super(token); this.name = name; this.arguments = List.copyOf(arguments);
        }
    }
    public static final class Member extends Expr {
        public final Expr object;
        public final boolean safe;
        public final String name;
        public irkut.semantic.SemanticAnalyzer.FieldSymbol field;
        public irkut.interop.JavaInterop.ResolvedField javaField;
        public irkut.interop.JavaInterop.BinaryProperty binaryProperty;
        public MethodCall denseRead;
        public boolean collectionSizeProperty;
        public boolean javaArrayLength;
        public String classLiteralJvm;
        public String primitiveClassOwner;
        public Member(Token token, Expr object, String name) { this(token,object,name,false); }
        public Member(Token token, Expr object, String name, boolean safe) {
            super(token); this.object = object; this.name = name; this.safe=safe;
        }
    }
    public static final class MethodCall extends Expr {
        public final Expr object;
        public final boolean safe;
        public boolean indexSyntax;
        public MethodCall primitiveIndex;
        public boolean memoryTypeArgument;
        public irkut.interop.JavaInterop.JavaType javaArrayComponent;
        public final String name;
        public final List<Argument> arguments;
        public irkut.semantic.SemanticAnalyzer.FunctionSymbol target;
        public irkut.ir.InvocationPlan invocation;
        public irkut.interop.JavaInterop.ResolvedMethod javaMethod;
        public irkut.interop.JavaInterop.BinaryCallPlan binaryMethodPlan;
        public MethodCall(Token token, Expr object, String name, List<Argument> arguments) {this(token,object,name,arguments,false);}
        public MethodCall(Token token, Expr object, String name, List<Argument> arguments, boolean safe) {
            super(token); this.object = object; this.name = name; this.arguments = List.copyOf(arguments); this.safe=safe;
        }
    }
    public static final class Lambda extends Expr {
        public final String parameterName;
        public final String declaredParameterType;
        public final Expr body;
        public final List<Parameter> parameters;
        public final Block blockBody;
        public Type resultType;
        public String resultClass;
        public String resultGeneric;
        public String samInterface;
        public String samMethod;
        public String samDescriptor;
        public String instantiatedDescriptor;
        public List<String> samParamDescriptors = List.of();
        public String samReturnDescriptor;
        public boolean boxReturn;
        public irkut.interop.JavaInterop.JavaType boxReturnTarget;
        public boolean discardExpressionResult;
        public Symbol parameterSymbol;
        public Symbol returnTemp;
        public List<Symbol> locals = List.of();
        public List<Symbol> captures = List.of();
        public int maxLocals;
        public String generatedName;
        public Lambda(Token token, String parameterName, String declaredParameterType, Expr body) {
            this(token,List.of(new Parameter(token,parameterName,declaredParameterType,null)),body,null);
        }
        public Lambda(Token token,List<Parameter> parameters,Expr body,Block blockBody) {
            super(token);
            this.parameters=List.copyOf(parameters);
            this.parameterName=parameters.isEmpty()?null:parameters.getFirst().name;
            this.declaredParameterType=parameters.isEmpty()?null:parameters.getFirst().typeName;
            this.body=body;
            this.blockBody=blockBody;
        }
    }
    public record Argument(Token token, String name, Expr value) {}
    public static final class Call extends Expr {
        public boolean builtinReadLine;
        public boolean builtinCheckNotNull;
        public irkut.semantic.SemanticAnalyzer.Type builtinNumericCast;
        public final String name;
        public final List<Argument> arguments;
        public FunctionSymbol target;
        public irkut.ir.InvocationPlan invocation;
        public Symbol callee;
        public Call(Token token, String name, List<Argument> arguments) {
            super(token);
            this.name = name;
            this.arguments = List.copyOf(arguments);
        }
    }
    public static final class Interpolated extends Expr {
        public final List<Expr> parts;
        public Interpolated(Token token,List<Expr> parts){super(token);this.parts=List.copyOf(parts);}
    }
    public static final class Literal extends Expr {
        public final Object value;
        public Literal(Token token, Object value) { super(token); this.value = value; }
    }
    public static final class Name extends Expr {
        public final String name;
        public Symbol symbol;
        public irkut.semantic.SemanticAnalyzer.FieldSymbol field;
        public String javaClass;
        public String staticClass;
        public Name(Token token, String name) { super(token); this.name = name; }
    }
    public static final class Unary extends Expr {
        public final String operator;
        public final Expr value;
        public Unary(Token token, String operator, Expr value) { super(token); this.operator = operator; this.value = value; }
    }
    public static final class Binary extends Expr {
        public final Expr left;
        public final String operator;
        public final Expr right;
        public MethodCall libraryOperator;
        public Binary(Token token, Expr left, String operator, Expr right) {
            super(token); this.left = left; this.operator = operator; this.right = right;
        }
    }
}
