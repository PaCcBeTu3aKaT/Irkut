package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.ir.InvocationPlan;
import irkut.semantic.SemanticAnalyzer;
import java.util.List;

/**
 * Уровень 1 ИРК-IR: High-IR (HIR).
 * Полное, без потерь типизированное представление классов, функций,
 * областей памяти (использовать / регионы), выбора и аннотаций.
 */
public final class Hir {
    private Hir() {}

    public record Module(
        String moduleName,
        String sourceFile,
        String entryInternalName,
        boolean library,
        List<Function> topLevelFunctions,
        List<ClassDecl> classes,
        List<Stmt> topLevelStatements,
        Ast.Program sourceProgram,
        SemanticAnalyzer.Result semanticResult
    ) {}

    public record ClassDecl(
        String name,
        String internalName,
        String superInternalName,
        List<String> interfaceInternalNames,
        List<String> typeParameters,
        boolean isInterface,
        boolean isAbstract,
        boolean isFinal,
        boolean isEnum,
        boolean isModuleInternal,
        String layoutHint,
        List<FieldDecl> fields,
        List<Function> constructors,
        List<Function> methods,
        SemanticAnalyzer.ClassSymbol symbol
    ) {}

    public record FieldDecl(
        String name,
        IrType type,
        boolean mutable,
        boolean property,
        boolean isStatic,
        boolean computed,
        Expr initializer,
        SemanticAnalyzer.FieldSymbol symbol
    ) {}

    public record Param(String name, IrType type, SemanticAnalyzer.Symbol symbol, boolean captureCell) {
        public Param(String name, IrType type, SemanticAnalyzer.Symbol symbol) { this(name, type, symbol, false); }
    }

    public record Function(
        String name,
        String ownerClass,
        boolean isStatic,
        boolean isConstructor,
        boolean isAbstract,
        List<String> typeParameters,
        List<Param> parameters,
        IrType returnType,
        String executionHint,
        String layoutHint,
        List<Stmt> body,
        Expr expressionBody,
        int sourceLine,
        SemanticAnalyzer.FunctionSymbol symbol
    ) {}

    public sealed interface Stmt permits
        VarDecl, AssignStmt, MemberAssignStmt, IndexAssignStmt,
        IfStmt, WhenStmt, WhileStmt, ForRangeStmt, ForEachStmt,
        TryCatchStmt, RegionScopeStmt, ReturnStmt, ThrowStmt,
        BreakStmt, ContinueStmt, PrintStmt, ExprStmt, BlockStmt,
        SuperCallStmt, ThisCallStmt, ConstructorInitStmt, RawStoreStmt, ForwardCtorStmt, EnumEntryStmt, EnumValuesStmt, ForwardCallStmt {
        int line();
    }

    public record VarDecl(int line, String name, IrType type, boolean mutable, Expr init, SemanticAnalyzer.Symbol symbol) implements Stmt {}
    public record AssignStmt(int line, String name, String operator, Expr value, SemanticAnalyzer.Symbol symbol, SemanticAnalyzer.FieldSymbol field) implements Stmt {}
    public record MemberAssignStmt(int line, Ast.MemberAssign syntax, Expr object, String memberName, String operator, Expr value) implements Stmt {}
    public record IndexAssignStmt(int line, Ast.IndexAssign syntax, Expr receiver, Expr index, String operator, Expr value) implements Stmt {}
    public record IfStmt(int line, Expr condition, List<Stmt> thenBranch, List<Stmt> elseBranch) implements Stmt {}
    public record WhenArm(int line, Ast.WhenCase syntax, List<Expr> patterns, List<String> typeChecks, boolean isElse, List<Stmt> body, Expr resultExpr) {}
    public record WhenStmt(int line, Ast.WhenStmt syntax, Expr subject, List<WhenArm> arms) implements Stmt {}
    public record WhileStmt(int line, Expr condition, List<Stmt> body) implements Stmt {}
    public record ForRangeStmt(int line, Ast.ForRange syntax, String varName, Expr start, Expr end, List<Stmt> body, SemanticAnalyzer.Symbol varSymbol) implements Stmt {}
    public record ForEachStmt(int line, Ast.ForEach syntax, String varName, Expr collection, List<Stmt> body, SemanticAnalyzer.Symbol varSymbol) implements Stmt {}
    public record CatchArm(int line, Ast.Catch syntax, String varName, String exceptionInternalName, List<Stmt> body) {}
    public record TryCatchStmt(int line, Ast.TryCatch syntax, List<Stmt> tryBody, List<CatchArm> catches, List<Stmt> finallyBody) implements Stmt {}
    public record RegionScopeStmt(int line, int regionId, Ast.Using syntax, List<VarDecl> resources, List<Stmt> loweredBody, List<Stmt> body) implements Stmt {}
    public record ReturnStmt(int line, Expr value) implements Stmt {}
    public record ThrowStmt(int line, Expr value) implements Stmt {}
    public record BreakStmt(int line) implements Stmt {}
    public record ContinueStmt(int line) implements Stmt {}
    public record PrintStmt(int line, Expr value, Expr end) implements Stmt {}
    public record ExprStmt(int line, Expr expr) implements Stmt {}
    public record BlockStmt(int line, List<Stmt> statements) implements Stmt {}
    public record RawStoreStmt(int line, String owner, String name, IrType storageType, Expr value, boolean isStatic) implements Stmt {}
    public record ForwardCallStmt(int line, SemanticAnalyzer.FunctionSymbol target, List<Expr> args) implements Stmt {}
    public record ForwardCtorStmt(int line, String owner, List<Expr> args, SemanticAnalyzer.FunctionSymbol target,
        JavaInterop.ResolvedConstructor javaConstructor, boolean useDefaults, boolean enumPrefix) implements Stmt {}
    public record EnumEntryStmt(int line, String owner, String name, int ordinal, List<Expr> args,
        SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan) implements Stmt {}
    public record EnumValuesStmt(int line, String owner, List<String> entries) implements Stmt {}
    public record ConstructorInitStmt(int line, String owner, List<Expr> arguments,
        SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan, JavaInterop.ResolvedConstructor javaConstructor,
        boolean enumPrefix, boolean enumSuper) implements Stmt {}
    public record SuperCallStmt(int line, Ast.SuperCall syntax, List<Expr> arguments) implements Stmt {}
    public record ThisCallStmt(int line, Ast.ThisCall syntax, List<Expr> arguments) implements Stmt {}

