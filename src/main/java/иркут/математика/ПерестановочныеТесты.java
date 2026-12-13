package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПерестановочныеТесты {
    private ПерестановочныеТесты() {}

    public static double paired(Вектор differences) { int n=differences.size();if(n>24)throw new IllegalArgumentException("Exact enumeration limited to 24 pairs");double[] a=differences.data();double scale=0;for(double x:a){if(!Double.isFinite(x))throw new IllegalArgumentException();scale=Math.max(scale,Math.abs(x));}if(scale==0)return 1;for(int i=0;i<n;i++)a[i]/=scale;double obs=0;for(double x:a)obs+=x;obs=Math.abs(obs);long hit=0,all=1L<<n;for(long mask=0;mask<all;mask++){if((mask&4095)==0)Ядро.cancel();double s=0;for(int i=0;i<n;i++)s+=((mask>>i)&1)==0?a[i]:-a[i];if(Math.abs(s)>=obs)hit++;}return (double)hit/all; }
    public static double парный(Вектор differences) { return paired(differences); }
}
