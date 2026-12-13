package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ВзвешеннаяРегрессия {
    private ВзвешеннаяРегрессия() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор оценить(Матрица design, Вектор y, Вектор weights) {
        int n=design.rows(),d=design.cols();require(y.size()==n&&weights.size()==n&&n>=d);double[] a=design.data(),b=y.data();finite(a);finite(b);for(int i=0;i<n;i++){double w=weights.get(i);finite(w);require(w>=0);double s=Math.sqrt(w);b[i]*=s;for(int j=0;j<d;j++)a[i*d+j]*=s;}return РазложениеQR.leastSquares(new Матрица(n,d,a),new Вектор(b));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор fit(Матрица design, Вектор y, Вектор weights) { return оценить(design, y, weights); }

}
