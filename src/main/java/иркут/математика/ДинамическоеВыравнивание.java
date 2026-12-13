package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ДинамическоеВыравнивание {
    private ДинамическоеВыравнивание() {}

    public static double distance(Вектор a, Вектор b, int band) { int n=a.size(),m=b.size();if(band<Math.abs(n-m))throw new IllegalArgumentException();double[] prev=new double[m+1];Arrays.fill(prev,Double.POSITIVE_INFINITY);prev[0]=0;for(int i=1;i<=n;i++){double[] cur=new double[m+1];Arrays.fill(cur,Double.POSITIVE_INFINITY);for(int j=Math.max(1,i-band);j<=Math.min(m,(long)i+band);j++){double d=a.get(i-1)-b.get(j-1);if(!Double.isFinite(d))throw new IllegalArgumentException();cur[j]=d*d+Math.min(prev[j-1],Math.min(prev[j],cur[j-1]));}prev=cur;}return Math.sqrt(prev[m]); }
    public static double расстояние(Вектор a, Вектор b, int band) { return distance(a, b, band); }
}
