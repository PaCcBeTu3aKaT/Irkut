package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Method-local forward value analysis. Every assignment defines a new logical version;
 * branches meet at an explicit join (unknown values are not propagated). Loop-carried
 * definitions are invalidated before analyzing loop bodies, including the first test.
 * No source tree is rewritten, and no effecting expression is removed or reordered.
 */
public final class LocalFlowIr {
    public record Constant(Type type, Object value) {}
    public record Edge(int from, int to, String kind) {}
    public record Phi(Symbol variable, int block, int incomingCount) {}
    public record Result(Map<Ast.Name,Constant> values, List<Edge> edges, List<Phi> joins,
                         int blocks, int propagatedReads) {}

    private final IdentityHashMap<Ast.Name,Constant> reads = new IdentityHashMap<>();
    private final Set<Ast.Name> invalidReads = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Edge> edges = new ArrayList<>();
    private final List<Phi> phis = new ArrayList<>();
    private int blockCount=1;
    private static final class Env extends IdentityHashMap<Symbol,Constant> {
        Env copy() {Env copy = new Env();copy.putAll(this);return copy;}
    }
    private static boolean supported(Type type) {
        return type==Type.BYTE||type==Type.SHORT||type==Type.CHAR||
               type==Type.INT||type==Type.LONG||type==Type.FLOAT||type==Type.DOUBLE||type==Type.BOOL;
    }
    public static Result analyze(List<Ast.Stmt> statements) {
        LocalFlowIr analyzer = new LocalFlowIr();
        analyzer.statements(statements,new Env(),0);
        return new Result(Map.copyOf(analyzer.reads),List.copyOf(analyzer.edges),
                List.copyOf(analyzer.phis),analyzer.blockCount,analyzer.reads.size());
    }
    private int nextBlock(){return blockCount++;}
    private void edge(int from,int to,String kind){edges.add(new Edge(from,to,kind));}
    private void statements(List<Ast.Stmt> statements,Env env,int block) {
        for(Ast.Stmt statement:statements) statement(statement,env,block);
    }
    private Constant recordExpr(Ast.Expr expr,Env env) {
        if(expr==null)return null;
        IdentityHashMap<Ast.Name,Constant> exprReads = new IdentityHashMap<>();
        visit(expr,env,exprReads);
        // Values are snapshotted at each use, not looked up at emission time.
        for(var item:exprReads.entrySet()) {
            Ast.Name name=item.getKey();
            Constant previous=reads.get(name);
            if(!invalidReads.contains(name)) {
                if(reads.containsKey(name)&&!Objects.equals(previous,item.getValue())) {
                    reads.remove(name);invalidReads.add(name);
                }else reads.put(name,item.getValue());
            }
        }
        var node = new TypedExpressionIr(exprReads).node(expr);
        if(!node.constant() || !supported(node.type()) || node.value()==null)return null;
        return new Constant(node.type(),node.value());
    }
    private void visit(Ast.Expr expr,Env env, IdentityHashMap<Ast.Name,Constant> dst) {
        if(expr instanceof Ast.Name name) {
            if(name.field==null && name.symbol!=null && !name.symbol.mutableCapture
                    && !name.symbol.narrowedFromNullable && name.symbol.flowSource==null) {
                Constant value=env.get(name.symbol);
                if(value!=null && value.type()==name.type)dst.put(name,value);
            }
        } else if(expr instanceof Ast.Unary unary)visit(unary.value,env,dst);
        else if(expr instanceof Ast.TypeTest test)visit(test.value,env,dst);
        else if(expr instanceof Ast.TypeCast cast)visit(cast.value,env,dst);
        else if(expr instanceof Ast.Binary binary){visit(binary.left,env,dst);visit(binary.right,env,dst);}
        else if(expr instanceof Ast.Interpolated interpolated)
            for(Ast.Expr part:interpolated.parts)visit(part,env,dst);
        else if(expr instanceof Ast.Member member)visit(member.object,env,dst);
        else if(expr instanceof Ast.MethodCall call){
            visit(call.object,env,dst);
            for(Ast.Argument arg:call.arguments)visit(arg.value(),env,dst);
        } else if(expr instanceof Ast.Call call){
            for(Ast.Argument arg:call.arguments)visit(arg.value(),env,dst);
        } else if(expr instanceof Ast.NewObject object){
            for(Ast.Argument arg:object.arguments)visit(arg.value(),env,dst);
        } else if(expr instanceof Ast.ListLiteral literal){
            for(Ast.Expr part:literal.items)visit(part,env,dst);
        } else if(expr instanceof Ast.AnonymousClass anon){
            for(Ast.Argument arg:anon.superArguments)visit(arg.value(),env,dst);
        } else if(expr instanceof Ast.MethodRef ref){
            if(ref.boundReceiverExpr!=null)visit(ref.boundReceiverExpr,env,dst);
        } else if(expr instanceof Ast.WhenExpr when){
            if(when.subject!=null)visit(when.subject,env,dst);
            Set<Symbol> writes=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            for(Ast.WhenCase c:when.cases){
                if(c.blockBody!=null)collectWrites(c.blockBody,writes);
            }
            for(Symbol sym:writes)env.remove(sym);
        }
        // Lambdas are compiled in another method: never propagate ambient mutable locals into them.
    }
    /** Conservative branch facts; only value-stable, unaliased primitive locals. */
    private void assume(Ast.Expr condition, boolean truth, Env env) {
        if(condition instanceof Ast.Unary unary && (unary.operator.equals("не")||unary.operator.equals("!"))) {
            assume(unary.value,!truth,env);
            return;
        }
        if(condition instanceof Ast.Name name && name.type==Type.BOOL) {
            assumeLocal(name,new Constant(Type.BOOL,truth),env);
            return;
        }
        if(!(condition instanceof Ast.Binary binary))return;
        if(!binary.operator.equals("==")&&!binary.operator.equals("!="))return;
        // Equality determines a value only along the matching branch.
        if(truth!=binary.operator.equals("=="))return;
        assumeEquality(binary.left,binary.right,env);
        assumeEquality(binary.right,binary.left,env);
    }
    private void assumeEquality(Ast.Expr lhs,Ast.Expr rhs,Env env) {
        if(!(lhs instanceof Ast.Name name) || rhs.type!=name.type ||
                !supported(name.type) || name.type==Type.FLOAT || name.type==Type.DOUBLE)return;
        if(!(rhs instanceof Ast.Literal))return;
        var node=new TypedExpressionIr().node(rhs);
        if(node.constant() && node.value()!=null)
            assumeLocal(name,new Constant(name.type,node.value()),env);
    }
    private void assumeLocal(Ast.Name name,Constant value,Env env) {
        if(name.field!=null||name.symbol==null||name.symbol.mutableCapture ||
                name.symbol.narrowedFromNullable||name.symbol.flowSource!=null ||
                name.symbol.type!=name.type)return;
        env.put(name.symbol,value);
    }
    /** Only proven non-fallthrough tails are excluded from a CFG merge. */
    private static boolean exits(Ast.Block block) {
        if(block==null || block.statements().isEmpty())return false;
        return exits(block.statements().getLast());
    }
    private static boolean exits(Ast.Stmt stmt) {
        if(stmt instanceof Ast.Return || stmt instanceof Ast.Throw)return true;
        if(stmt instanceof Ast.Block block)return exits(block);
        if(stmt instanceof Ast.If cond)return cond.elseBlock()!=null &&
                exits(cond.thenBlock()) && exits(cond.elseBlock());
        return false;
    }
    private void statement(Ast.Stmt s,Env env,int block) {
        if(s instanceof Ast.Var var){
            Constant initial=recordExpr(var.init,env);
            if(var.symbol!=null){
                if(initial!=null && initial.type()==var.symbol.type && !var.symbol.mutableCapture)
                    env.put(var.symbol,initial);
                else env.remove(var.symbol);
            }
        } else if(s instanceof Ast.Assign assign){
            Constant value=recordExpr(assign.value,env);
            if(assign.symbol!=null) {
                // Compound stores need an additional operation; leave them conservatively unknown.
                if(assign.operator.equals("=") && value!=null && value.type()==assign.symbol.type
                        && !assign.symbol.mutableCapture)env.put(assign.symbol,value);
                else env.remove(assign.symbol);
            }
        } else if(s instanceof Ast.ExpressionStmt expression)recordExpr(expression.value(),env);
        else if(s instanceof Ast.Print print){recordExpr(print.value(),env);recordExpr(print.end(),env);}
        else if(s instanceof Ast.Return ret)recordExpr(ret.value(),env);
        else if(s instanceof Ast.Throw thrown)recordExpr(thrown.value(),env);
        else if(s instanceof Ast.MemberAssign assign){recordExpr(assign.member,env);recordExpr(assign.value,env);}
        else if(s instanceof Ast.IndexAssign assign){
            recordExpr(assign.receiver,env);recordExpr(assign.index,env);recordExpr(assign.value,env);
        } else if(s instanceof Ast.Block nested)statements(nested.statements(),env,block);
        else if(s instanceof Ast.If cond){
            Constant known=recordExpr(cond.condition(),env);
            // Flow-sensitive branch selection: do not merge definitions from
            // a branch that cannot execute. Only pure proven constants qualify.
            if(known!=null && known.type()==Type.BOOL && known.value() instanceof Boolean truth) {
                int reachable=nextBlock();
                edge(block,reachable,truth?"constant-true":"constant-false");
                if(truth)statements(cond.thenBlock().statements(),env,reachable);
                else if(cond.elseBlock()!=null)statements(cond.elseBlock().statements(),env,reachable);
                return;
            }
            int thenBlock=nextBlock(), elseBlock=nextBlock(), merge=nextBlock();
            edge(block,thenBlock,"true");edge(block,elseBlock,"false");
            Env before=env.copy(), left=before.copy(), right=before.copy();
            assume(cond.condition(),true,left);
            assume(cond.condition(),false,right);
            statements(cond.thenBlock().statements(),left,thenBlock);
            if(cond.elseBlock()!=null)statements(cond.elseBlock().statements(),right,elseBlock);
            boolean leftAlive=!exits(cond.thenBlock());
            boolean rightAlive=cond.elseBlock()==null || !exits(cond.elseBlock());
            if(leftAlive)edge(thenBlock,merge,"join");
            if(rightAlive)edge(elseBlock,merge,"join");
            env.clear();
            if(!leftAlive) {if(rightAlive)env.putAll(right);return;}
            if(!rightAlive){env.putAll(left);return;}
            for(Symbol symbol:before.keySet()) {
                Constant l=left.get(symbol),r=right.get(symbol);
                if(l!=null && l.equals(r))env.put(symbol,l);
                else if(!Objects.equals(l,r))phis.add(new Phi(symbol,merge,2));
            }
            // Symbols first defined in both branches may be visible afterwards via their symbols.
            for(Symbol symbol:left.keySet())if(!before.containsKey(symbol)&&
                    left.get(symbol).equals(right.get(symbol)))env.put(symbol,left.get(symbol));
        } else if(s instanceof Ast.While loop){
            int header=nextBlock(), body=nextBlock(), end=nextBlock();
            edge(block,header,"entry");edge(header,body,"true");
            edge(header,end,"false");edge(body,header,"backedge");
            Set<Symbol> writes=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            collectWrites(loop.body(),writes);
            Env scoped=env.copy();
            for(Symbol symbol:writes){scoped.remove(symbol);phis.add(new Phi(symbol,header,2));}
            recordExpr(loop.condition(),scoped);
            statements(loop.body().statements(),scoped,body);
            for(Symbol symbol:writes)env.remove(symbol);
        } else if(s instanceof Ast.ForRange loop){
            recordExpr(loop.first,env);recordExpr(loop.last,env);
            int header=nextBlock(),body=nextBlock(),end=nextBlock();
            edge(block,header,"entry");edge(header,body,"range");edge(header,end,"done");edge(body,header,"backedge");
            Set<Symbol>writes=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            collectWrites(loop.body,writes);
            if(loop.variable!=null)writes.add(loop.variable);
            Env scoped=env.copy();for(Symbol symbol:writes){scoped.remove(symbol);phis.add(new Phi(symbol,header,2));}
            statements(loop.body.statements(),scoped,body);
            for(Symbol symbol:writes)env.remove(symbol);
        } else if(s instanceof Ast.ForEach loop){
            recordExpr(loop.collection,env);
            int header=nextBlock(),body=nextBlock(),end=nextBlock();
            edge(block,header,"entry");edge(header,body,"next");edge(header,end,"done");edge(body,header,"backedge");
            Set<Symbol>writes=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            collectWrites(loop.body,writes);
            if(loop.variable!=null)writes.add(loop.variable);
            Env scoped=env.copy();for(Symbol symbol:writes){scoped.remove(symbol);phis.add(new Phi(symbol,header,2));}
            statements(loop.body.statements(),scoped,body);
            for(Symbol symbol:writes)env.remove(symbol);
        } else if(s instanceof Ast.TryCatch tryCatch){
            // Exceptional edges, finally and cleanup duplication need a separate fixed-point analysis.
            // Never use value propagation across this boundary.
            env.clear();
            int tryBlock=nextBlock(),end=nextBlock();edge(block,tryBlock,"try");
            statements(tryCatch.body.statements(),new Env(),tryBlock);
            for(Ast.Catch handler:tryCatch.catches){
                int handlerBlock=nextBlock();edge(tryBlock,handlerBlock,"exception");
                statements(handler.body.statements(),new Env(),handlerBlock);edge(handlerBlock,end,"join");
            }
            if(tryCatch.finallyBlock!=null) {
                // The compiler may emit this body several times in different states.
                // Do not analyze it until a dedicated exception CFG is implemented.
            }
            edge(tryBlock,end,"normal");
        } else if(s instanceof Ast.Using){env.clear();}
        else if(s instanceof Ast.ThisCall call){
            for(Ast.Argument arg:call.arguments())recordExpr(arg.value(),env);
        } else if(s instanceof Ast.WhenStmt when){
            recordExpr(when.subject,env);
            int end=nextBlock();
            for(Ast.WhenCase c:when.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)recordExpr(pat.value,env);
                int branchBlock=nextBlock();
                edge(block,branchBlock,c.isElse?"else":"case");
                if(c.blockBody!=null)statements(c.blockBody.statements(),new Env(),branchBlock);
                edge(branchBlock,end,"join");
            }
            env.clear();
        }
    }
    private void collectWrites(Ast.Stmt stmt,Set<Symbol> writes){
        if(stmt instanceof Ast.Var v){if(v.symbol!=null)writes.add(v.symbol);}
        else if(stmt instanceof Ast.Assign a){if(a.symbol!=null)writes.add(a.symbol);}
        else if(stmt instanceof Ast.Block b){for(Ast.Stmt child:b.statements())collectWrites(child,writes);}
        else if(stmt instanceof Ast.If cond){collectWrites(cond.thenBlock(),writes);if(cond.elseBlock()!=null)collectWrites(cond.elseBlock(),writes);}
        else if(stmt instanceof Ast.WhenStmt when){for(Ast.WhenCase c:when.cases)if(c.blockBody!=null)collectWrites(c.blockBody,writes);}
        else if(stmt instanceof Ast.While loop)collectWrites(loop.body(),writes);
        else if(stmt instanceof Ast.ForRange loop){if(loop.variable!=null)writes.add(loop.variable);collectWrites(loop.body,writes);}
        else if(stmt instanceof Ast.ForEach loop){if(loop.variable!=null)writes.add(loop.variable);collectWrites(loop.body,writes);}
        else if(stmt instanceof Ast.TryCatch t){
            collectWrites(t.body,writes);
            for(Ast.Catch c:t.catches)collectWrites(c.body,writes);
            if(t.finallyBlock!=null)collectWrites(t.finallyBlock,writes);
        }
    }
}
