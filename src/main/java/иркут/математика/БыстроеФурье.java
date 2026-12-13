package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class БыстроеФурье {
    private БыстроеФурье() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица преобразовать(Матрица signal, boolean inverse) {
        int n=signal.rows();if(signal.cols()!=2 || (n&(n-1))!=0)throw new IllegalArgumentException("Степень двойки и два столбца");double[] a=signal.data();for(double q:a)if(!Double.isFinite(q))throw new IllegalArgumentException();for(int i=1,j=0;i<n;i++){int b=n>>1;while((j&b)!=0){j^=b;b>>=1;}j^=b;if(i<j){double r=a[2*i],s=a[2*i+1];a[2*i]=a[2*j];a[2*i+1]=a[2*j+1];a[2*j]=r;a[2*j+1]=s;}}for(int len=2;len<=n;len*=2){for(int k=0;k<len/2;k++){double ang=(inverse?2:-2)*Math.PI*k/len,c=Math.cos(ang),s=Math.sin(ang);for(int i=k;i<n;i+=len){int j=i+len/2;double r=a[2*j]*c-a[2*j+1]*s,v=a[2*j]*s+a[2*j+1]*c;double u=a[2*i],w=a[2*i+1];a[2*i]=u+r;a[2*i+1]=w+v;a[2*j]=u-r;a[2*j+1]=w-v;}}if(len==n)break;}if(inverse)for(int i=0;i<a.length;i++)a[i]/=n;return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица fft(Матрица signal, boolean inverse) { return преобразовать(signal, inverse); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор свёртка(Вектор a, Вектор b) {
        int size=Math.addExact(a.size(),b.size())-1;if(size<1||a.size()==0||b.size()==0)throw new IllegalArgumentException();int n=1;while(n<size)n=Math.multiplyExact(n,2);double[] x=new double[2*n],y=x.clone();for(int i=0;i<a.size();i++)x[2*i]=a.get(i);for(int i=0;i<b.size();i++)y[2*i]=b.get(i);x=fft(new Матрица(n,2,x),false).data();y=fft(new Матрица(n,2,y),false).data();for(int i=0;i<n;i++){double r=x[2*i]*y[2*i]-x[2*i+1]*y[2*i+1],v=x[2*i]*y[2*i+1]+x[2*i+1]*y[2*i];x[2*i]=r;x[2*i+1]=v;}x=fft(new Матрица(n,2,x),true).data();double[] z=new double[size];for(int i=0;i<size;i++)z[i]=x[2*i];return new Вектор(z);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор convolve(Вектор a, Вектор b) { return свёртка(a, b); }
}
