package иркут.математика;

import java.util.Objects;
import иркут.рантайм.IrkutMetadata;

public final class Дифференциал {
    private final double v;
    private final double[] g, h;
    private Дифференциал(double v,double[] g,double[] h){this.v=v;this.g=g;this.h=h;}
    private static void размер(int n){if(n<1||n>256)throw new IllegalArgumentException("Число переменных: 1–256");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Дифференциал константа(double x,int n){размер(n);return new Дифференциал(x,new double[n],new double[n*n]);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Дифференциал переменная(double x,int n,int i){Дифференциал d=константа(x,n);d.g[Objects.checkIndex(i,n)]=1;return d;}
    public double значение(){return v;}
    public int переменных(){return g.length;}
    public double производная(int i){return g[Objects.checkIndex(i,g.length)];}
    public double производная(int i,int j){return h[Objects.checkIndex(i,g.length)*g.length+Objects.checkIndex(j,g.length)];}
    public double[] градиент(){return g.clone();}
    public double[][] гессиан(){int n=g.length;double[][] r=new double[n][n];for(int i=0;i<n;i++)System.arraycopy(h,i*n,r[i],0,n);return r;}
    private void check(Дифференциал b){if(g.length!=b.g.length)throw new IllegalArgumentException("Разные числа переменных");}
    private Дифференциал combine(Дифференциал b,double k){check(b);double[] gg=g.clone(),hh=h.clone();for(int i=0;i<gg.length;i++)gg[i]+=k*b.g[i];for(int i=0;i<hh.length;i++)hh[i]+=k*b.h[i];return new Дифференциал(v+k*b.v,gg,hh);}
    private Дифференциал compose(double value,double first,double second){int n=g.length;double[] gg=new double[n],hh=new double[n*n];for(int i=0;i<n;i++){gg[i]=first*g[i];for(int j=0;j<n;j++)hh[i*n+j]=first*h[i*n+j]+second*g[i]*g[j];}return new Дифференциал(value,gg,hh);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал сложить(Дифференциал b){return combine(b,1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал вычесть(Дифференциал b){return combine(b,-1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал умножить(Дифференциал b){check(b);int n=g.length;double[] gg=new double[n],hh=new double[n*n];for(int i=0;i<n;i++){gg[i]=g[i]*b.v+v*b.g[i];for(int j=0;j<n;j++)hh[i*n+j]=h[i*n+j]*b.v+v*b.h[i*n+j]+g[i]*b.g[j]+b.g[i]*g[j];}return new Дифференциал(v*b.v,gg,hh);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал разделить(Дифференциал b){return умножить(b.pow(-1));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал sin(){return compose(Math.sin(v),Math.cos(v),-Math.sin(v));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал cos(){return compose(Math.cos(v),-Math.sin(v),-Math.cos(v));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал exp(){double e=Math.exp(v);return compose(e,e,e);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал ln(){return compose(Math.log(v),1/v,-1/(v*v));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал sqrt(){return pow(0.5);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Дифференциал pow(double p){if(p==0)return константа(1,g.length);if(p==1)return this;return compose(Math.pow(v,p),p*Math.pow(v,p-1),p*(p-1)*Math.pow(v,p-2));}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Дифференциал constant(double x, int n){return константа(x,n);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Дифференциал varOf(double x, int n, int i){return переменная(x,n,i);}
    public double value(){return значение();}
    public int varCount(){return переменных();}
    public double derivative(int i){return производная(i);}
    public double derivative(int i, int j){return производная(i,j);}
    public double[] grad(){return градиент();}
    public double[][] hessian(){return гессиан();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал add(иркут.математика.Дифференциал b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал sub(иркут.математика.Дифференциал b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал mul(иркут.математика.Дифференциал b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал div(иркут.математика.Дифференциал b){return разделить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал синус(){return sin();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал косинус(){return cos();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал экспонента(){return exp();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал натуральный_логарифм(){return ln();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал корень(){return sqrt();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Дифференциал степень(double p){return pow(p);}
}
