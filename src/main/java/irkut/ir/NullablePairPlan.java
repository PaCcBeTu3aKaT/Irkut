package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.*;

/**
 * Method-local two-slot representation for nullable primitive variables that
 * alternate between a primitive value and `пусто`. No Java-visible signature
 * or reference identity is altered: candidates are restricted to locals read
 * solely as the left operand of primitive-producing `??` expressions.
 * Any other use, capture or assignment of a boxed/unknown value disables the
 * optimization for the entire variable.
 */
public final class NullablePairPlan {
    public record Pair(Symbol value,Symbol present) {}
    public record Result(Map<Symbol,Pair> pairs,List<Symbol> extraLocals,int maxLocals) {}

    private final IdentityHashMap<Symbol,Ast.Var> candidates=new IdentityHashMap<>();
    private final Set<Symbol> excluded=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Symbol> coalescedReads=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Symbol> existing;
    private NullablePairPlan(Set<Symbol> existing){this.existing=existing;}

    public static Result analyze(List<Ast.Stmt> body,int originalMaxLocals,Set<Symbol> alreadyScalarized){
        NullablePairPlan pass=new NullablePairPlan(alreadyScalarized);
        pass.statements(body,0);
        pass.statements(body,1);
        IdentityHashMap<Symbol,Pair> pairs=new IdentityHashMap<>();
        List<Symbol> extra=new ArrayList<>();
        int slot=originalMaxLocals;
        for(Symbol symbol:pass.candidates.keySet()) {
            if(pass.excluded.contains(symbol) || !pass.coalescedReads.contains(symbol))continue;
            Type base=symbol.type.base();
            Symbol value=new Symbol(symbol.name+"$pairValue",base,false,slot,symbol.className);
            slot+=base.slots;
            Symbol present=new Symbol(symbol.name+"$pairPresent",Type.BOOL,false,slot++,symbol.className);
            extra.add(value);extra.add(present);
            pairs.put(symbol,new Pair(value,present));
        }
        return new Result(Map.copyOf(pairs),List.copyOf(extra),slot);
    }
    private static boolean nullablePrimitive(Type t){
        return t==Type.NBYTE||t==Type.NSHORT||t==Type.NCHAR||
               t==Type.NINT||t==Type.NLONG||t==Type.NFLOAT||t==Type.NDOUBLE||t==Type.NBOOL;
    }
    private static boolean assignable(Type nullable,Ast.Expr value){
        return value!=null && (value.type==Type.NULL || value.type==nullable.base());
    }
    private void statements(List<Ast.Stmt> body,int stage){for(Ast.Stmt s:body)statement(s,stage);}
    private void statement(Ast.Stmt s,int stage){
        if(s instanceof Ast.Var v){
            if(stage==0 && v.symbol!=null && nullablePrimitive(v.symbol.type)
                    && !existing.contains(v.symbol) && !v.symbol.mutableCapture
                    && !v.symbol.narrowedFromNullable && assignable(v.symbol.type,v.init))
                candidates.put(v.symbol,v);
            if(stage==1)expression(v.init,false);
        }else if(s instanceof Ast.Assign a){
            if(stage==0 && a.symbol!=null && nullablePrimitive(a.symbol.type)
                    && (!a.operator.equals("=") || !assignable(a.symbol.type,a.value)))
                excluded.add(a.symbol);
            if(stage==1)expression(a.value,false);
        }else if(s instanceof Ast.Block b)statements(b.statements(),stage);
        else if(s instanceof Ast.If i){if(stage==1)expression(i.condition(),false);
            statements(i.thenBlock().statements(),stage);
            if(i.elseBlock()!=null)statements(i.elseBlock().statements(),stage);}
        else if(s instanceof Ast.WhenStmt w){
            if(stage==1)expression(w.subject,false);
            for(Ast.WhenCase c:w.cases){
                if(stage==1)for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)expression(pat.value,false);
                if(c.blockBody!=null)statements(c.blockBody.statements(),stage);
            }
        }
        else if(s instanceof Ast.While w){if(stage==1)expression(w.condition(),false);statements(w.body().statements(),stage);}
        else if(s instanceof Ast.ForRange f){if(stage==1){expression(f.first,false);expression(f.last,false);}
            statements(f.body.statements(),stage);}
        else if(s instanceof Ast.ForEach f){if(stage==1)expression(f.collection,false);statements(f.body.statements(),stage);}
        else if(s instanceof Ast.TryCatch t){statements(t.body.statements(),stage);
            for(Ast.Catch c:t.catches)statements(c.body.statements(),stage);
            if(t.finallyBlock!=null)statements(t.finallyBlock.statements(),stage);}
        else if(s instanceof Ast.Using u){
            if(stage==1)for(Ast.Resource r:u.resources)expression(r.initialValue(),false);
            if(u.lowered!=null)statements(u.lowered.statements(),stage);
            else statements(u.body.statements(),stage);
        }else if(stage==1){
            if(s instanceof Ast.Print p){expression(p.value(),false);expression(p.end(),false);}
            else if(s instanceof Ast.Return r)expression(r.value(),false);
            else if(s instanceof Ast.Throw t)expression(t.value(),false);
            else if(s instanceof Ast.ExpressionStmt e)expression(e.value(),false);
            else if(s instanceof Ast.MemberAssign a){expression(a.member,false);expression(a.value,false);}
            else if(s instanceof Ast.IndexAssign a){expression(a.receiver,false);expression(a.index,false);expression(a.value,false);}
            else if(s instanceof Ast.SuperCall c){for(Ast.Argument a:c.arguments())expression(a.value(),false);}
            else if(s instanceof Ast.ThisCall c){for(Ast.Argument a:c.arguments())expression(a.value(),false);}
        }
        // Parser scope: nested classes/functions own their own local variables.
    }
    private void expression(Ast.Expr e,boolean inCoalesce){
        if(e==null)return;
        if(e instanceof Ast.Name n){
            Symbol original=n.symbol;
            if(original!=null){
                if(original.flowSource!=null)excluded.add(original.flowSource);
                if(original.narrowedFromNullable)excluded.add(original);
            }
            if(original!=null && inCoalesce)coalescedReads.add(original);
            else if(original!=null)excluded.add(original);
        }
        else if(e instanceof Ast.Binary b){
            // Comparing a nullable primitive with literal `пусто` observes
            // presence only, not the identity of its Java wrapper. Both
            // operand orders are safe. Other reference comparisons are not.
            boolean nullComparison=Set.of("==","!=","===","!==").contains(b.operator);
            Ast.Name candidate=null;
            if(nullComparison && b.left instanceof Ast.Name n && b.right instanceof Ast.Literal lit && lit.value==null)
                candidate=n;
            if(nullComparison && b.right instanceof Ast.Name n && b.left instanceof Ast.Literal lit && lit.value==null)
                candidate=n;
            if(candidate!=null && candidate.symbol!=null && nullablePrimitive(candidate.symbol.type) &&
                    !candidate.symbol.narrowedFromNullable){
                expression(candidate,true);
                return;
            }
            // Coalescing is allowed only when the result is a primitive. Its
            // returned value has no observable wrapper identity.
            if(b.operator.equals("??") && b.left instanceof Ast.Name name && name.symbol!=null
                    && b.type==name.symbol.type.base() && !name.symbol.narrowedFromNullable){
                expression(b.left,true);expression(b.right,false);
            }else{expression(b.left,false);expression(b.right,false);}
        }
        else if(e instanceof Ast.Unary u)expression(u.value,false);
        else if(e instanceof Ast.TypeTest t)expression(t.value,false);
        else if(e instanceof Ast.TypeCast c)expression(c.value,false);
        else if(e instanceof Ast.Interpolated i){for(Ast.Expr item:i.parts)expression(item,false);}
        else if(e instanceof Ast.Member m)expression(m.object,false);
        else if(e instanceof Ast.MethodCall m){expression(m.object,false);
            for(Ast.Argument a:m.arguments)expression(a.value(),false);}
        else if(e instanceof Ast.Call c){if(c.callee!=null)excluded.add(c.callee);
            for(Ast.Argument a:c.arguments)expression(a.value(),false);}
        else if(e instanceof Ast.NewObject n){for(Ast.Argument a:n.arguments)expression(a.value(),false);}
        else if(e instanceof Ast.AnonymousClass anon){
            for(Ast.Argument a:anon.superArguments)expression(a.value(),false);
            excluded.addAll(anon.captures);
        }
        else if(e instanceof Ast.MethodRef ref){
            if(ref.boundReceiverExpr!=null)expression(ref.boundReceiverExpr,false);
            if(ref.desugared!=null)excluded.addAll(ref.desugared.captures);
        }
        else if(e instanceof Ast.WhenExpr when){
            expression(when.subject,false);
            for(Ast.WhenCase c:when.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)expression(pat.value,false);
                if(c.blockBody!=null){statements(c.blockBody.statements(),0);statements(c.blockBody.statements(),1);}
                expression(c.exprBody,false);
            }
        }
        else if(e instanceof Ast.ListLiteral l){for(Ast.Expr item:l.items)expression(item,false);}
        else if(e instanceof Ast.Lambda lambda)excluded.addAll(lambda.captures);
    }
}
