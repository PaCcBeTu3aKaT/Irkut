package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МногокритериальнаяОптимизация {

    private МногокритериальнаяОптимизация() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор парето(Матрица objectives) {
        for(double x:objectives.data())if(!Double.isFinite(x))throw new IllegalArgumentException("Цели");double[] keep=new double[objectives.rows()];Arrays.fill(keep,1);for(int i=0;i<keep.length;i++)for(int j=0;j<keep.length;j++)if(i!=j){boolean le=true,lt=false;for(int k=0;k<objectives.cols();k++){double a=objectives.get(j,k),b=objectives.get(i,k);le&=a<=b;lt|=a<b;}if(le&&lt){keep[i]=0;break;}}return new Вектор(keep);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор pareto(Матрица objectives) { return парето(objectives); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор взвешенные_цели(Матрица objectives, Вектор weights) {
        if(weights.size()!=objectives.cols())throw new IllegalArgumentException("Размер");double sum=0;for(double w:weights.data()){if(!(w>=0&&Double.isFinite(w)))throw new IllegalArgumentException("Вес");sum+=w;}if(!(sum>0&&Double.isFinite(sum)))throw new IllegalArgumentException("Веса");double[] out=new double[objectives.rows()];for(int i=0;i<out.length;i++){for(int j=0;j<weights.size();j++)out[i]+=objectives.get(i,j)*(weights.get(j)/sum);if(!Double.isFinite(out[i]))throw new ArithmeticException("Цель");}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор weighted(Матрица objectives, Вектор weights) { return взвешенные_цели(objectives, weights); }
}
