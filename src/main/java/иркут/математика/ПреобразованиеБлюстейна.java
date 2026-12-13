package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПреобразованиеБлюстейна {
    private ПреобразованиеБлюстейна() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица преобразовать(Матрица signal, boolean inverse) {
        int n=signal.rows();require(signal.cols()==2);if((n&(n-1))==0)return БыстроеФурье.fft(signal,inverse);
        int m=1,need=Math.addExact(n,n-1);while(m<need)m=Math.multiplyExact(m,2);double[] a=new double[Math.multiplyExact(2,m)],b=a.clone();double sign=inverse?1:-1;
        for(int i=0;i<n;i++){double x=signal.get(i,0),y=signal.get(i,1);finite(x,y);double t=sign*Math.PI*((long)i*i%(2L*n))/n,c=Math.cos(t),s=Math.sin(t);a[2*i]=x*c-y*s;a[2*i+1]=x*s+y*c;b[2*i]=c;b[2*i+1]=-s;if(i>0){b[2*(m-i)]=c;b[2*(m-i)+1]=-s;}}
        a=БыстроеФурье.fft(new Матрица(m,2,a),false).data();b=БыстроеФурье.fft(new Матрица(m,2,b),false).data();for(int i=0;i<m;i++){double x=a[2*i],y=a[2*i+1],u=b[2*i],v=b[2*i+1];a[2*i]=x*u-y*v;a[2*i+1]=x*v+y*u;}
        a=БыстроеФурье.fft(new Матрица(m,2,a),true).data();double[] out=new double[2*n];for(int i=0;i<n;i++){double t=sign*Math.PI*((long)i*i%(2L*n))/n,c=Math.cos(t),s=Math.sin(t),x=a[2*i],y=a[2*i+1];out[2*i]=(x*c-y*s)/(inverse?n:1);out[2*i+1]=(x*s+y*c)/(inverse?n:1);}return new Матрица(n,2,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица fft(Матрица signal, boolean inverse) { return преобразовать(signal, inverse); }

}
