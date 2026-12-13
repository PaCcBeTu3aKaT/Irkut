package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТепловаяСеть {
    private ТепловаяСеть() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор стационарная(Матрица conductance, Вектор power, Вектор ambientConductance, double ambient) {
        int n=power.size();if(conductance.rows()!=n||conductance.cols()!=n||ambientConductance.size()!=n||!Double.isFinite(ambient))throw new IllegalArgumentException();double[] a=new double[Math.multiplyExact(n,n)];double[] rhs=power.data();for(int i=0;i<n;i++){double g=ambientConductance.get(i);if(!(g>=0&&Double.isFinite(g)))throw new IllegalArgumentException();int ro=i*n;a[ro+i]=g;rhs[i]+=g*ambient;for(int j=0;j<n;j++)if(i!=j){double q=conductance.get(i,j);if(!(q>=0&&Double.isFinite(q)&&q==conductance.get(j,i)))throw new IllegalArgumentException();a[ro+i]+=q;a[ro+j]=-q;}}return РазложениеХолецкого.solve(new Матрица(n,n,a),new Вектор(rhs));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор steady(Матрица conductance, Вектор power, Вектор ambientConductance, double ambient) { return стационарная(conductance, power, ambientConductance, ambient); }
}
