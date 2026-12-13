package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

final class IntegerRanges {
    private IntegerRanges() {}
    private record Range(long lo, long hi) {
        Range join(Range other) { return new Range(Math.min(lo, other.lo), Math.max(hi, other.hi)); }
    }
    private record Edge(int from, int to) {}
    private static boolean tracked(IrType type) { return type.equals(IrType.INT) || type.equals(IrType.LONG); }
    private static Range full(IrType type) {
        return type.equals(IrType.INT) ? new Range(Integer.MIN_VALUE, Integer.MAX_VALUE) : new Range(Long.MIN_VALUE, Long.MAX_VALUE);
    }
    private static Range get(Range[] state, Mir.Value value) {
        Range range = state[value.id()]; return range == null ? full(value.type()) : range;
    }
    private static void set(Range[] state, Mir.Value value, Range range) {
        if (tracked(value.type())) state[value.id()] = range == null || range.equals(full(value.type())) ? null : range;
    }
    private static Range bounded(IrType type, long lo, long hi) {
        Range all = full(type); return lo < all.lo || hi > all.hi ? all : new Range(lo, hi);
    }
    private static Range transfer(Mir.Instr ins, Range[] state) {
        if (ins.result() == null || !tracked(ins.result().type())) return null;
        IrType type = ins.result().type();
        if (ins instanceof Mir.ConstInstr c && c.literal() instanceof Number n) {
            long x = type.equals(IrType.INT) ? n.intValue() : n.longValue(); return new Range(x, x);
        }
        if (ins instanceof Mir.CopyInstr c && c.source().type().equals(type)) return get(state,c.source());
        if (ins instanceof Mir.ConvertInstr c && c.targetType().equals(type) && tracked(c.source().type())) {
            Range r = get(state,c.source()); return bounded(type,r.lo,r.hi);
        }
        if (ins instanceof Mir.UnaryInstr u && u.operand().type().equals(type) && u.operator().equals("-")) {
            Range r = get(state,u.operand());
            if (r.lo != full(type).lo) return new Range(-r.hi,-r.lo);
        }
        if (!(ins instanceof Mir.BinaryInstr b) || !tracked(b.left().type()) || !tracked(b.right().type()) ||
            (type.equals(IrType.INT) && (!b.left().type().equals(type) || !b.right().type().equals(type)))) return null;
        Range a=get(state,b.left()), c=get(state,b.right());
        try {
            return switch (b.operator()) {
                case "+" -> bounded(type,Math.addExact(a.lo,c.lo),Math.addExact(a.hi,c.hi));
                case "-" -> bounded(type,Math.subtractExact(a.lo,c.hi),Math.subtractExact(a.hi,c.lo));
                case "*" -> {
                    long p=Math.multiplyExact(a.lo,c.lo), q=Math.multiplyExact(a.lo,c.hi), r=Math.multiplyExact(a.hi,c.lo), s=Math.multiplyExact(a.hi,c.hi);
                    yield bounded(type,Math.min(Math.min(p,q),Math.min(r,s)),Math.max(Math.max(p,q),Math.max(r,s)));
                }
                case "&" -> a.lo==a.hi && a.lo>=0 ? new Range(0,a.lo) : c.lo==c.hi && c.lo>=0 ? new Range(0,c.lo) : null;
                case "%" -> c.lo>0 ? new Range(0,c.hi-1) : c.hi<0 ? new Range(c.lo+1,0) : null;
                default -> null;
            };
        } catch (ArithmeticException overflow) { return null; }
    }
    private static void join(Range[] dst, Range[] src) {
        for (int i=0;i<dst.length;i++) dst[i] = dst[i]==null||src[i]==null ? null : dst[i].join(src[i]);
    }
    private static void widen(Range[] old, Range[] now, IrType[] types) {
        for (int i=0;i<now.length;i++) {
            if (now[i]==null || old[i]==null) { now[i]=null; continue; }
            Range a=old[i], b=now[i], all=full(types[i]);
            Range r=new Range(b.lo<a.lo?all.lo:a.lo,b.hi>a.hi?all.hi:a.hi);
            now[i]=r.equals(all)?null:r;
        }
    }
    private static Mir.Value canonical(Map<Integer,Mir.Value> copies, Mir.Value value) {
        Mir.Value next;while((next=copies.get(value.id()))!=null && next.id()!=value.id())value=next;return value;
    }
    private static Range[] refine(Range[] state, Mir.BinaryInstr cmp, boolean truth,Map<Integer,Mir.Value> copies) {
        if (cmp==null || !tracked(cmp.left().type()) || !tracked(cmp.right().type())) return state;
        Mir.Value x=canonical(copies,cmp.left()), y=canonical(copies,cmp.right()); Range a=get(state,x), b=get(state,y);
        String op=cmp.operator();
        if (!truth) op=switch(op) {case "<"->">=";case "<="->">";case ">"->"<=";case ">="->"<";case "=="->"!=";case "!="->"==";default->"";};
        if (op.equals(">") || op.equals(">=")) { var tmp=x;x=y;y=tmp;var r=a;a=b;b=r;op=op.equals(">")?"<":"<="; }
        Range left=a,right=b;
        switch(op) {
            case "<" -> {
                if (a.lo>=b.hi) return null;
                left=new Range(a.lo,Math.min(a.hi,b.hi-1));right=new Range(Math.max(b.lo,a.lo+1),b.hi);
            }
            case "<=" -> {
                if(a.lo>b.hi)return null;
                left=new Range(a.lo,Math.min(a.hi,b.hi));right=new Range(Math.max(b.lo,a.lo),b.hi);
            }
            case "==" -> {
                long lo=Math.max(a.lo,b.lo),hi=Math.min(a.hi,b.hi);if(lo>hi)return null;
                left=right=new Range(lo,hi);
            }
            default -> {return state;}
        }
        if(x.id()==y.id()) return state;
        Range[] out=state.clone();set(out,x,left);set(out,y,right);return out;
    }
    static void run(Mir.Function fn, boolean bce, boolean cleanup, boolean countedLoops) {
        if (!fn.exceptionEdges.isEmpty() || fn.blocks.size()>192 || fn.nextValueId>4096 || fn.dominatorTree==null ||
            fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())) return;
        int n=fn.blocks.size(), slots=fn.nextValueId;
        IrType[] types=new IrType[slots];
        var comparisons=new HashMap<Integer,Mir.BinaryInstr>();
        var copies=new HashMap<Integer,Mir.Value>();
        for(var p:fn.parameters)types[p.id()]=p.type();
        for(var b:fn.blocks) {
            for(var p:b.phis)types[p.result().id()]=p.result().type();
            for(var ins:b.instructions)if(ins.result()!=null) {
                types[ins.result().id()]=ins.result().type();
                if(ins instanceof Mir.BinaryInstr c && c.result().type().equals(IrType.BOOL))comparisons.put(c.result().id(),c);
                if(ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type()))copies.put(c.result().id(),c.source());
            }
        }
        boolean[] headers=new boolean[n];
        for(var b:fn.blocks) for(int pred:b.predecessors) if(fn.dominatorTree.dominates(b.id,pred))headers[b.id]=true;
        var counted=new HashMap<Integer,List<CountedLoopAnalysis.Induction>>();
        if(countedLoops)for(var loop:CountedLoopAnalysis.analyze(fn))counted.put(loop.loop().headerBlock(),loop.inductions());
        Range[][] entries=new Range[n][];
        Map<Edge,Range[]> edges=new HashMap<>();
        var queue=new ArrayDeque<Integer>(); boolean[] queued=new boolean[n];
        queue.add(fn.entryBlockId);queued[fn.entryBlockId]=true;
        int steps=0;
        while(!queue.isEmpty()) {
            if(++steps>8192)return;
            int id=queue.removeFirst();queued[id]=false;var b=fn.blocks.get(id);
            Range[] state=id==fn.entryBlockId?new Range[slots]:null;
            for(int pred:b.predecessors) {
                Range[] edge=edges.get(new Edge(pred,id));if(edge==null)continue;
                if(state==null)state=edge.clone();else join(state,edge);
            }
            if(state!=null) {
                for(var phi:b.phis)if(tracked(phi.result().type())) {
                    Range r=null;boolean unknown=false;
                    for(var in:phi.incomingByBlock().entrySet()) {
                        Range[] edge=edges.get(new Edge(in.getKey(),id));if(edge==null)continue;
                        if(!in.getValue().type().equals(phi.result().type())){unknown=true;break;}
                        Range q=get(edge,in.getValue());r=r==null?q:r.join(q);
                    }
                    set(state,phi.result(),unknown?null:r);
                }
                if(headers[id]&&entries[id]!=null)widen(entries[id],state,types);
                for(var iv:counted.getOrDefault(id,List.of())) {
                    var prior=get(state,iv.value());
                    var lo=Math.max(prior.lo,iv.low().longValueExact());var hi=Math.min(prior.hi,iv.high().longValueExact());
                    if(lo<=hi)set(state,iv.value(),new Range(lo,hi));
                }
            }
            if(Arrays.equals(entries[id],state))continue;
            entries[id]=state==null?null:state.clone();
            if(state!=null)for(var ins:b.instructions)if(ins.result()!=null)set(state,ins.result(),transfer(ins,state));
            for(int to:b.allSuccessorIds()) {
                Range[] next=state;
                if(next!=null && b.terminator instanceof Mir.BranchTerm br && br.trueBlockId()!=br.falseBlockId())
                    next=refine(next,comparisons.get(canonical(copies,br.condition()).id()),to==br.trueBlockId(),copies);
                Edge key=new Edge(id,to);Range[] old=edges.get(key);
                if(!Arrays.equals(old,next)) {
                    if(next==null)edges.remove(key);else edges.put(key,next.clone());
                    if(!queued[to]){queue.addLast(to);queued[to]=true;}
                }
            }
        }
        var bounds = bce ? new ArrayBoundsProof(fn,copies) : null;
        for(var b:fn.blocks) {
            if(entries[b.id]==null)continue;
            Range[] state=entries[b.id].clone();
            for(int i=0;i<b.instructions.size();i++) {
                var ins=b.instructions.get(i);
                if(ins instanceof Mir.BinaryInstr op && tracked(op.result().type()) && op.left().type().equals(op.result().type()) && op.right().type().equals(op.result().type())
                   && (op.operator().equals("%")||op.operator().equals("//"))) {
                    Range a=get(state,op.left()), c=get(state,op.right());
                    if((a.lo>=0&&c.lo>=0)||(a.hi<=0&&c.hi<=0)||(a.lo==0&&a.hi==0)||(c.lo==c.hi&&(c.lo==1||c.lo==-1))) {
                        b.instructions.set(i,new Mir.BinaryInstr(op.line(),op.result(),op.operator().equals("%")?"$truncRem":"$truncDiv",op.left(),op.right()));
                    }
                }
                if (bounds!=null && ins instanceof Mir.CallInstr call && !call.arguments().isEmpty() && call.arguments().getFirst().type().equals(IrType.INT)) {
                    var index=get(state,canonical(copies,call.arguments().getFirst()));
                    var current=state;
                    b.instructions.set(i,bounds.specialize(b,call,index.lo,index.hi,v->get(current,canonical(copies,v)).lo));
                }
                if (cleanup && ins instanceof Mir.BinaryInstr cmp && cmp.result().type().equals(IrType.BOOL) &&
                    tracked(cmp.left().type()) && cmp.left().type().equals(cmp.right().type())) {
                    var a=get(state,canonical(copies,cmp.left())); var c=get(state,canonical(copies,cmp.right()));
                    Boolean truth=compare(cmp.operator(),a,c);
                    if(truth!=null)b.instructions.set(i,new Mir.ConstInstr(cmp.line(),cmp.result(),truth));
                }
                if(ins.result()!=null)set(state,ins.result(),transfer(ins,state));
            }
        }
    }
    private static Boolean compare(String op,Range a,Range b) {
        boolean singleton=a.lo==a.hi&&b.lo==b.hi;
        return switch(op) {
            case "<" -> a.hi<b.lo?Boolean.TRUE:a.lo>=b.hi?Boolean.FALSE:null;
            case "<=" -> a.hi<=b.lo?Boolean.TRUE:a.lo>b.hi?Boolean.FALSE:null;
            case ">" -> a.lo>b.hi?Boolean.TRUE:a.hi<=b.lo?Boolean.FALSE:null;
            case ">=" -> a.lo>=b.hi?Boolean.TRUE:a.hi<b.lo?Boolean.FALSE:null;
            case "==" -> a.hi<b.lo||b.hi<a.lo?Boolean.FALSE:singleton?Boolean.valueOf(a.lo==b.lo):null;
            case "!=" -> a.hi<b.lo||b.hi<a.lo?Boolean.TRUE:singleton?Boolean.valueOf(a.lo!=b.lo):null;
            default -> null;
        };
    }
}
