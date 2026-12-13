package irkut.ir.irkir;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class CountedLoopAnalysis {
    private static final BigInteger ZERO=BigInteger.ZERO, ONE=BigInteger.ONE;
    record Induction(Mir.Value value, BigInteger start, BigInteger step, BigInteger last) {
        BigInteger low() { return start.min(last); }
        BigInteger high() { return start.max(last); }
    }
    record Counted(LoopTree.NaturalLoop loop, int continuation, BigInteger iterations,
                   Induction control, List<Induction> inductions) {}
    private record Recurrence(Mir.Value value, BigInteger start, BigInteger step) {}
    private record Definition(int block, Mir.Instr instruction) {}

    private CountedLoopAnalysis() {}
    static boolean integer(IrType type) { return type.equals(IrType.INT)||type.equals(IrType.LONG); }
    static boolean fits(IrType type, BigInteger value) {
        return integer(type) && value.bitLength() <= (type.equals(IrType.INT)?31:63);
    }
    static BigInteger ceilDiv(BigInteger n, BigInteger d) { return floorDiv(n.negate(),d).negate(); }
    static BigInteger floorDiv(BigInteger n, BigInteger d) {
        if(d.signum()<=0)throw new IllegalArgumentException();
        var qr=n.divideAndRemainder(d);
        return qr[1].signum()<0?qr[0].subtract(ONE):qr[0];
    }
    private static Mir.Value canonical(Mir.Value value, Map<Integer,Definition> defs) {
        for(int i=0;i<64;i++) {
            var def=defs.get(value.id());
            if(def==null||!(def.instruction() instanceof Mir.CopyInstr copy)||!copy.source().type().equals(value.type()))break;
            value=copy.source();
        }
        return value;
    }
    private static String invert(String op) {
        return switch(op){case "<"->">=";case "<="->">";case ">"->"<=";case ">="->"<";case "!="->"==";case "=="->"!=";default->"";};
    }
    private static String swap(String op) {
        return switch(op){case "<"->">";case "<="->">=";case ">"->"<";case ">="->"<=";default->op;};
    }
    static BigInteger iterations(BigInteger start,BigInteger step,BigInteger bound,String op) {
        int cmp=start.compareTo(bound);
        if(step.signum()==0)return null;
        return switch(op) {
            case "<" -> cmp>=0?ZERO:step.signum()>0?ceilDiv(bound.subtract(start),step):null;
            case "<=" -> cmp>0?ZERO:step.signum()>0?ceilDiv(bound.subtract(start).add(ONE),step):null;
            case ">" -> cmp<=0?ZERO:step.signum()<0?ceilDiv(start.subtract(bound),step.negate()):null;
            case ">=" -> cmp<0?ZERO:step.signum()<0?ceilDiv(start.subtract(bound).add(ONE),step.negate()):null;
            case "!=" -> {
                var qr=bound.subtract(start).divideAndRemainder(step);
                yield qr[1].signum()==0 && qr[0].signum()>=0?qr[0]:null;
            }
            default -> null;
        };
    }
    private static Recurrence recurrence(Mir.Phi phi,int pre,LoopTree.NaturalLoop loop,Map<Integer,Definition> defs,Map<Integer,Long> constants) {
        var value=phi.result();var type=value.type();
        if(!integer(type)||phi.incomingByBlock().size()!=loop.backEdgeSources().size()+1)return null;
        var init=phi.incomingByBlock().get(pre);
        if(init==null||!init.type().equals(type))return null;
        Long first=constants.get(init.id());if(first==null)return null;
        BigInteger stride=null;
        for(int latch:loop.backEdgeSources()) {
            var next=phi.incomingByBlock().get(latch);
            if(next==null||!next.type().equals(type))return null;
            var def=defs.get(canonical(next,defs).id());
            if(def==null||!loop.bodyBlocks().contains(def.block())||!(def.instruction() instanceof Mir.BinaryInstr op)||
                !op.left().type().equals(type)||!op.right().type().equals(type))return null;
            var l=canonical(op.left(),defs);var r=canonical(op.right(),defs);
            Long c=null;boolean negative=false;
            if(l.id()==value.id()&&(op.operator().equals("+")||op.operator().equals("-"))) {
                c=constants.get(r.id());negative=op.operator().equals("-");
            } else if(r.id()==value.id()&&op.operator().equals("+"))c=constants.get(l.id());
            if(c==null)return null;
            var delta=BigInteger.valueOf(c);if(negative)delta=delta.negate();
            if(delta.signum()==0||stride!=null&&!stride.equals(delta))return null;
            stride=delta;
        }
        return stride==null?null:new Recurrence(value,BigInteger.valueOf(first),stride);
    }
    private static Induction bounded(Recurrence r,BigInteger n) {
        var last=r.start().add(r.step().multiply(n));
        return fits(r.value().type(),last)?new Induction(r.value(),r.start(),r.step(),last):null;
    }
    static List<Counted> analyze(Mir.Function fn) {
        if(fn.dominatorTree==null||fn.loopTree==null||fn.loopTree.loops().isEmpty()||fn.blocks.size()>192||fn.nextValueId>4096||
            !fn.exceptionEdges.isEmpty()||fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return List.of();
        var constants=IntegerConstants.collect(fn);var defs=new HashMap<Integer,Definition>();
        for(var b:fn.blocks)for(var i:b.instructions)if(i.result()!=null)defs.put(i.result().id(),new Definition(b.id,i));
        var result=new ArrayList<Counted>();
        for(var loop:fn.loopTree.loops()) {
            int head=loop.headerBlock();var body=loop.bodyBlocks();var header=fn.blocks.get(head);
            if(body.stream().anyMatch(id->!fn.dominatorTree.dominates(head,id))||!(header.terminator instanceof Mir.BranchTerm branch))continue;
            var incoming=header.predecessors.stream().filter(id->!body.contains(id)).toList();
            if(incoming.size()!=1)continue;
            int pre=incoming.getFirst();
            if(!(fn.blocks.get(pre).terminator instanceof Mir.JumpTerm j)||j.targetBlockId()!=head||!fn.dominatorTree.strictlyDominates(pre,head))continue;
            boolean onTrue=body.contains(branch.trueBlockId()),onFalse=body.contains(branch.falseBlockId());
            if(onTrue==onFalse)continue;
            int continuation=onTrue?branch.trueBlockId():branch.falseBlockId();
            if(continuation==head||!fn.blocks.get(continuation).predecessors.equals(List.of(head))||
                loop.backEdgeSources().stream().anyMatch(id->!fn.dominatorTree.dominates(continuation,id)))continue;
            var cond=defs.get(canonical(branch.condition(),defs).id());
            if(cond==null||cond.block()!=head||!(cond.instruction() instanceof Mir.BinaryInstr comparison))continue;
            var left=canonical(comparison.left(),defs);var right=canonical(comparison.right(),defs);
            if(!integer(left.type())||!left.type().equals(right.type()))continue;
            var op=onTrue?comparison.operator():invert(comparison.operator());
            var recurrences=new ArrayList<Recurrence>();
            for(var p:header.phis) {
                var r=recurrence(p,pre,loop,defs,constants);if(r!=null)recurrences.add(r);
            }
            for(var r:recurrences) {
                Long bound;String relation=op;
                if(left.id()==r.value().id())bound=constants.get(right.id());
                else if(right.id()==r.value().id()){bound=constants.get(left.id());relation=swap(op);}
                else continue;
                if(bound==null)continue;
                var n=iterations(r.start(),r.step(),BigInteger.valueOf(bound),relation);
                if(n==null)continue;
                var control=bounded(r,n);if(control==null)continue;
                var inductions=new ArrayList<Induction>();
                for(var other:recurrences){var iv=bounded(other,n);if(iv!=null)inductions.add(iv);}
                result.add(new Counted(loop,continuation,n,control,List.copyOf(inductions)));break;
            }
        }
        return List.copyOf(result);
    }
}
