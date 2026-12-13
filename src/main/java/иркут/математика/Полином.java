package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;
public final class Полином {
    private final double[] c;
    public Полином(double... коэффициенты){if(коэффициенты.length==0)throw new IllegalArgumentException();int n=коэффициенты.length;while(n>1&&коэффициенты[n-1]==0)n--;c=Arrays.copyOf(коэффициенты,n);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Полином квадратный(double a,double b,double c){return new Полином(c,b,a);}
    public double вычислить(double x){double y=0;for(int i=c.length-1;i>=0;i--)y=Math.fma(y,x,c[i]);return y;}
    public int степень(){return c.length-1;}
    public double[] коэффициенты(){return c.clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Полином производная(){if(c.length==1)return new Полином(0);double[] r=new double[c.length-1];for(int i=1;i<c.length;i++)r[i-1]=i*c[i];return new Полином(r);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Полином первообразная(double k){double[] r=new double[c.length+1];r[0]=k;for(int i=0;i<c.length;i++)r[i+1]=c[i]/(i+1);return new Полином(r);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Полином сложить(Полином b){double[] r=Arrays.copyOf(c,Math.max(c.length,b.c.length));for(int i=0;i<b.c.length;i++)r[i]+=b.c[i];return new Полином(r);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Полином умножить(Полином b){double[] r=new double[Math.addExact(c.length,b.c.length)-1];for(int i=0;i<c.length;i++)for(int j=0;j<b.c.length;j++)r[i+j]=Math.fma(c[i],b.c[j],r[i+j]);return new Полином(r);}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Полином quadratic(double a, double b, double c){return квадратный(a,b,c);}
    public double eval(double x){return вычислить(x);}
    public int degree(){return степень();}
    public double[] coeffs(){return коэффициенты();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Полином derivative(){return производная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Полином antiderivative(double k){return первообразная(k);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Полином add(иркут.математика.Полином b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Полином mul(иркут.математика.Полином b){return умножить(b);}
}
