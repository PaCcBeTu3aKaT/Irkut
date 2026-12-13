package irkut.ir.irkir;

import java.util.HashMap;
import java.util.Map;

final class ArrayIndexDomains {
    record Domain(int lo, int hi, long step) {
        Domain(int lo,int hi) { this(lo,hi,lo==hi?0:1); }
        boolean contains(int index) { return index>=lo && index<=hi && (step==0?index==lo:((long)index-lo)%step==0); }
        boolean overlaps(Domain other) {
            if(lo>other.hi||other.lo>hi)return false;
            if(step==0)return other.contains(lo);
            if(other.step==0)return contains(other.lo);
            return ((long)lo-other.lo)%gcd(step,other.step)==0;
        }
        long width() { return (long) hi - lo + 1; }
    }

    private ArrayIndexDomains() {}
    private static long gcd(long a,long b) { while(b!=0){long r=a%b;a=b;b=r;}return Math.abs(a); }
    private static Domain bounded(long lo,long hi,long step) {
        if(lo<Integer.MIN_VALUE||hi>Integer.MAX_VALUE||lo>hi)return null;
        return new Domain((int)lo,(int)hi,lo==hi?0:Math.max(1,step));
    }
    private static Domain scale(Domain a,long factor) {
        long x=(long)a.lo()*factor,y=(long)a.hi()*factor;
        long lo=Math.min(x,y),hi=Math.max(x,y);
        if(lo<Integer.MIN_VALUE||hi>Integer.MAX_VALUE)return null;
        return bounded(lo,hi,a.step()*Math.abs(factor));
    }

    static Map<Integer,Domain> collect(Mir.Function fn, Map<Integer,Integer> constants, boolean countedLoops) {
        var domains = new HashMap<Integer,Domain>();
        constants.forEach((id, value) -> domains.put(id, new Domain(value, value)));
        if(countedLoops)for(var loop:CountedLoopAnalysis.analyze(fn))for(var iv:loop.inductions()) {
            if(!iv.value().type().equals(IrType.INT))continue;
            domains.put(iv.value().id(),new Domain(iv.low().intValueExact(),iv.high().intValueExact(),
                iv.low().equals(iv.high())?0:iv.step().abs().longValueExact()));
        }
        boolean changed;
        int limit = Math.min(fn.nextValueId + 1, 128);
        do {
            changed = false;
            for (var b : fn.blocks) {
                for (var p : b.phis) {
                    if (!p.result().type().equals(IrType.INT) || domains.containsKey(p.result().id()) || p.incomingByBlock().isEmpty()) continue;
                    Domain joined = null;
                    boolean complete = true;
                    for (var v : p.incomingByBlock().values()) {
                        var d = domains.get(v.id());
                        if (d == null || !v.type().equals(IrType.INT)) { complete = false; break; }
                        joined = joined == null ? d : new Domain(Math.min(joined.lo(), d.lo()), Math.max(joined.hi(), d.hi()));
                    }
                    if (complete) { domains.put(p.result().id(), joined); changed = true; }
                }
                for (var i : b.instructions) {
                    if (i.result() == null || !i.result().type().equals(IrType.INT) || domains.containsKey(i.result().id())) continue;
                    Domain d = null;
                    if (i instanceof Mir.CopyInstr c && c.source().type().equals(IrType.INT)) d = domains.get(c.source().id());
                    else if (i instanceof Mir.BinaryInstr op && op.left().type().equals(IrType.INT) && op.right().type().equals(IrType.INT)) {
                        var left = domains.get(op.left().id());
                        var right = domains.get(op.right().id());
                        if (op.operator().equals("&")) {
                            if (left != null && left.lo() == left.hi() && left.lo() >= 0) d = new Domain(0, left.lo());
                            if (right != null && right.lo() == right.hi() && right.lo() >= 0)
                                d = new Domain(0, d == null ? right.lo() : Math.min(d.hi(), right.lo()));
                        } else if (left != null && right != null && (op.operator().equals("+") || op.operator().equals("-"))) {
                            long lo = op.operator().equals("+") ? (long) left.lo() + right.lo() : (long) left.lo() - right.hi();
                            long hi = op.operator().equals("+") ? (long) left.hi() + right.hi() : (long) left.hi() - right.lo();
                            d=bounded(lo,hi,gcd(left.step(),right.step()));
                        } else if(countedLoops && left!=null && right!=null && op.operator().equals("*")) {
                            if(left.lo()==left.hi())d=scale(right,left.lo());
                            else if(right.lo()==right.hi())d=scale(left,right.lo());
                        } else if(countedLoops && left!=null && right!=null && right.lo()==right.hi() && op.operator().equals("<<")) {
                            d=scale(left,1L<<(right.lo()&31));
                        } else if (op.operator().equals("%") && right != null && right.lo() > 0) {
                            d = new Domain(0, right.hi() - 1);
                        } else if (op.operator().equals("$truncRem") && right != null && right.lo() > 0 && left != null && left.lo() >= 0) {
                            d = new Domain(0, Math.min(left.hi(), right.hi() - 1));
                        }
                    }
                    if (d != null) { domains.put(i.result().id(), d); changed = true; }
                }
            }
        } while (changed && --limit > 0);
        return domains;
    }

    static Domain proven(Mir.Instr i, LocalArrayScalarization.Access access,
            LocalArrayScalarization.Allocation a, Map<Integer,Domain> domains) {
        if (access.index() >= 0 && a.length() >= 0) return new Domain(access.index(), access.index());
        if (access.index() != -2 || a.length() < 0) return null;
        Mir.Value idx = i instanceof Mir.ArrayStoreInstr s ? s.index() : i instanceof Mir.CallInstr c && !c.arguments().isEmpty() ? c.arguments().getFirst() : null;
        if (idx == null || !idx.type().equals(IrType.INT)) return null;
        var d = domains.get(idx.id());
        return d != null && d.lo() >= 0 && d.hi() < a.length() ? d : null;
    }
}
