package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer.Symbol;
import java.util.IdentityHashMap;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;

final class MemoryIterationPlan {
    record Access(String path, IrType type) {}
    private final Symbol symbol;
    private final JavaInterop interop;
    private final Map<Ast.Member,Access> reads=new IdentityHashMap<>();

    private MemoryIterationPlan(Symbol symbol, JavaInterop interop) {this.symbol=symbol;this.interop=interop;}

    static Map<Ast.Member,Access> analyze(Hir.ForEachStmt loop, JavaInterop interop) {
        if(loop.varSymbol()==null || interop==null) return Map.of();
        var plan=new MemoryIterationPlan(loop.varSymbol(),interop);
        return plan.statements(loop.body())?plan.reads:Map.of();
    }

    static String suffix(IrType type) {
        if(!type.isPrimitive())return null;
        return switch(type.kind()) {
            case BYTE -> "байт"; case SHORT -> "целое16"; case CHAR -> "символ";
            case INT -> "целое32"; case LONG -> "целое64"; case FLOAT -> "дробное32";
            case DOUBLE -> "дробное64"; case BOOL -> "логическое"; default -> null;
        };
    }

    private boolean physical(Hir.FieldRefExpr f) {
        var syn=f.syntax();
        if(syn==null || f.safe() || f.isStatic())return false;
        if(syn.field!=null)return syn.field.syntax.denseComponent;
        if(syn.binaryProperty==null || syn.object.className==null)return false;
        var meta=interop.readIrkutMetadata(syn.object.className);
        if(meta.isEmpty() || !meta.get().layout().startsWith("dense:v1:"))return false;
        String[] parts=meta.get().layout().split(":",5);
        return parts.length==5 && java.util.Arrays.stream(parts[4].split(",")).anyMatch(s->s.startsWith(f.fieldName()+"="));
    }

    private Access access(Hir.FieldRefExpr f) {
        if(suffix(f.type())==null)return null;
        var path=new ArrayDeque<String>();
        Hir.Expr expr=f;
        while(expr instanceof Hir.FieldRefExpr member) {
            if(!physical(member))return null;
            path.addFirst(member.fieldName()); expr=member.object();
        }
        return expr instanceof Hir.LocalRefExpr ref && ref.symbol()==symbol ? new Access(String.join(".",path),f.type()) : null;
    }

    private boolean expressions(List<Hir.Expr> exprs) {for(var e:exprs)if(!expression(e))return false;return true;}
    private boolean statements(List<Hir.Stmt> stmts) {for(var s:stmts)if(!statement(s))return false;return true;}
    private boolean arms(List<Hir.WhenArm> arms) {
        for(var a:arms)if(!expressions(a.patterns()) || !statements(a.body()) || !expression(a.resultExpr()))return false;
        return true;
    }
    private boolean expression(Hir.Expr e) {
        if(e==null)return true;
        return switch(e) {
            case Hir.LocalRefExpr l -> l.symbol()!=symbol;
            case Hir.FieldRefExpr f -> {
                var a=access(f);
                if(a!=null){reads.put(f.syntax(),a);yield true;}
                yield expression(f.object());
            }
            case Hir.ConstExpr c -> true;
            case Hir.ClassConstExpr c -> true;
            case Hir.RawLoadExpr r -> true;
            case Hir.UnaryExpr u -> expression(u.operand());
            case Hir.BinaryExpr b -> expression(b.left()) && expression(b.right());
            case Hir.CallExpr c -> expressions(c.arguments());
            case Hir.MethodCallExpr m -> expression(m.receiver()) && expressions(m.arguments());
            case Hir.NewObjExpr n -> expressions(n.arguments());
            case Hir.ListExpr l -> expressions(l.elements());
            case Hir.InterpolatedExpr i -> expressions(i.parts());
            case Hir.CastExpr c -> expression(c.value());
            case Hir.TypeCheckExpr t -> expression(t.value());
            case Hir.WhenExpr w -> expression(w.subject()) && arms(w.arms());
            case Hir.EnumHelperExpr h -> expression(h.name());
            case Hir.LambdaExpr ignored -> false;
            case Hir.MethodRefExpr ignored -> false;
            case Hir.AnonymousClassExpr ignored -> false;
        };
    }
    private boolean statement(Hir.Stmt s) {
        return switch(s) {
            case Hir.VarDecl d -> expression(d.init());
            case Hir.AssignStmt a -> a.symbol()!=symbol && expression(a.value());
            case Hir.IfStmt i -> expression(i.condition()) && statements(i.thenBranch()) && statements(i.elseBranch());
            case Hir.WhenStmt w -> expression(w.subject()) && arms(w.arms());
            case Hir.WhileStmt w -> expression(w.condition()) && statements(w.body());
            case Hir.ForRangeStmt r -> expression(r.start()) && expression(r.end()) && statements(r.body());
            case Hir.ForEachStmt f -> expression(f.collection()) && statements(f.body());
            case Hir.ReturnStmt r -> expression(r.value());
            case Hir.ThrowStmt t -> expression(t.value());
            case Hir.PrintStmt p -> expression(p.value()) && expression(p.end());
            case Hir.ExprStmt e -> expression(e.expr());
            case Hir.BlockStmt b -> statements(b.statements());
            case Hir.BreakStmt ignored -> true;
            case Hir.ContinueStmt ignored -> true;
            default -> false;
        };
    }
}
