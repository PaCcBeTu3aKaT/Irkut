package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПриливноеПоле {
    private ПриливноеПоле() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица тензор(double gm, Вектор displacement) { if(displacement.size()!=3||!(gm>=0&&Double.isFinite(gm)))throw new IllegalArgumentException();double r=displacement.norm();if(!(r>0&&Double.isFinite(r)))throw new IllegalArgumentException();Вектор u=displacement.normalize();double[] a=new double[9],ud=u.data();double q=gm/r/r/r;for(int i=0;i<3;i++)for(int j=0;j<3;j++)a[i*3+j]=q*(3*ud[i]*ud[j]-(i==j?1:0));return new Матрица(3,3,a); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица tensor(double gm, Вектор displacement) { return тензор(gm, displacement); }
}
