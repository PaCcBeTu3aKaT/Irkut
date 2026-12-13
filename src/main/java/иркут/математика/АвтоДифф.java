package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class АвтоДифф {
    private final double v,d;
    public АвтоДифф(double значение,double производная){v=значение;d=производная;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static АвтоДифф переменная(double x){return new АвтоДифф(x,1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static АвтоДифф константа(double x){return new АвтоДифф(x,0);}
    public double значение(){return v;}
    public double производная(){return d;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф сложить(АвтоДифф b){return new АвтоДифф(v+b.v,d+b.d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф вычесть(АвтоДифф b){return new АвтоДифф(v-b.v,d-b.d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф умножить(АвтоДифф b){return new АвтоДифф(v*b.v,d*b.v+v*b.d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф разделить(АвтоДифф b){return new АвтоДифф(v/b.v,(d-v/b.v*b.d)/b.v);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф sin(){return new АвтоДифф(Math.sin(v),Math.cos(v)*d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф cos(){return new АвтоДифф(Math.cos(v),-Math.sin(v)*d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф exp(){double e=Math.exp(v);return new АвтоДифф(e,e*d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф ln(){return new АвтоДифф(Math.log(v),d/v);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф sqrt(){double r=Math.sqrt(v);return new АвтоДифф(r,d/(2*r));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public АвтоДифф pow(double n){return new АвтоДифф(Math.pow(v,n),n==0?0:n*Math.pow(v,n-1)*d);}
    public interface Функция {АвтоДифф вычислить(АвтоДифф x);}
    public static double дифференцировать(Функция f,double x){return f.вычислить(переменная(x)).d;}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.АвтоДифф varOf(double x){return переменная(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.АвтоДифф constant(double x){return константа(x);}
    public double value(){return значение();}
    public double derivative(){return производная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф add(иркут.математика.АвтоДифф b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф sub(иркут.математика.АвтоДифф b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф mul(иркут.математика.АвтоДифф b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф div(иркут.математика.АвтоДифф b){return разделить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф синус(){return sin();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф косинус(){return cos();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф экспонента(){return exp();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф натуральный_логарифм(){return ln();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф корень(){return sqrt();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.АвтоДифф степень(double n){return pow(n);}
    public static double diff(иркут.математика.АвтоДифф.Функция f, double x){return дифференцировать(f,x);}
}
