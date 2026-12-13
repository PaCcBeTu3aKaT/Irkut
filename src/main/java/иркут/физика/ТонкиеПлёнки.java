package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТонкиеПлёнки {
    private ТонкиеПлёнки() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор отражение_пропускание(double n0, double ns, double wavelength, Матрица layers) {
        if(!(n0>0&&ns>0&&wavelength>0)||layers.cols()!=2)throw new IllegalArgumentException();Комплексное a=new Комплексное(1,0),b=new Комплексное(0,0),c=b,d=a;for(int i=0;i<layers.rows();i++){double n=layers.get(i,0),h=layers.get(i,1);if(!(n>0&&h>=0))throw new IllegalArgumentException();double phase=2*Math.PI*n*h/wavelength;Комплексное x=new Комплексное(Math.cos(phase),0),y=new Комплексное(0,Math.sin(phase)/n),z=new Комплексное(0,n*Math.sin(phase));Комплексное aa=a.mul(x).add(b.mul(z)),bb=a.mul(y).add(b.mul(x)),cc=c.mul(x).add(d.mul(z)),dd=c.mul(y).add(d.mul(x));a=aa;b=bb;c=cc;d=dd;}Комплексное u=a.add(b.mul(new Комплексное(ns,0))).mul(new Комплексное(n0,0)),v=c.add(d.mul(new Комплексное(ns,0))),den=u.add(v);double R=Math.pow(u.sub(v).div(den).abs(),2),T=4*n0*ns/Math.pow(den.abs(),2);return new Вектор(new double[]{R,T});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор normalIncidence(double n0, double ns, double wavelength, Матрица layers) { return отражение_пропускание(n0, ns, wavelength, layers); }
}
