package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.math.*;
public final class Дробь {
    private final BigInteger n,d;
    public Дробь(long n,long d){this(BigInteger.valueOf(n),BigInteger.valueOf(d));}
    public Дробь(BigInteger n,BigInteger d){if(d.signum()==0)throw new ArithmeticException("Нулевой знаменатель");BigInteger g=n.gcd(d);if(d.signum()<0)g=g.negate();this.n=n.divide(g);this.d=d.divide(g);}
    public BigInteger числитель(){return n;}
    public BigInteger знаменатель(){return d;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дробь сложить(Дробь b){return new Дробь(n.multiply(b.d).add(b.n.multiply(d)),d.multiply(b.d));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дробь вычесть(Дробь b){return new Дробь(n.multiply(b.d).subtract(b.n.multiply(d)),d.multiply(b.d));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дробь умножить(Дробь b){return new Дробь(n.multiply(b.n),d.multiply(b.d));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дробь разделить(Дробь b){return new Дробь(n.multiply(b.d),d.multiply(b.n));}
    public double число(){return new BigDecimal(n).divide(new BigDecimal(d),MathContext.DECIMAL128).doubleValue();}
    @Override public String toString(){return n+"/"+d;}
    @Override public boolean equals(Object b){return b instanceof Дробь x&&n.equals(x.n)&&d.equals(x.d);}
    @Override public int hashCode(){return 31*n.hashCode()+d.hashCode();}

    public java.math.BigInteger num(){return числитель();}
    public java.math.BigInteger den(){return знаменатель();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дробь add(иркут.математика.Дробь b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дробь sub(иркут.математика.Дробь b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дробь mul(иркут.математика.Дробь b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дробь div(иркут.математика.Дробь b){return разделить(b);}
    public double toDouble(){return число();}
}
