package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КвантоваяСимметрия {

    private КвантоваяСимметрия() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица обмен(Матрица state, int dimension, boolean fermion) {
        if(dimension<1||state.cols()!=2||state.rows()!=Math.multiplyExact(dimension,dimension))throw new IllegalArgumentException("Две одинаковые частицы");double[] a=state.data(),out=new double[a.length];for(int i=0;i<dimension;i++)for(int j=0;j<dimension;j++)for(int c=0;c<2;c++)out[2*(i*dimension+j)+c]=.5*a[2*(i*dimension+j)+c]+(fermion?-.5:.5)*a[2*(j*dimension+i)+c];return new Матрица(state.rows(),2,new Вектор(out).normalize().data());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица exchange(Матрица state, int dimension, boolean fermion) { return обмен(state, dimension, fermion); }
    public static double среднее_перестановки(Матрица state, int dimension) {
        if(dimension<1||state.cols()!=2||state.rows()!=Math.multiplyExact(dimension,dimension))throw new IllegalArgumentException("Две частицы");double[] a=new Вектор(state.data()).normalize().data();double sum=0;for(int i=0;i<dimension;i++)for(int j=0;j<dimension;j++)for(int c=0;c<2;c++)sum+=a[2*(i*dimension+j)+c]*a[2*(j*dimension+i)+c];return Math.max(-1,Math.min(1,sum));
    }
    public static double exchangeExpectation(Матрица state, int dimension) { return среднее_перестановки(state, dimension); }

    private static int swapIndex(int index,int a,int b,int[] stride,int dimension){int x=index/stride[a]%dimension,y=index/stride[b]%dimension;return index+(y-x)*stride[a]+(x-y)*stride[b];}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица симметризовать(Матрица state, int dimension, int particles, boolean fermion) { if(dimension<1||particles<1||state.cols()!=2||(fermion&&particles>dimension))throw new IllegalArgumentException("Частицы");int n=1;int[] stride=new int[particles];for(int i=0;i<particles;i++){stride[i]=n;n=Math.multiplyExact(n,dimension);}if(state.rows()!=n)throw new IllegalArgumentException("Размер");double[] a=new Вектор(state.data()).normalize().data(),out=a.clone(),temp=a.clone();for(int k=1;k<particles;k++){System.arraycopy(out,0,temp,0,out.length);for(int i=0;i<n;i++){for(int c=0;c<2;c++){double s=temp[2*i+c];for(int j=0;j<k;j++)s+=(fermion?-1:1)*temp[2*swapIndex(i,j,k,stride,dimension)+c];out[2*i+c]=s/(k+1);}}}return new Матрица(n,2,new Вектор(out).normalize().data()); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица symmetrize(Матрица state, int dimension, int particles, boolean fermion) { return симметризовать(state, dimension, particles, fermion); }
}