    public sealed interface Expr permits
        ConstExpr, LocalRefExpr, FieldRefExpr, UnaryExpr, BinaryExpr,
        CallExpr, MethodCallExpr, NewObjExpr, ListExpr, InterpolatedExpr,
        CastExpr, TypeCheckExpr, WhenExpr, LambdaExpr, MethodRefExpr,
        ClassConstExpr, AnonymousClassExpr, RawLoadExpr, EnumHelperExpr {
        int line();
        IrType type();
        Ast.Expr syntax();
    }

    public record RawLoadExpr(int line, IrType type, String owner, String name, boolean isStatic) implements Expr {
        @Override public Ast.Expr syntax(){ return null; }
    }
    public record EnumHelperExpr(int line, IrType type, String owner, Expr name) implements Expr {
        @Override public Ast.Expr syntax(){ return null; }
    }
    public record ConstExpr(int line, IrType type, Ast.Expr syntax, Object value) implements Expr {}
    public record LocalRefExpr(int line, IrType type, Ast.Name syntax, String name, SemanticAnalyzer.Symbol symbol) implements Expr {}
    public record FieldRefExpr(int line, IrType type, Ast.Member syntax, Expr object, String fieldName, boolean safe, boolean isStatic) implements Expr {}
    public record UnaryExpr(int line, IrType type, Ast.Unary syntax, String operator, Expr operand) implements Expr {}
    public record BinaryExpr(int line, IrType type, Ast.Binary syntax, String operator, Expr left, Expr right) implements Expr {}
    public record CallExpr(int line, IrType type, Ast.Call syntax, String calleeName, List<Expr> arguments,
                           SemanticAnalyzer.FunctionSymbol target, InvocationPlan plan) implements Expr {}
    public record MethodCallExpr(int line, IrType type, Ast.MethodCall syntax, Expr receiver, String methodName,
                                 List<Expr> arguments, boolean safe, boolean indexSyntax,
                                 SemanticAnalyzer.FunctionSymbol target, JavaInterop.ResolvedMethod javaMethod) implements Expr {}
    public record NewObjExpr(int line, IrType type, Ast.NewObject syntax, String className, List<Expr> arguments) implements Expr {}
    public record ListExpr(int line, IrType type, Ast.ListLiteral syntax, List<Expr> elements) implements Expr {}
    public record InterpolatedExpr(int line, IrType type, Ast.Interpolated syntax, List<Expr> parts) implements Expr {}
    public record CastExpr(int line, IrType type, Ast.TypeCast syntax, Expr value, String targetType, boolean safe) implements Expr {}
    public record TypeCheckExpr(int line, IrType type, Ast.TypeTest syntax, Expr value, String targetType) implements Expr {}
    public record WhenExpr(int line, IrType type, Ast.WhenExpr syntax, Expr subject, List<WhenArm> arms) implements Expr {}
    public record LambdaExpr(int line, IrType type, Ast.Lambda syntax, String generatedName, List<Param> params, List<String> captures) implements Expr {}
    public record MethodRefExpr(int line, IrType type, Ast.MethodRef syntax, Expr receiver, String memberName, boolean constructorRef) implements Expr {}
    public record ClassConstExpr(int line, IrType type, Ast.ClassLiteral syntax, String targetType) implements Expr {}
    public record AnonymousClassExpr(int line, IrType type, Ast.AnonymousClass syntax, String superTypeName, List<Expr> superArguments) implements Expr {}
}
