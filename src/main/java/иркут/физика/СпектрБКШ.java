package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class СпектрБКШ {
    private СпектрБКШ(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор энергии(Вектор xi, double gap){Ядро.require(gap>=0&&Double.isFinite(gap));double[] a=xi.data();Ядро.finite(a);for(int i=0;i<a.length;i++)a[i]=Math.hypot(a[i],gap);return new Вектор(a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор energies(Вектор xi, double gap){return энергии(xi, gap);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица когерентность(Вектор xi, double gap){Вектор e=energies(xi,gap);int n=xi.size();double[] x=xi.data(),ed=e.data(),a=new double[Math.multiplyExact(n,2)];for(int i=0;i<n;i++){double q=ed[i]==0?0:x[i]/ed[i];a[i*2]=.5*(1+q);a[i*2+1]=.5*(1-q);}return new Матрица(n,2,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица coherence(Вектор xi, double gap){return когерентность(xi, gap);}
}
