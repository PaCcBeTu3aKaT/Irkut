package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.*;

/**
 * Structured SSA renaming for supported local variables. Definition versions are
 * unique per write, join blocks contain real phi operands, and loop headers use
 * back-edge phi operands. Version references are symbol-identity based.
 *
 * Any method with exception handlers or abrupt loop exits is handled by the
 * established non-SSA analysis until those CFG edges can be modeled exactly.
 * Only safe scalar constants are exported to the backend; SSA metadata is not
 * serialized into the user-visible .class ABI.
 */
public final class SsaIr {
    private SsaIr() {}
    public record Def(int id, Symbol symbol, int block, String kind, Ast.Expr expression, List<Integer> inputs) {}
    public record Edge(int source, int target, String label) {}
    public record Use(Ast.Name node, int definition, int block) {}
    public record Result(List<Def> definitions,List<Edge> edges,List<Use> uses,int blocks,
                         Map<Ast.Name, LocalFlowIr.Constant> constants,
                         Map<Integer, Set<Integer>> dominators) {}
    private static final class State extends IdentityHashMap<Symbol,Integer> {
        State duplicate(){State copy=new State();copy.putAll(this);return copy;}
    }
    private final List<Def> defs=new ArrayList<>();
    private final List<Edge> edges=new ArrayList<>();
    private final List<Use> uses=new ArrayList<>();
    private final IdentityHashMap<Symbol,Integer> entryDefs=new IdentityHashMap<>();
    private int nextId=0, nextBlock=1;
    private int block(){return nextBlock++;}
    private int define(Symbol sym,int where,String kind,Ast.Expr expr,List<Integer> incoming){
        int id=nextId++;
        defs.add(new Def(id,sym,where,kind,expr,List.copyOf(incoming)));
        return id;
    }
    private int version(Symbol symbol,State state) {
        Integer current=state.get(symbol);
        if(current!=null)return current;
        Integer entry=entryDefs.get(symbol);
        if(entry==null){entry=define(symbol,0,"entry",null,List.of());entryDefs.put(symbol,entry);}
        state.put(symbol,entry);
        return entry;
    }
    private void read(Ast.Expr expr,State state,int block){
        if(expr==null)return;
        if(expr instanceof Ast.Name name) {
            if(name.symbol!=null && name.field==null)uses.add(new Use(name,version(name.symbol,state),block));
        } else if(expr instanceof Ast.Unary u)read(u.value,state,block);
        else if(expr instanceof Ast.TypeTest t)read(t.value,state,block);
        else if(expr instanceof Ast.TypeCast c)read(c.value,state,block);
        else if(expr instanceof Ast.Binary b){read(b.left,state,block);read(b.right,state,block);}
        else if(expr instanceof Ast.Interpolated i){for(Ast.Expr part:i.parts)read(part,state,block);}
        else if(expr instanceof Ast.Call call){for(Ast.Argument a:call.arguments)read(a.value(),state,block);}
        else if(expr instanceof Ast.MethodCall call){read(call.object,state,block);for(Ast.Argument a:call.arguments)read(a.value(),state,block);}
        else if(expr instanceof Ast.Member m)read(m.object,state,block);
        else if(expr instanceof Ast.NewObject obj){for(Ast.Argument a:obj.arguments)read(a.value(),state,block);}
        else if(expr instanceof Ast.ListLiteral list){for(Ast.Expr a:list.items)read(a,state,block);}
        else if(expr instanceof Ast.AnonymousClass anon){for(Ast.Argument a:anon.superArguments)read(a.value(),state,block);}
        else if(expr instanceof Ast.MethodRef ref){if(ref.boundReceiverExpr!=null)read(ref.boundReceiverExpr,state,block);}
        else if(expr instanceof Ast.WhenExpr when){
            read(when.subject,state,block);
            Set<Symbol> writes=Collections.newSetFromMap(new IdentityHashMap<>());
            for(Ast.WhenCase c:when.cases){
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)read(pat.value,state,block);
                if(c.blockBody!=null)written(c.blockBody,writes);
            }
            for(Symbol sym:writes)state.put(sym,define(sym,block,"unknown",null,List.of()));
        }
        // Captured lambda body has a separate JVM method and its own SSA scope.
    }
    private static void written(Ast.Stmt s,Set<Symbol> dest){
        if(s instanceof Ast.Var v && v.symbol!=null)dest.add(v.symbol);
        else if(s instanceof Ast.Assign a && a.symbol!=null && a.field==null)dest.add(a.symbol);
        else if(s instanceof Ast.Block b){for(Ast.Stmt c:b.statements())written(c,dest);}
        else if(s instanceof Ast.If i){written(i.thenBlock(),dest);if(i.elseBlock()!=null)written(i.elseBlock(),dest);}
        else if(s instanceof Ast.WhenStmt w){for(Ast.WhenCase c:w.cases)if(c.blockBody!=null)written(c.blockBody,dest);}
        else if(s instanceof Ast.While w)written(w.body(),dest);
        else if(s instanceof Ast.ForRange f){if(f.variable!=null)dest.add(f.variable);written(f.body,dest);}
        else if(s instanceof Ast.ForEach f){if(f.variable!=null)dest.add(f.variable);written(f.body,dest);}
        else if(s instanceof Ast.TryCatch t){
            written(t.body,dest);
            for(Ast.Catch c:t.catches)written(c.body,dest);
            if(t.finallyBlock!=null)written(t.finallyBlock,dest);
        }else if(s instanceof Ast.Using u){
            if(u.lowered!=null)written(u.lowered,dest);
            else written(u.body,dest);
        }
    }
    /** Break/continue invalidate all loop-carried SSA assumptions at the exit. */
    private static boolean loopExit(Ast.Stmt s){
        if(s instanceof Ast.Break || s instanceof Ast.Continue)return true;
        if(s instanceof Ast.Block b)return b.statements().stream().anyMatch(SsaIr::loopExit);
        if(s instanceof Ast.If i)return loopExit(i.thenBlock()) || (i.elseBlock()!=null && loopExit(i.elseBlock()));
        if(s instanceof Ast.WhenStmt w){
            for(Ast.WhenCase c:w.cases)if(c.blockBody!=null && loopExit(c.blockBody))return true;
            return false;
        }
        if(s instanceof Ast.TryCatch t){
            if(loopExit(t.body) || (t.finallyBlock!=null && loopExit(t.finallyBlock)))return true;
            for(Ast.Catch c:t.catches)if(loopExit(c.body))return true;
        }
        if(s instanceof Ast.Using u)return loopExit(u.body);
        return false;
    }
    private static boolean returns(Ast.Block b){
        if(b==null||b.statements().isEmpty())return false;
        Ast.Stmt s=b.statements().getLast();
        if(s instanceof Ast.Return)return true;
        if(s instanceof Ast.Block nested)return returns(nested);
        if(s instanceof Ast.If i)return i.elseBlock()!=null && returns(i.thenBlock()) && returns(i.elseBlock());
        return false;
    }
    /** Exit block and reachability of the normal continuation after a statement. */
    private record Flow(int exit, boolean live) {}

    private Flow process(List<Ast.Stmt> all,State state,int at) {
        int current=at;
        for(Ast.Stmt s:all){
            if(s instanceof Ast.Var v){
                read(v.init,state,current);
                if(v.symbol!=null)state.put(v.symbol,define(v.symbol,current,"assign",v.init,List.of()));
            }else if(s instanceof Ast.Assign a){
                read(a.value,state,current);
                if(a.symbol!=null && a.field==null){
                    if(!a.operator.equals("="))version(a.symbol,state);
                    state.put(a.symbol,define(a.symbol,current,a.operator.equals("=")?"assign":"unknown",a.value,List.of()));
                }
            }else if(s instanceof Ast.ExpressionStmt e)read(e.value(),state,current);
            else if(s instanceof Ast.Return r){
                read(r.value(),state,current);
                return new Flow(current,false);
            }else if(s instanceof Ast.Throw t){
                read(t.value(),state,current);
                return new Flow(current,false);
            }else if(s instanceof Ast.Print p){read(p.value(),state,current);read(p.end(),state,current);}
            else if(s instanceof Ast.MemberAssign a){read(a.member,state,current);read(a.value,state,current);}
            else if(s instanceof Ast.IndexAssign a){read(a.receiver,state,current);read(a.index,state,current);read(a.value,state,current);}
            else if(s instanceof Ast.Block block) {
                Flow next=process(block.statements(),state,current);
                current=next.exit();
                if(!next.live())return next;
            }else if(s instanceof Ast.If i){
                read(i.condition(),state,current);
                int left=block(),right=block(),join=block();
                edges.add(new Edge(current,left,"true"));edges.add(new Edge(current,right,"false"));
                State yes=state.duplicate(),no=state.duplicate();
                Flow leftFlow=process(i.thenBlock().statements(),yes,left);
                Flow rightFlow=i.elseBlock()!=null?process(i.elseBlock().statements(),no,right):new Flow(right,true);
                boolean aliveYes=leftFlow.live(),aliveNo=rightFlow.live();
                if(aliveYes)edges.add(new Edge(leftFlow.exit(),join,"join"));
                if(aliveNo)edges.add(new Edge(rightFlow.exit(),join,"join"));
                if(!aliveYes&&!aliveNo)return new Flow(join,false);
                Set<Symbol> variables=Collections.newSetFromMap(new IdentityHashMap<>());
                variables.addAll(yes.keySet());variables.addAll(no.keySet());
                state.clear();
                for(Symbol symbol:variables){
                    if(!aliveYes){state.put(symbol,version(symbol,no));continue;}
                    if(!aliveNo){state.put(symbol,version(symbol,yes));continue;}
                    int l=version(symbol,yes),r=version(symbol,no);
                    state.put(symbol,l==r?l:define(symbol,join,"phi",null,List.of(l,r)));
                }
                current=join;
            }else if(s instanceof Ast.While w){
                current=loop(w.condition(),w.body(),state,current,null,null);
            }else if(s instanceof Ast.ForRange f){
                read(f.first,state,current);read(f.last,state,current);
                current=loop(null,f.body,state,current,f.variable,null);
            }else if(s instanceof Ast.ForEach f){
                read(f.collection,state,current);
                current=loop(null,f.body,state,current,f.variable,f.iterator);
            }else if(s instanceof Ast.Break || s instanceof Ast.Continue){
                return new Flow(current,false);
            }else if(s instanceof Ast.TryCatch t){
                // All paths entering a handler or finally have potentially
                // different local states. Analyze their internal definitions,
                // but never export facts across an exception boundary.
                int begin=block(),dispatch=block(),join=block();
                edges.add(new Edge(current,begin,"try"));
                edges.add(new Edge(begin,dispatch,"exception"));
                Flow normal=process(t.body.statements(),new State(),begin);
                if(normal.live())edges.add(new Edge(normal.exit(),join,"normal"));
                for(Ast.Catch handler:t.catches){
                    int catchBlock=block();
                    edges.add(new Edge(dispatch,catchBlock,"catch"));
                    Flow recovered=process(handler.body.statements(),new State(),catchBlock);
                    if(recovered.live())edges.add(new Edge(recovered.exit(),join,"join"));
                }
                if(t.finallyBlock!=null){
                    int cleanup=block();edges.add(new Edge(join,cleanup,"finally"));
                    Flow finishing=process(t.finallyBlock.statements(),new State(),cleanup);
                    current=finishing.exit();
                    if(!finishing.live())return finishing;
                }else current=join;
                state.clear();
            }else if(s instanceof Ast.Using using){
                // The lowered AST includes cleanup and exceptional exits.
                // No values survive this boundary without a separate proof.
                int body=block(),join=block();
                edges.add(new Edge(current,body,"using"));
                if(using.lowered!=null)process(using.lowered.statements(),new State(),body);
                else process(using.body.statements(),new State(),body);
                edges.add(new Edge(body,join,"cleanup"));
                current=join;state.clear();
            }else if(s instanceof Ast.ThisCall call){
                for(Ast.Argument a:call.arguments())read(a.value(),state,current);
            }else if(s instanceof Ast.WhenStmt when){
                read(when.subject,state,current);
                int join=block();
                boolean hasElse=false;
                for(Ast.WhenCase c:when.cases){
                    if(c.isElse)hasElse=true;
                    for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)read(pat.value,state,current);
                    int branchBlock=block();
                    edges.add(new Edge(current,branchBlock,c.isElse?"else":"case"));
                    Flow f=c.blockBody!=null?process(c.blockBody.statements(),new State(),branchBlock):new Flow(branchBlock,true);
                    if(f.live())edges.add(new Edge(f.exit(),join,"join"));
                }
                if(!hasElse)edges.add(new Edge(current,join,"fallthrough"));
                current=join;
                state.clear();
            }
        }
        return new Flow(current,true);
    }

    private int loop(Ast.Expr test,Ast.Block body,State state,int parent,Symbol induction,Symbol iterator) {
        int head=block(),inside=block(),exit=block();
        edges.add(new Edge(parent,head,"enter"));edges.add(new Edge(head,inside,"true"));
        edges.add(new Edge(head,exit,"false"));
        Set<Symbol>writes=Collections.newSetFromMap(new IdentityHashMap<>());
        written(body,writes);
        if(induction!=null)writes.add(induction);
        if(iterator!=null)writes.add(iterator);
        State outer=state.duplicate(),header=state.duplicate();
        IdentityHashMap<Symbol,Integer> headers=new IdentityHashMap<>();
        for(Symbol sym:writes){
            int enter=version(sym,outer);
            int phi=define(sym,head,"loop-phi",null,List.of(enter));
            header.put(sym,phi);headers.put(sym,phi);
        }
        read(test,header,head);
        State iteration=header.duplicate();
        if(induction!=null)iteration.put(induction,define(induction,inside,"unknown",null,List.of()));
        Flow bodyFlow=process(body.statements(),iteration,inside);
        if(bodyFlow.live())edges.add(new Edge(bodyFlow.exit(),head,"back-edge"));
        for(Symbol sym:writes){
            int phiId=headers.get(sym);
            Def prior=defs.get(phiId);
            if(bodyFlow.live()){
                int back=version(sym,iteration);
                defs.set(phiId,new Def(phiId,sym,head,"loop-phi",null,List.of(prior.inputs().getFirst(),back)));
            }else{
                // The body cannot return to the header: the zero-iteration path
                // is the only normal exit, so no back-edge phi is necessary.
                defs.set(phiId,new Def(phiId,sym,head,"loop-phi",null,prior.inputs()));
            }
            if(loopExit(body))state.put(sym,define(sym,exit,"unknown",null,List.of()));
            else state.put(sym,phiId);
        }
        return exit;
    }
    private static boolean primitive(Type t) {
        return t==Type.BYTE||t==Type.SHORT||t==Type.CHAR||
               t==Type.INT||t==Type.LONG||t==Type.FLOAT||t==Type.DOUBLE||t==Type.BOOL;
    }
    private static LocalFlowIr.Constant evaluate(Ast.Expr expr,Map<Ast.Name,LocalFlowIr.Constant> known) {
        if(expr==null || !primitive(expr.type))return null;
        TypedExpressionIr.Node node=new TypedExpressionIr(known).node(expr);
        if(node.effect()==TypedExpressionIr.Effect.PURE && node.constant() && node.value()!=null)
            return new LocalFlowIr.Constant(node.type(),node.value());
        return null;
    }
    private static void expressionNames(Ast.Expr e,Set<Ast.Name> names) {
        if(e==null)return;
        if(e instanceof Ast.Name n)names.add(n);
        else if(e instanceof Ast.Unary u)expressionNames(u.value,names);
        else if(e instanceof Ast.TypeTest t)expressionNames(t.value,names);
        else if(e instanceof Ast.TypeCast c)expressionNames(c.value,names);
        else if(e instanceof Ast.Binary b) {
            expressionNames(b.left,names);expressionNames(b.right,names);
        }else if(e instanceof Ast.Interpolated i)
            for(Ast.Expr part:i.parts)expressionNames(part,names);
        else if(e instanceof Ast.Call call)
            for(Ast.Argument a:call.arguments)expressionNames(a.value(),names);
        else if(e instanceof Ast.MethodCall call){
            expressionNames(call.object,names);
            for(Ast.Argument a:call.arguments)expressionNames(a.value(),names);
        }else if(e instanceof Ast.Member m)expressionNames(m.object,names);
        else if(e instanceof Ast.NewObject obj)
            for(Ast.Argument a:obj.arguments)expressionNames(a.value(),names);
        else if(e instanceof Ast.ListLiteral list)
            for(Ast.Expr part:list.items)expressionNames(part,names);
        else if(e instanceof Ast.AnonymousClass anon)
            for(Ast.Argument a:anon.superArguments)expressionNames(a.value(),names);
        else if(e instanceof Ast.MethodRef ref) {
            if(ref.boundReceiverExpr!=null)expressionNames(ref.boundReceiverExpr,names);
        } else if(e instanceof Ast.WhenExpr when) {
            expressionNames(when.subject,names);
            for(Ast.WhenCase c:when.cases) {
                for(Ast.WhenPattern pat:c.patterns)if(!pat.typeCheck)expressionNames(pat.value,names);
                if(c.exprBody!=null)expressionNames(c.exprBody,names);
            }
        }
    }
    /**
     * Compute immediate dominators in reverse postorder (Cooper-Harvey-Kennedy).
     * The old implementation materialized a HashSet of ALL ancestors for each
     * block, requiring quadratic space on long branching functions. Here the
     * tree and Euler intervals are linear-sized; exposed sets are lightweight
     * immutable views with O(1) contains() and no copied ancestor chains.
     */
    private Map<Integer,Set<Integer>> dominance() {
        int count=nextBlock;
        List<List<Integer>> outgoing=new ArrayList<>(count),incoming=new ArrayList<>(count);
        for(int i=0;i<count;i++){outgoing.add(new ArrayList<>());incoming.add(new ArrayList<>());}
        for(Edge edge:edges) {
            outgoing.get(edge.source()).add(edge.target());
            incoming.get(edge.target()).add(edge.source());
        }
        // Explicit DFS stack keeps large methods independent of Java call stack.
        boolean[] seen=new boolean[count];
        List<Integer> post=new ArrayList<>();
        ArrayDeque<int[]> dfs=new ArrayDeque<>();
        seen[0]=true;dfs.push(new int[]{0,0});
        while(!dfs.isEmpty()) {
            int[] top=dfs.peek(); int node=top[0];
            if(top[1]==outgoing.get(node).size()) {
                post.add(node);dfs.pop();
                continue;
            }
            int next=outgoing.get(node).get(top[1]++);
            if(!seen[next]){seen[next]=true;dfs.push(new int[]{next,0});}
        }
        Collections.reverse(post);
        int[] order=new int[count],idom=new int[count];
        Arrays.fill(order,-1);Arrays.fill(idom,-1);
        for(int i=0;i<post.size();i++)order[post.get(i)]=i;
        idom[0]=0;
        boolean changed;
        do {
            changed=false;
            for(int i=1;i<post.size();i++) {
                int block=post.get(i),candidate=-1;
                for(int pred:incoming.get(block)) {
                    if(idom[pred]<0)continue;
                    if(candidate<0){candidate=pred;continue;}
                    int a=candidate,b=pred;
                    while(a!=b) {
                        while(order[a]>order[b])a=idom[a];
                        while(order[b]>order[a])b=idom[b];
                    }
                    candidate=a;
                }
                if(candidate>=0 && idom[block]!=candidate) {
                    idom[block]=candidate;changed=true;
                }
            }
        }while(changed);
        List<List<Integer>> children=new ArrayList<>(count);
        for(int i=0;i<count;i++)children.add(new ArrayList<>());
        int[] depths=new int[count];
        for(int i=1;i<post.size();i++) {
            int b=post.get(i);
            if(idom[b]>=0 && idom[b]!=b)children.get(idom[b]).add(b);
        }
        int[] enter=new int[count],leave=new int[count];
        int time=0;
        ArrayDeque<int[]> tree=new ArrayDeque<>();tree.push(new int[]{0,0});
        enter[0]=++time;
        while(!tree.isEmpty()){
            int[] top=tree.peek(); int node=top[0];
            if(top[1]==children.get(node).size()){
                leave[node]=++time;tree.pop();continue;
            }
            int child=children.get(node).get(top[1]++);
            depths[child]=depths[node]+1;enter[child]=++time;
            tree.push(new int[]{child,0});
        }
        Map<Integer,Set<Integer>> view=new HashMap<>();
        for(int block:post) {
            final int target=block;
            view.put(target,new AbstractSet<>() {
                @Override public int size(){return depths[target]+1;}
                @Override public boolean contains(Object object) {
                    if(!(object instanceof Integer ancestor))return false;
                    int a=ancestor;
                    return a>=0 && a<count && enter[a]>0 &&
                            enter[a]<=enter[target] && leave[target]<=leave[a];
                }
                @Override public Iterator<Integer> iterator(){
                    return new Iterator<>() {
                        private int next=target;
                        @Override public boolean hasNext(){return next>=0;}
                        @Override public Integer next(){
                            if(next<0)throw new NoSuchElementException();
                            int current=next;
                            next=current==0?-1:idom[current];
                            return current;
                        }
                    };
                }
            });
        }
        return Collections.unmodifiableMap(view);
    }
    private Map<Ast.Name,LocalFlowIr.Constant> propagate(Map<Integer,Set<Integer>> dominators) {
        // Symbol definitions form a dependency graph. Use a work queue instead
        // of repeated whole-method scans: this also retracts outdated constants
        // when a phi input becomes non-constant (e.g. a loop back-edge).
        IdentityHashMap<Ast.Name,Integer> useVersions=new IdentityHashMap<>();
        Set<Ast.Name> ambiguousUses=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Use use:uses) {
            Integer old=useVersions.putIfAbsent(use.node(),use.definition());
            if(old!=null && old!=use.definition())ambiguousUses.add(use.node());
        }
        List<Set<Ast.Name>> nameReads=new ArrayList<>(defs.size());
        List<List<Integer>> dependents=new ArrayList<>(defs.size());
        for(int i=0;i<defs.size();i++)dependents.add(new ArrayList<>());
        for(Def def:defs) {
            Set<Ast.Name> readSet=Collections.newSetFromMap(new IdentityHashMap<>());
            expressionNames(def.expression(),readSet);
            nameReads.add(readSet);
            Set<Integer> dependsOn=new HashSet<>(def.inputs());
            for(Ast.Name name:readSet) {
                if(ambiguousUses.contains(name))continue;
                Integer version=useVersions.get(name);
                if(version!=null)dependsOn.add(version);
            }
            for(int predecessor:dependsOn) {
                if(predecessor>=0 && predecessor<defs.size())
                    dependents.get(predecessor).add(def.id());
            }
        }
        Map<Integer,LocalFlowIr.Constant> lattice=new HashMap<>();
        ArrayDeque<Integer> pending=new ArrayDeque<>();
        boolean[] queued=new boolean[defs.size()];
        for(int i=0;i<defs.size();i++){pending.addLast(i);queued[i]=true;}
        int evaluations=0;
        int limit=Math.max(512,defs.size()*32);
        while(!pending.isEmpty()) {
            if(++evaluations>limit)return Map.of(); // Never publish unstable conclusions.
            int id=pending.removeFirst();queued[id]=false;
            Def def=defs.get(id);
            LocalFlowIr.Constant constant=null;
            if(def.kind().equals("assign")) {
                IdentityHashMap<Ast.Name,LocalFlowIr.Constant> reads=new IdentityHashMap<>();
                for(Ast.Name name:nameReads.get(id)) {
                    if(ambiguousUses.contains(name))continue;
                    Integer version=useVersions.get(name);
                    LocalFlowIr.Constant c=version==null?null:lattice.get(version);
                    if(c!=null && c.type()==name.type)reads.put(name,c);
                }
                constant=evaluate(def.expression(),reads);
            } else if(def.kind().endsWith("phi") && !def.inputs().isEmpty()) {
                LocalFlowIr.Constant first=lattice.get(def.inputs().getFirst());
                if(first!=null) {
                    boolean same=true;
                    for(int version:def.inputs())if(!first.equals(lattice.get(version))) {same=false;break;}
                    if(same)constant=first;
                }
            }
            if(!Objects.equals(lattice.get(id),constant)) {
                if(constant==null)lattice.remove(id);
                else lattice.put(id,constant);
                for(int dependent:dependents.get(id))if(!queued[dependent]) {
                    pending.addLast(dependent);queued[dependent]=true;
                }
            }
        }
        IdentityHashMap<Ast.Name,LocalFlowIr.Constant> result=new IdentityHashMap<>();
        for(Use use:uses){
            if(ambiguousUses.contains(use.node()))continue;
            LocalFlowIr.Constant c=lattice.get(use.definition());
            Def definition=defs.get(use.definition());
            // Definitions must dominate their uses (phis are defined at joins).
            // This is a second, independent structural check beyond renaming.
            if(!dominators.getOrDefault(use.block(),Set.of()).contains(definition.block()))continue;
            if(c!=null && c.type()==use.node().type && use.node().symbol!=null &&
                    !use.node().symbol.mutableCapture && !use.node().symbol.narrowedFromNullable &&
                    use.node().symbol.flowSource==null)result.put(use.node(),c);
        }
        return Map.copyOf(result);
    }
    public static Result analyze(List<Ast.Stmt> statements) {
        SsaIr engine=new SsaIr();
        // Exception and cleanup boundaries are represented conservatively;
        // they clear local facts instead of assuming a single predecessor.
        engine.process(statements,new State(),0);
        Map<Integer,Set<Integer>> dominators=engine.dominance();
        return new Result(List.copyOf(engine.defs),List.copyOf(engine.edges),List.copyOf(engine.uses),
                engine.nextBlock,engine.propagate(dominators),dominators);
    }
}
