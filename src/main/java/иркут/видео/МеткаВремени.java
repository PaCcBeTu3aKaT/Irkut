package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class МеткаВремени implements Comparable<МеткаВремени> {
 private final long ticks; private final int n,d; private final boolean estimated;
 public МеткаВремени(long ticks,int n,int d){this(ticks,n,d,false);}
 public МеткаВремени(long ticks,int n,int d,boolean estimated){if(n<=0||d<=0)throw new IllegalArgumentException("База времени");int a=n,b=d;while(b!=0){int t=a%b;a=b;b=t;}this.ticks=ticks;this.n=n/a;this.d=d/a;this.estimated=estimated;}
 public long тики(){return ticks;} public int числитель(){return n;} public int знаменатель(){return d;} public boolean восстановлена(){return estimated;}
 public double секунды(){return (double)ticks*n/d;}
 private java.math.BigInteger numerator(){return java.math.BigInteger.valueOf(ticks).multiply(java.math.BigInteger.valueOf(n));}
 public int сравнить(МеткаВремени other){return compareTo(other);}
 @Override public int compareTo(МеткаВремени o){return numerator().multiply(java.math.BigInteger.valueOf(o.d)).compareTo(o.numerator().multiply(java.math.BigInteger.valueOf(d)));}
 public double разность(МеткаВремени o){return numerator().multiply(java.math.BigInteger.valueOf(o.d)).subtract(o.numerator().multiply(java.math.BigInteger.valueOf(d))).doubleValue()/((double)d*o.d);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static МеткаВремени из_микросекунд(long us){return new МеткаВремени(us,1,1000000);}
 @Override public String toString(){return ticks+" × "+n+"/"+d+(estimated?" (восстановлена)":"");}
 @Override public boolean equals(Object o){return o instanceof МеткаВремени m&&compareTo(m)==0;}
 @Override public int hashCode(){var p=numerator();var q=java.math.BigInteger.valueOf(d);var g=p.gcd(q);return java.util.Objects.hash(p.divide(g),q.divide(g));}
}
