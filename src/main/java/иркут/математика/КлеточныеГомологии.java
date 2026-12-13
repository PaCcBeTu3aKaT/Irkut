package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КлеточныеГомологии {

    private КлеточныеГомологии() {}
    private static void checkMod(Матрица a,Матрица b,int p){МодульнаяАлгебра.prime(p);if(a.cols()!=b.rows())throw new IllegalArgumentException("Размер комплекса");for(int i=0;i<a.rows();i++)for(int j=0;j<b.cols();j++){long sum=0;for(int k=0;k<a.cols();k++)sum=(sum+(long)МодульнаяАлгебра.residue(a.get(i,k),p)*МодульнаяАлгебра.residue(b.get(k,j),p))%p;if(sum!=0)throw new IllegalArgumentException("d² != 0 mod p");}}
    private static void check(Матрица a,Матрица b){if(a.cols()!=b.rows())throw new IllegalArgumentException("Размер комплекса");var x=ФормаСмита.integer(a);var y=ФормаСмита.integer(b);for(int i=0;i<a.rows();i++)for(int j=0;j<b.cols();j++){BigInteger sum=BigInteger.ZERO;for(int k=0;k<a.cols();k++)sum=sum.add(x[i][k].multiply(y[k][j]));if(sum.signum()!=0)throw new IllegalArgumentException("d² != 0");}}

    public static int число_бетти(Матрица boundary, Матрица next, int p) {
        checkMod(boundary,next,p);return boundary.cols()-МодульнаяАлгебра.rank(boundary,p)-МодульнаяАлгебра.rank(next,p);
    }
    public static int betti(Матрица boundary, Матрица next, int p) { return число_бетти(boundary, next, p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String целочисленная(Матрица boundary, Матрица next) {
        check(boundary,next);var a=Топология.smith(ФормаСмита.integer(boundary),boundary.cols());var b=Топология.smith(ФормаСмита.integer(next),next.cols());StringJoiner torsion=new StringJoiner(",");int ra=0,rb=0;for(var v:a)if(v.signum()!=0)ra++;for(var v:b)if(v.signum()!=0){rb++;if(!v.abs().equals(BigInteger.ONE))torsion.add(v.abs().toString());}return (boundary.cols()-ra-rb)+";"+torsion;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String integerHomology(Матрица boundary, Матрица next) { return целочисленная(boundary, next); }
}
