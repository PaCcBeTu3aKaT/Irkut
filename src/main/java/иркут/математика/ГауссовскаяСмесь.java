package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ГауссовскаяСмесь {
    private ГауссовскаяСмесь() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица оценить(Вектор data, Матрица initial, double floor, int iterations) {
        int n=data.size(),k=initial.rows();require(initial.cols()==3&&floor>0&&iterations>=1);finite(floor);double[] x=data.data(),p=initial.data(),w=new double[k],s=new double[k],ss=new double[k],log=new double[k];finite(x);finite(p);double total=0;for(int j=0;j<k;j++){require(p[3*j]>0&&p[3*j+2]>0);total+=p[3*j];}require(Double.isFinite(total));for(int j=0;j<k;j++)p[3*j]/=total;for(int it=0;it<iterations;it++){иркут.наука.внутреннее.Ядро.cancel();Arrays.fill(w,0);Arrays.fill(s,0);Arrays.fill(ss,0);for(double q:x){double mx=Double.NEGATIVE_INFINITY;for(int j=0;j<k;j++){double v=p[3*j+2],z=(q-p[3*j+1])/Math.sqrt(v);log[j]=Math.log(p[3*j])-.5*(Math.log(v)+z*z);mx=Math.max(mx,log[j]);}if(!Double.isFinite(mx))throw new ArithmeticException("EM");double sum=0;for(int j=0;j<k;j++){log[j]=Math.exp(log[j]-mx);sum+=log[j];}for(int j=0;j<k;j++){double a=log[j]/sum;if(a>0){double nw=w[j]+a,delta=q-s[j];if(w[j]==0)s[j]=q;else{s[j]=result(s[j]+a/nw*delta);ss[j]=result(ss[j]+a*delta*(q-s[j]));}w[j]=nw;}}}for(int j=0;j<k;j++){if(!(w[j]>0))throw new ArithmeticException("Пустая компонента");double mu=s[j];p[3*j]=w[j]/n;p[3*j+1]=result(mu);p[3*j+2]=Math.max(floor,result(ss[j]/w[j]));}}return new Матрица(k,3,p);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица fit(Вектор data, Матрица initial, double floor, int iterations) { return оценить(data, initial, floor, iterations); }

}
