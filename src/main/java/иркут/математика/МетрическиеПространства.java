package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class МетрическиеПространства {
    private МетрическиеПространства() {}

    public static double расстояние(Вектор a, Вектор b, double p) { if(a.size()!=b.size()||!(p>=1))throw new IllegalArgumentException("Метрика");double max=0;for(int i=0;i<a.size();i++){double q=Math.abs(a.get(i)-b.get(i));if(!Double.isFinite(q))throw new ArithmeticException("Расстояние");max=Math.max(max,q);}if(max==0||Double.isInfinite(p))return max;double s=0;for(int i=0;i<a.size();i++)s+=Math.pow(Math.abs(a.get(i)-b.get(i))/max,p);return max*Math.pow(s,1/p); }
    public static double distance(Вектор a, Вектор b, double p) { return расстояние(a, b, p); }
    public static boolean метрика(Матрица d, double tol) { if(d.rows()!=d.cols()||!(tol>=0&&Double.isFinite(tol)))throw new IllegalArgumentException("Матрица");int n=d.rows();for(int i=0;i<n;i++)for(int j=0;j<n;j++){double q=d.get(i,j);if(!Double.isFinite(q)||q<0||(i==j?q!=0:q<=0)||Math.abs(q-d.get(j,i))>tol)return false;for(int k=0;k<n;k++)if(q-d.get(i,k)-d.get(k,j)>tol)return false;}return true; }
    public static boolean isMetric(Матрица d, double tol) { return метрика(d, tol); }
    public static double хаусдорф(Матрица a, Матрица b) { if(a.cols()!=b.cols())throw new IllegalArgumentException("Размер");double[] d=new double[b.rows()];Arrays.fill(d,Double.POSITIVE_INFINITY);double max=0;for(int i=0;i<a.rows();i++){double min=Double.POSITIVE_INFINITY;for(int j=0;j<b.rows();j++){double v=0;for(int k=0;k<a.cols();k++)v=Math.hypot(v,a.get(i,k)-b.get(j,k));min=Math.min(min,v);d[j]=Math.min(d[j],v);}max=Math.max(max,min);}for(double v:d)max=Math.max(max,v);return max; }
    public static double hausdorff(Матрица a, Матрица b) { return хаусдорф(a, b); }
}
