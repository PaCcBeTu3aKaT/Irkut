package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * A conservative whole-method unused-local elimination pass. It is deliberately
 * based on symbol identity, not on source spelling or slot numbers: nested scopes,
 * lambdas and shadowed names must never alias. This pass removes stores only
 * when a symbol has no observed reads anywhere and the RHS is a total, pure
 * primitive expression (including no possible arithmetic exceptions).
 *
 * All locals are initialized at method entry by the backend, so omitting an
 * otherwise dead declaration cannot violate JVM verification frames.
 */
public final class LocalDeadStoreIr {
    public record Result(Set<Ast.Stmt> unusedStores, int unusedStoreCount) {}

    private final Set<Symbol> reads=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Ast.Stmt> candidates=Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean unknown;

    public static Result analyze(List<Ast.Stmt> statements) {
        LocalDeadStoreIr pass=new LocalDeadStoreIr();
        pass.statements(statements);
        if(pass.unknown)return new Result(Set.of(),0);
        Set<Ast.Stmt> dead=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Ast.Stmt candidate:pass.candidates) {
            if(candidate instanceof Ast.ExpressionStmt) {
                dead.add(candidate);
                continue;
            }
            Symbol symbol=candidate instanceof Ast.Var v?v.symbol:((Ast.Assign)candidate).symbol;
            if(symbol!=null && !pass.reads.contains(symbol))dead.add(candidate);
        }
        // Basic-block def-use: a store immediately superseded by another
        // total, pure store without an intervening read is redundant even
        // when the variable is used later in the same method.
        pass.removeOverwritten(statements,dead);
        return new Result(Set.copyOf(dead),dead.size());
    }
    private static Symbol writtenSymbol(Ast.Stmt stmt){
        if(stmt instanceof Ast.Var v)return v.symbol;
        if(stmt instanceof Ast.Assign a && a.field==null && a.operator.equals("="))return a.symbol;
        return null;
    }
    private static Ast.Expr writtenValue(Ast.Stmt stmt){
        if(stmt instanceof Ast.Var v)return v.init;
        if(stmt instanceof Ast.Assign a)return a.value;
        return null;
    }
    private boolean candidateStore(Ast.Stmt stmt){
        return candidates.contains(stmt) && writtenSymbol(stmt)!=null;
    }
    private void removeOverwritten(List<Ast.Stmt> statements,Set<Ast.Stmt> dead){
        IdentityHashMap<Symbol,Ast.Stmt> pending=new IdentityHashMap<>();
        for(Ast.Stmt stmt:statements){
            if(candidateStore(stmt)){
                LocalDeadStoreIr rhs=new LocalDeadStoreIr();
                rhs.expression(writtenValue(stmt));
                if(rhs.unknown){pending.clear();continue;}
                // Any previous value referenced by this RHS is live.
                for(Symbol read:rhs.reads)pending.remove(read);
                Symbol key=writtenSymbol(stmt);
                Ast.Stmt previous=pending.put(key,stmt);
                if(previous!=null)dead.add(previous);
            } else {
                // Do not move liveness information across a control-flow or
                // effect boundary; each nested block is analyzed separately.
                pending.clear();
                if(stmt instanceof Ast.Block b)removeOverwritten(b.statements(),dead);
                else if(stmt instanceof Ast.If i){
                    removeOverwritten(i.thenBlock().statements(),dead);
                    if(i.elseBlock()!=null)removeOverwritten(i.elseBlock().statements(),dead);
                }else if(stmt instanceof Ast.While w)removeOverwritten(w.body().statements(),dead);
                else if(stmt instanceof Ast.ForRange f)removeOverwritten(f.body.statements(),dead);
                else if(stmt instanceof Ast.ForEach f)removeOverwritten(f.body.statements(),dead);
                else if(stmt instanceof Ast.TryCatch t){
                    removeOverwritten(t.body.statements(),dead);
                    for(Ast.Catch c:t.catches)removeOverwritten(c.body.statements(),dead);
                    if(t.finallyBlock!=null)removeOverwritten(t.finallyBlock.statements(),dead);
                }
                else if(stmt instanceof Ast.Using u){
                    if(u.lowered!=null)removeOverwritten(u.lowered.statements(),dead);
                    else removeOverwritten(u.body.statements(),dead);
                }
                else if(stmt instanceof Ast.WhenStmt w){
                    for(Ast.WhenCase c:w.cases)if(c.blockBody!=null)removeOverwritten(c.blockBody.statements(),dead);
                }
            }
        }
    }
    private static boolean primitive(Type t){
        return t==Type.BYTE||t==Type.SHORT||t==Type.CHAR||
               t==Type.INT||t==Type.LONG||t==Type.FLOAT||t==Type.DOUBLE||t==Type.BOOL;
    }
    private static boolean total(Ast.Expr e) {
        return EffectIr.total(e);
    }
    private void statements(List<Ast.Stmt> all){for(Ast.Stmt s:all)statement(s);}
    private void statement(Ast.Stmt s){
        if(s instanceof Ast.Var v){
            expression(v.init);
            if(v.symbol!=null && primitive(v.symbol.type) && !v.symbol.mutableCapture
                    && !v.symbol.narrowedFromNullable && total(v.init))candidates.add(s);
        } else if(s instanceof Ast.Assign a){
            expression(a.value);
            if(a.symbol!=null && a.field==null && primitive(a.symbol.type)
                    && !a.symbol.mutableCapture && !a.symbol.narrowedFromNullable
                    && a.operator.equals("=") && total(a.value))candidates.add(s);
        } else if(s instanceof Ast.Block b)statements(b.statements());
        else if(s instanceof Ast.If i){expression(i.condition());statements(i.thenBlock().statements());
            if(i.elseBlock()!=null)statements(i.elseBlock().statements());}
        else if(s instanceof Ast.While w){expression(w.condition());statements(w.body().statements());}
        else if(s instanceof Ast.ForRange f){expression(f.first);expression(f.last);statements(f.body.statements());}
        else if(s instanceof Ast.ForEach f){expression(f.collection);statements(f.body.statements());}
        else if(s instanceof Ast.MemberAssign a){expression(a.member);expression(a.value);}
        else if(s instanceof Ast.IndexAssign a){expression(a.receiver);expression(a.index);expression(a.value);}
        else if(s instanceof Ast.Print p){expression(p.value());expression(p.end());}
        else if(s instanceof Ast.Return r)expression(r.value());
        else if(s instanceof Ast.Throw t)expression(t.value());
        else if(s instanceof Ast.ExpressionStmt e){
            expression(e.value());
            if(total(e.value()))candidates.add(s);
        }
        else if(s instanceof Ast.TryCatch t){statements(t.body.statements());
            for(Ast.Catch c:t.catches)statements(c.body.statements());
            if(t.finallyBlock!=null)statements(t.finallyBlock.statements());}
        else if(s instanceof Ast.Using u){for(Ast.Resource r:u.resources)expression(r.initialValue());
            if(u.lowered!=null)statements(u.lowered.statements());else statements(u.body.statements());}
        else if(s instanceof Ast.SuperCall call){for(Ast.Argument a:call.arguments())expression(a.value());}
        else if(s instanceof Ast.ThisCall call){for(Ast.Argument a:call.arguments())expression(a.value());}
        else if(s instanceof Ast.WhenStmt w){
            expression(w.subject);
            for(Ast.WhenCase c:w.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)expression(pat.value);
                if(c.blockBody!=null)statements(c.blockBody.statements());
            }
        }
        // Functions and classes are separately analyzed execution scopes.
        else if(s instanceof Ast.Function || s instanceof Ast.Klass) { /* no local reads */ }
        else if(!(s instanceof Ast.Break) && !(s instanceof Ast.Continue))unknown=true;
    }
    private void expression(Ast.Expr e){
        if(e==null)return;
        if(e instanceof Ast.Name n){if(n.symbol!=null)reads.add(n.symbol);}
        else if(e instanceof Ast.Unary u)expression(u.value);
        else if(e instanceof Ast.TypeTest t)expression(t.value);
        else if(e instanceof Ast.TypeCast c)expression(c.value);
        else if(e instanceof Ast.Binary b){expression(b.left);expression(b.right);}
        else if(e instanceof Ast.Interpolated i){for(Ast.Expr part:i.parts)expression(part);}
        else if(e instanceof Ast.Member m)expression(m.object);
        else if(e instanceof Ast.MethodCall c){expression(c.object);for(Ast.Argument a:c.arguments)expression(a.value());}
        else if(e instanceof Ast.Call c){if(c.callee!=null)reads.add(c.callee);
            for(Ast.Argument a:c.arguments)expression(a.value());}
        else if(e instanceof Ast.NewObject o){for(Ast.Argument a:o.arguments)expression(a.value());}
        else if(e instanceof Ast.ListLiteral l){for(Ast.Expr part:l.items)expression(part);}
        else if(e instanceof Ast.Lambda l){
            // Captured names may be used when invoked later, even across
            // control-flow boundaries and from other threads.
            reads.addAll(l.captures);
        }
        else if(e instanceof Ast.AnonymousClass anon){
            for(Ast.Argument a:anon.superArguments)expression(a.value());
            reads.addAll(anon.captures);
        }
        else if(e instanceof Ast.MethodRef ref){
            if(ref.boundReceiverExpr!=null)expression(ref.boundReceiverExpr);
            if(ref.desugared!=null)reads.addAll(ref.desugared.captures);
        }
        else if(e instanceof Ast.WhenExpr w){
            expression(w.subject);
            for(Ast.WhenCase c:w.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)expression(pat.value);
                if(c.blockBody!=null)statements(c.blockBody.statements());
                if(c.exprBody!=null)expression(c.exprBody);
            }
        }
        else if(!(e instanceof Ast.Literal) && !(e instanceof Ast.ClassLiteral))unknown=true;
    }
}
