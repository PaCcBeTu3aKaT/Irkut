package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ГауссовскиеПроцессы {
    private ГауссовскиеПроцессы() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица прогноз(Матрица train, Вектор y, Матрица query, double length, double variance, double noise) {
        int n=train.rows(),d=train.cols();require(y.size()==n&&query.cols()==d&&length>0&&variance>0&&noise>0);finite(length,variance,noise);finite(train.data());finite(y.data());finite(query.data());double[] a=new double[Math.multiplyExact(n,n)];for(int i=0;i<n;i++)for(int j=0;j<=i;j++)a[i*n+j]=a[j*n+i]=kernel(train,i,train,j,length,variance)+(i==j?noise:0);Матрица cov=new Матрица(n,n,a),l=РазложениеХолецкого.factor(cov);double[] z=y.data(),lv=l.data();for(int i=0;i<n;i++){for(int j=0;j<i;j++)z[i]-=lv[i*n+j]*z[j];z[i]/=lv[i*n+i];}double[] out=new double[query.rows()*2],k=new double[n];for(int i=0;i<query.rows();i++){double mean=0,var=variance;for(int j=0;j<n;j++){double q=kernel(train,j,query,i,length,variance);for(int h=0;h<j;h++)q-=lv[j*n+h]*k[h];k[j]=q/lv[j*n+j];mean+=k[j]*z[j];var-=k[j]*k[j];}out[2*i]=result(mean);if(var< -1e-10*variance)throw new ArithmeticException("Отрицательная дисперсия");out[2*i+1]=Math.max(0,result(var));}return new Матрица(query.rows(),2,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица predict(Матрица train, Вектор y, Матрица query, double length, double variance, double noise) { return прогноз(train, y, query, length, variance, noise); }
    private static double kernel(Матрица a,int i,Матрица b,int j,double l,double v){double s=0;for(int k=0;k<a.cols();k++){double d=(a.get(i,k)-b.get(j,k))/l;s+=d*d;}return v*Math.exp(-.5*s);}
}
