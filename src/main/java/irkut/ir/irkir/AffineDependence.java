package irkut.ir.irkir;

import java.math.BigInteger;

final class AffineDependence {
    enum Relation { DISJOINT, SAME_ITERATION_ONLY, CARRIED_POSSIBLE }
    private static final BigInteger ZERO=BigInteger.ZERO, ONE=BigInteger.ONE;
    record Linear(BigInteger offset, BigInteger step) {
        BigInteger at(BigInteger i) { return offset.add(step.multiply(i)); }
        Linear add(Linear other) { return new Linear(offset.add(other.offset),step.add(other.step)); }
        Linear subtract(Linear other) { return new Linear(offset.subtract(other.offset),step.subtract(other.step)); }
        Linear multiply(BigInteger factor) { return new Linear(offset.multiply(factor),step.multiply(factor)); }
        boolean constant() { return step.signum()==0; }
    }
    private record Interval(BigInteger low, BigInteger high) {
        Interval intersect(Interval other) { return new Interval(low.max(other.low),high.min(other.high)); }
        boolean empty() { return low.compareTo(high)>0; }
    }
    private AffineDependence() {}
    private static Interval restrict(BigInteger origin,BigInteger stride,BigInteger max) {
        if(stride.signum()>0)return new Interval(CountedLoopAnalysis.ceilDiv(origin.negate(),stride),CountedLoopAnalysis.floorDiv(max.subtract(origin),stride));
        var magnitude=stride.negate();
        return new Interval(CountedLoopAnalysis.ceilDiv(origin.subtract(max),magnitude),CountedLoopAnalysis.floorDiv(origin,magnitude));
    }
    static Relation classify(Linear x,Linear y,BigInteger count) {
        if(count.signum()<=0)return Relation.DISJOINT;
        var max=count.subtract(ONE);var a=x.step();var b=y.step().negate();var c=y.offset().subtract(x.offset());
        if(a.signum()==0&&b.signum()==0) {
            return c.signum()!=0?Relation.DISJOINT:count.equals(ONE)?Relation.SAME_ITERATION_ONLY:Relation.CARRIED_POSSIBLE;
        }
        if(a.signum()==0||b.signum()==0) {
            var qr=c.divideAndRemainder(a.signum()==0?b:a);
            if(qr[1].signum()!=0||qr[0].signum()<0||qr[0].compareTo(max)>0)return Relation.DISJOINT;
            return count.equals(ONE)?Relation.SAME_ITERATION_ONLY:Relation.CARRIED_POSSIBLE;
        }
        var g=a.abs().gcd(b.abs());if(c.remainder(g).signum()!=0)return Relation.DISJOINT;
        var modulus=b.divide(g).abs();
        var t0=modulus.equals(ONE)?ZERO:c.divide(g).multiply(a.divide(g).mod(modulus).modInverse(modulus)).mod(modulus);
        var u0=c.subtract(a.multiply(t0)).divide(b);
        var dt=b.divide(g);var du=a.divide(g).negate();
        var k=restrict(t0,dt,max).intersect(restrict(u0,du,max));
        if(k.empty())return Relation.DISJOINT;
        if(t0.equals(u0)&&dt.equals(du))return Relation.SAME_ITERATION_ONLY;
        if(k.low().equals(k.high()) && t0.add(dt.multiply(k.low())).equals(u0.add(du.multiply(k.low()))))return Relation.SAME_ITERATION_ONLY;
        return Relation.CARRIED_POSSIBLE;
    }
}
