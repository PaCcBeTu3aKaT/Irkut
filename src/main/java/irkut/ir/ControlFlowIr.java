package irkut.ir;

import irkut.ast.Ast;
import java.util.ArrayList;
import java.util.List;

/**
 * Conservative whole-method control-flow graph. Branching statements have
 * identity-preserving nodes; straight-line statements are grouped into one
 * basic block. Implicit exceptional exits, catches, cleanup,
 * loops and abrupt exits are represented by distinct edges. The graph
 * intentionally over-approximates Java exceptions, including unchecked ones:
 * it is safe for liveness and reachability analyses, not a replacement for
 * the backend's exact JVM exception-table construction.
 */
public final class ControlFlowIr {
    private ControlFlowIr() {}
    public record Block(int id, Ast.Stmt statement, String kind) {}
    public record Edge(int from, int to, String kind) {}
    public record Graph(List<Block> blocks, List<Edge> edges, int entry,
                        int normalExit, int returnExit, int exceptionalExit, boolean complete) {
        public boolean hasExceptionalEdge() {return edges.stream().anyMatch(e->e.kind.equals("exception"));}
    }
    private record Context(int breaking,int continuing,int returning,int throwing) {}
    private static final class GraphLimit extends RuntimeException {
        private static final long serialVersionUID=1L;
    }
    private static final class Builder {
        private static final int MAX_BLOCKS=20_000;
        final List<Block> blocks=new ArrayList<>();
        final List<Edge> edges=new ArrayList<>();
        int node(Ast.Stmt stmt,String kind) {
            // Finally can be duplicated for several exits; bound the analysis
            // to keep even deeply nested cleanup code compilable.
            if(blocks.size()>=MAX_BLOCKS)throw new GraphLimit();
            int id=blocks.size();blocks.add(new Block(id,stmt,kind));return id;
        }
        void edge(int from,int to,String kind) {if(to>=0)edges.add(new Edge(from,to,kind));}
        int block(List<Ast.Stmt> stmts,int next,Context ctx) {
            int successor=next;
            for(int i=stmts.size()-1;i>=0;i--)successor=stmt(stmts.get(i),successor,ctx);
            return successor;
        }
        int throwable(Ast.Stmt stmt,int next,Context ctx) {
            int node=node(stmt,"stmt");edge(node,next,"normal");
            // Even arithmetic, boxing or string conversions can throw;
            // a conservative exceptional edge is safe for analyses.
            edge(node,ctx.throwing,"exception");
            return node;
        }
        int stmt(Ast.Stmt stmt,int next,Context ctx) {
            if(stmt instanceof Ast.Block b)return block(b.statements(),next,ctx);
            if(stmt instanceof Ast.If s) {
                int check=node(s,"if");
                int yes=block(s.thenBlock().statements(),next,ctx);
                int no=s.elseBlock()==null?next:block(s.elseBlock().statements(),next,ctx);
                edge(check,yes,"true");edge(check,no,"false");edge(check,ctx.throwing,"exception");
                return check;
            }
            if(stmt instanceof Ast.WhenStmt w) {
                int check=node(w,"when");
                boolean hasElse=false;
                for(Ast.WhenCase c:w.cases) {
                    if(c.isElse)hasElse=true;
                    int branch=c.blockBody==null?next:block(c.blockBody.statements(),next,ctx);
                    edge(check,branch,c.isElse?"else":"case");
                }
                if(!hasElse)edge(check,next,"fallthrough");
                edge(check,ctx.throwing,"exception");
                return check;
            }
            if(stmt instanceof Ast.While s) {
                int check=node(s,"while");
                int latch=node(null,"while-latch");
                edge(latch,check,"back-edge");
                Context inside=new Context(next,latch,ctx.returning,ctx.throwing);
                int body=block(s.body().statements(),latch,inside);
                edge(check,body,"true");edge(check,next,"false");edge(check,ctx.throwing,"exception");
                return check;
            }
            if(stmt instanceof Ast.ForRange s) {
                int check=node(s,"for-range");
                int step=node(null,"for-range-step");
                Context inside=new Context(next,step,ctx.returning,ctx.throwing);
                int body=block(s.body.statements(),step,inside);
                edge(check,body,"next");edge(check,next,"done");edge(check,ctx.throwing,"exception");
                edge(step,check,"back-edge");edge(step,ctx.throwing,"exception");
                return check;
            }
            if(stmt instanceof Ast.ForEach s) {
                int check=node(s,"for-each");
                int latch=node(null,"for-each-latch");
                edge(latch,check,"back-edge");
                Context inside=new Context(next,latch,ctx.returning,ctx.throwing);
                int body=block(s.body.statements(),latch,inside);
                edge(check,body,"next");edge(check,next,"done");edge(check,ctx.throwing,"exception");
                return check;
            }
            if(stmt instanceof Ast.Break) {
                int id=node(stmt,"break");edge(id,ctx.breaking,"break");return id;
            }
            if(stmt instanceof Ast.Continue) {
                int id=node(stmt,"continue");edge(id,ctx.continuing,"continue");return id;
            }
            if(stmt instanceof Ast.Return) {
                int id=node(stmt,"return");edge(id,ctx.returning,"return");
                edge(id,ctx.throwing,"exception");return id;
            }
            if(stmt instanceof Ast.Throw) {
                int id=node(stmt,"throw");edge(id,ctx.throwing,"exception");return id;
            }
            if(stmt instanceof Ast.TryCatch tc) {
                // Cleanup is replicated per outgoing control-flow category.
                int cleanNormal=clean(tc.finallyBlock,next,ctx);
                int cleanReturn=clean(tc.finallyBlock,ctx.returning,ctx);
                int cleanThrow=clean(tc.finallyBlock,ctx.throwing,ctx);
                int cleanBreak=clean(tc.finallyBlock,ctx.breaking,ctx);
                int cleanContinue=clean(tc.finallyBlock,ctx.continuing,ctx);
                Context inner=new Context(cleanBreak,cleanContinue,cleanReturn,cleanThrow);
                int dispatch=node(tc,"catch-dispatch");
                // A thrown exception may not match any catch type.
                edge(dispatch,cleanThrow,"uncaught");
                for(Ast.Catch handler:tc.catches) {
                    int catchNode=node(null,"catch:"+handler.typeName);
                    int catchBody=block(handler.body.statements(),cleanNormal,inner);
                    edge(dispatch,catchNode,"catch");edge(catchNode,catchBody,"normal");
                }
                Context inTry=new Context(cleanBreak,cleanContinue,cleanReturn,dispatch);
                int begin=block(tc.body.statements(),cleanNormal,inTry);
                int id=node(tc,"try");edge(id,begin,"normal");return id;
            }
            if(stmt instanceof Ast.Using using) {
                // Lowered resource cleanup is authoritative when available.
                if(using.lowered!=null)return block(using.lowered.statements(),next,ctx);
                int id=node(using,"using");
                int body=block(using.body.statements(),next,ctx);
                edge(id,body,"normal");edge(id,ctx.throwing,"exception");
                return id;
            }
            return throwable(stmt,next,ctx);
        }
        int clean(Ast.Block fin,int target,Context outer) {
            if(fin==null)return target;
            int entry=node(null,"finally-entry");
            edge(entry,block(fin.statements(),target,outer),"finally");
            return entry;
        }
    }
    private static boolean linear(List<Ast.Stmt> statements) {
        for(Ast.Stmt statement:statements) {
            if(statement instanceof Ast.Block b) {
                if(!linear(b.statements()))return false;
            }else if(statement instanceof Ast.If || statement instanceof Ast.WhenStmt ||
                    statement instanceof Ast.While ||
                    statement instanceof Ast.ForEach || statement instanceof Ast.ForRange ||
                    statement instanceof Ast.TryCatch || statement instanceof Ast.Using ||
                    statement instanceof Ast.Break || statement instanceof Ast.Continue)
                return false;
        }
        return true;
    }
    private static Ast.Stmt terminal(List<Ast.Stmt> statements) {
        for(Ast.Stmt statement:statements) {
            if(statement instanceof Ast.Return || statement instanceof Ast.Throw)return statement;
            if(statement instanceof Ast.Block b) {
                Ast.Stmt nested=terminal(b.statements());
                if(nested!=null)return nested;
            }
        }
        return null;
    }
    public static Graph build(List<Ast.Stmt> stmts) {
        Builder b=new Builder();
        try {
            int normal=b.node(null,"exit"), ret=b.node(null,"return-exit"), thrown=b.node(null,"exception-exit");
            if(linear(stmts)) {
                // A sequence with no control-flow split is a single basic
                // block, regardless of its number of assignments. This avoids
                // quadratic analysis overhead on large straight-line methods.
                int entry=b.node(null,"linear-basic-block");
                Ast.Stmt last=terminal(stmts);
                b.edge(entry,last instanceof Ast.Throw?thrown:
                    last instanceof Ast.Return?ret:normal,"normal");
                b.edge(entry,thrown,"exception");
                return new Graph(List.copyOf(b.blocks),List.copyOf(b.edges),entry,normal,ret,thrown,true);
            }
            int start=b.block(stmts,normal,new Context(normal,normal,ret,thrown));
            return new Graph(List.copyOf(b.blocks),List.copyOf(b.edges),start,normal,ret,thrown,true);
        }catch(GraphLimit limit) {
            // Correctness takes priority over metadata completeness: a large
            // graph never prevents an otherwise valid program from compiling.
            return new Graph(List.of(),List.of(),-1,-1,-1,-1,false);
        }
    }
}
