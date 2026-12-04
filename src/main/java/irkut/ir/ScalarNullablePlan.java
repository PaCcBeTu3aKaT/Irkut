package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Conservative, method-local scalar replacement of nullable primitive temporaries.
 * A candidate must be initialized and subsequently assigned ONLY non-null primitive
 * expressions; no capture or shared alias can reference it. Public JVM descriptors,
 * fields, parameters and callable boundaries always retain the Java boxed ABI.
 * The original reference slot remains initialized to null, while a newly allocated
 * primitive slot holds the actual value; boxing is deferred until a reference use.
 */
public final class ScalarNullablePlan {
    public record Result(Map<Symbol,Symbol> shadows,List<Symbol> extraLocals,int maxLocals) {}
    public static Result analyze(List<Ast.Stmt> body,int originalMaxLocals) {
        IdentityHashMap<Symbol,Ast.Var> candidates=new IdentityHashMap<>();
        Set<Symbol> excluded=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        gather(body,candidates,excluded);
        // Eliminate candidates that are ever assigned a nullable value, a compound
        // assignment, or an expression whose result has a different primitive type.
        validate(body,candidates,excluded);
        validateUses(body,candidates,excluded);
        IdentityHashMap<Symbol,Symbol> shadows=new IdentityHashMap<>();
        List<Symbol> extra=new ArrayList<>();
        int slot=originalMaxLocals;
        for(var entry:candidates.entrySet()) {
            Symbol original=entry.getKey();
            if(excluded.contains(original))continue;
            Type type=original.type.base();
            Symbol scalar=new Symbol(original.name+"$scalar",type,false,slot,original.className);
            shadows.put(original,scalar);
            extra.add(scalar);
            slot+=type.slots;
        }
        return new Result(Map.copyOf(shadows),List.copyOf(extra),slot);
    }
    private static boolean candidate(Type type){
        return type==Type.NBYTE||type==Type.NSHORT||type==Type.NCHAR||
               type==Type.NINT||type==Type.NLONG||type==Type.NFLOAT||
               type==Type.NDOUBLE||type==Type.NBOOL;
    }
    private static void gather(List<Ast.Stmt> body,IdentityHashMap<Symbol,Ast.Var> candidates,Set<Symbol> excluded){
        for(Ast.Stmt stmt:body) {
            if(stmt instanceof Ast.Var var && var.symbol!=null && candidate(var.symbol.type)
                    && var.init!=null && var.init.type==var.symbol.type.base()
                    && !var.symbol.mutableCapture && !var.symbol.narrowedFromNullable)
                candidates.put(var.symbol,var);
            walkExpressions(stmt,expr->{
                if(expr instanceof Ast.Lambda lambda)excluded.addAll(lambda.captures);
                if(expr instanceof Ast.AnonymousClass anon)excluded.addAll(anon.captures);
                if(expr instanceof Ast.MethodRef ref && ref.desugared!=null)excluded.addAll(ref.desugared.captures);
                if(expr instanceof Ast.WhenExpr when) {
                    for(Ast.WhenCase c:when.cases)if(c.blockBody!=null)gather(c.blockBody.statements(),candidates,excluded);
                }
                if(expr instanceof Ast.Name name && name.symbol!=null) {
                    if(name.symbol.flowSource!=null)excluded.add(name.symbol.flowSource);
                    if(name.symbol.narrowedFromNullable)excluded.add(name.symbol);
                }
            });
            if(stmt instanceof Ast.Block b)gather(b.statements(),candidates,excluded);
            else if(stmt instanceof Ast.If c){gather(c.thenBlock().statements(),candidates,excluded);
                if(c.elseBlock()!=null)gather(c.elseBlock().statements(),candidates,excluded);}
            else if(stmt instanceof Ast.WhenStmt w){for(Ast.WhenCase c:w.cases)if(c.blockBody!=null)gather(c.blockBody.statements(),candidates,excluded);}
            else if(stmt instanceof Ast.While l)gather(l.body().statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForEach l)gather(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForRange l)gather(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.TryCatch t){gather(t.body.statements(),candidates,excluded);
                for(Ast.Catch c:t.catches)gather(c.body.statements(),candidates,excluded);
                if(t.finallyBlock!=null)gather(t.finallyBlock.statements(),candidates,excluded);}
        }
    }
    private static void validate(List<Ast.Stmt> body,Map<Symbol,Ast.Var> candidates,Set<Symbol> excluded){
        for(Ast.Stmt stmt:body) {
            if(stmt instanceof Ast.Assign a && a.symbol!=null && candidates.containsKey(a.symbol)
                    && (!a.operator.equals("=") || a.value.type!=a.symbol.type.base()))
                excluded.add(a.symbol);
            walkExpressions(stmt,expr->{
                if(expr instanceof Ast.WhenExpr when) {
                    for(Ast.WhenCase c:when.cases)if(c.blockBody!=null)validate(c.blockBody.statements(),candidates,excluded);
                }
            });
            if(stmt instanceof Ast.Block b)validate(b.statements(),candidates,excluded);
            else if(stmt instanceof Ast.If c){validate(c.thenBlock().statements(),candidates,excluded);
                if(c.elseBlock()!=null)validate(c.elseBlock().statements(),candidates,excluded);}
            else if(stmt instanceof Ast.WhenStmt w){for(Ast.WhenCase c:w.cases)if(c.blockBody!=null)validate(c.blockBody.statements(),candidates,excluded);}
            else if(stmt instanceof Ast.While l)validate(l.body().statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForEach l)validate(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForRange l)validate(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.TryCatch t){validate(t.body.statements(),candidates,excluded);
                for(Ast.Catch c:t.catches)validate(c.body.statements(),candidates,excluded);
                if(t.finallyBlock!=null)validate(t.finallyBlock.statements(),candidates,excluded);}
        }
    }
    private static void validateUses(List<Ast.Stmt> body,Map<Symbol,Ast.Var> candidates,Set<Symbol> excluded) {
        for(Ast.Stmt stmt:body){
            // Only allow source uses that require an actual primitive, or a direct
            // left operand of ??, where the candidate is statically non-null.
            java.util.function.Consumer<Ast.Expr> check=e->checkUsage(e,false,candidates,excluded);
            if(stmt instanceof Ast.Var v)check.accept(v.init);
            else if(stmt instanceof Ast.Assign a)check.accept(a.value);
            else if(stmt instanceof Ast.ExpressionStmt e)check.accept(e.value());
            else if(stmt instanceof Ast.Return r)check.accept(r.value());
            else if(stmt instanceof Ast.Throw t)check.accept(t.value());
            else if(stmt instanceof Ast.Print p){check.accept(p.value());check.accept(p.end());}
            else if(stmt instanceof Ast.If i)check.accept(i.condition());
            else if(stmt instanceof Ast.WhenStmt w){
                check.accept(w.subject);
                for(Ast.WhenCase c:w.cases)for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)check.accept(pat.value);
            }
            else if(stmt instanceof Ast.While w)check.accept(w.condition());
            else if(stmt instanceof Ast.ForEach f)check.accept(f.collection);
            else if(stmt instanceof Ast.ForRange f){check.accept(f.first);check.accept(f.last);}
            else if(stmt instanceof Ast.MemberAssign a){check.accept(a.member);check.accept(a.value);}
            else if(stmt instanceof Ast.IndexAssign a){check.accept(a.receiver);check.accept(a.index);check.accept(a.value);}
            else if(stmt instanceof Ast.ThisCall tc){for(Ast.Argument a:tc.arguments())check.accept(a.value());}
            else if(stmt instanceof Ast.SuperCall sc){for(Ast.Argument a:sc.arguments())check.accept(a.value());}
            if(stmt instanceof Ast.Block b)validateUses(b.statements(),candidates,excluded);
            else if(stmt instanceof Ast.If c){validateUses(c.thenBlock().statements(),candidates,excluded);
                if(c.elseBlock()!=null)validateUses(c.elseBlock().statements(),candidates,excluded);}
            else if(stmt instanceof Ast.WhenStmt w){for(Ast.WhenCase c:w.cases)if(c.blockBody!=null)validateUses(c.blockBody.statements(),candidates,excluded);}
            else if(stmt instanceof Ast.While l)validateUses(l.body().statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForEach l)validateUses(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.ForRange l)validateUses(l.body.statements(),candidates,excluded);
            else if(stmt instanceof Ast.TryCatch t){validateUses(t.body.statements(),candidates,excluded);
                for(Ast.Catch c:t.catches)validateUses(c.body.statements(),candidates,excluded);
                if(t.finallyBlock!=null)validateUses(t.finallyBlock.statements(),candidates,excluded);}
        }
    }
    private static void checkUsage(Ast.Expr e,boolean nullableCoalesceOperand,
                                   Map<Symbol,Ast.Var> candidates,Set<Symbol> excluded) {
        if(e==null)return;
        if(e instanceof Ast.Name name) {
            if(name.symbol!=null && candidates.containsKey(name.symbol)
                    && name.type!=name.symbol.type.base() && !nullableCoalesceOperand)
                excluded.add(name.symbol);
        } else if(e instanceof Ast.Binary b) {
            boolean directLeft=b.operator.equals("??") && b.left instanceof Ast.Name;
            checkUsage(b.left,directLeft,candidates,excluded);
            checkUsage(b.right,false,candidates,excluded);
        } else if(e instanceof Ast.Unary u)checkUsage(u.value,false,candidates,excluded);
        else if(e instanceof Ast.TypeTest t)checkUsage(t.value,false,candidates,excluded);
        else if(e instanceof Ast.TypeCast c)checkUsage(c.value,false,candidates,excluded);
        else if(e instanceof Ast.Member m)checkUsage(m.object,false,candidates,excluded);
        else if(e instanceof Ast.MethodCall c){checkUsage(c.object,false,candidates,excluded);
            for(Ast.Argument a:c.arguments)checkUsage(a.value(),false,candidates,excluded);}
        else if(e instanceof Ast.Call c){for(Ast.Argument a:c.arguments)checkUsage(a.value(),false,candidates,excluded);}
        else if(e instanceof Ast.NewObject c){for(Ast.Argument a:c.arguments)checkUsage(a.value(),false,candidates,excluded);}
        else if(e instanceof Ast.AnonymousClass anon){for(Ast.Argument a:anon.superArguments)checkUsage(a.value(),false,candidates,excluded);}
        else if(e instanceof Ast.MethodRef ref){if(ref.boundReceiverExpr!=null)checkUsage(ref.boundReceiverExpr,false,candidates,excluded);}
        else if(e instanceof Ast.WhenExpr when){
            checkUsage(when.subject,false,candidates,excluded);
            for(Ast.WhenCase c:when.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)checkUsage(pat.value,false,candidates,excluded);
                if(c.blockBody!=null)validateUses(c.blockBody.statements(),candidates,excluded);
                checkUsage(c.exprBody,false,candidates,excluded);
            }
        }
        else if(e instanceof Ast.ListLiteral c){for(Ast.Expr a:c.items)checkUsage(a,false,candidates,excluded);}
        else if(e instanceof Ast.Interpolated c){for(Ast.Expr a:c.parts)checkUsage(a,false,candidates,excluded);}
    }
    private static void walkExpressions(Ast.Stmt stmt,java.util.function.Consumer<Ast.Expr> action){
        if(stmt instanceof Ast.Var v)walk(v.init,action);
        else if(stmt instanceof Ast.Assign a)walk(a.value,action);
        else if(stmt instanceof Ast.ExpressionStmt e)walk(e.value(),action);
        else if(stmt instanceof Ast.Return r)walk(r.value(),action);
        else if(stmt instanceof Ast.Throw t)walk(t.value(),action);
        else if(stmt instanceof Ast.Print p){walk(p.value(),action);walk(p.end(),action);}
        else if(stmt instanceof Ast.If i)walk(i.condition(),action);
        else if(stmt instanceof Ast.WhenStmt w){
            walk(w.subject,action);
            for(Ast.WhenCase c:w.cases)for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)walk(pat.value,action);
        }
        else if(stmt instanceof Ast.While w)walk(w.condition(),action);
        else if(stmt instanceof Ast.ForRange f){walk(f.first,action);walk(f.last,action);}
        else if(stmt instanceof Ast.ForEach f)walk(f.collection,action);
        else if(stmt instanceof Ast.MemberAssign a){walk(a.member,action);walk(a.value,action);}
        else if(stmt instanceof Ast.IndexAssign a){walk(a.receiver,action);walk(a.index,action);walk(a.value,action);}
        else if(stmt instanceof Ast.ThisCall tc){for(Ast.Argument a:tc.arguments())walk(a.value(),action);}
        else if(stmt instanceof Ast.SuperCall sc){for(Ast.Argument a:sc.arguments())walk(a.value(),action);}
    }
    private static void walk(Ast.Expr e,java.util.function.Consumer<Ast.Expr> action){
        if(e==null)return;
        action.accept(e);
        if(e instanceof Ast.Binary b){walk(b.left,action);walk(b.right,action);}
        else if(e instanceof Ast.Unary u)walk(u.value,action);
        else if(e instanceof Ast.TypeTest t)walk(t.value,action);
        else if(e instanceof Ast.TypeCast c)walk(c.value,action);
        else if(e instanceof Ast.Member m)walk(m.object,action);
        else if(e instanceof Ast.MethodCall c){walk(c.object,action);for(Ast.Argument arg:c.arguments)walk(arg.value(),action);}
        else if(e instanceof Ast.Call c){for(Ast.Argument arg:c.arguments)walk(arg.value(),action);}
        else if(e instanceof Ast.NewObject c){for(Ast.Argument arg:c.arguments)walk(arg.value(),action);}
        else if(e instanceof Ast.AnonymousClass anon){for(Ast.Argument arg:anon.superArguments)walk(arg.value(),action);}
        else if(e instanceof Ast.MethodRef ref){if(ref.boundReceiverExpr!=null)walk(ref.boundReceiverExpr,action);}
        else if(e instanceof Ast.WhenExpr when){
            walk(when.subject,action);
            for(Ast.WhenCase c:when.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)walk(pat.value,action);
                walk(c.exprBody,action);
            }
        }
        else if(e instanceof Ast.ListLiteral l){for(Ast.Expr item:l.items)walk(item,action);}
        else if(e instanceof Ast.Interpolated l){for(Ast.Expr item:l.parts)walk(item,action);}
        // Lambda bodies have a different local-variable frame.
    }
}
