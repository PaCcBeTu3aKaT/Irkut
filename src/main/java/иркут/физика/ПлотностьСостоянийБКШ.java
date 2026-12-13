package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ПлотностьСостоянийБКШ {
    private ПлотностьСостоянийБКШ(){}
    public static double нормированная(double energy, double gap, double broadening){Ядро.require(gap>=0&&broadening>0);Ядро.finite(energy,gap,broadening);if(gap==0)return 1;double scale=Math.max(Math.abs(energy),Math.max(gap,broadening)),x=Math.abs(energy)/scale,y=broadening/scale,d=gap/scale,a=x*x-y*y-d*d,b=2*x*y,r=Math.hypot(a,b),u=Math.sqrt(Math.max(0,.5*(r+a))),w=Math.sqrt(Math.max(0,.5*(r-a)));if(a<0&&w>0)u=b/(2*w);if(a>=0&&u>0)w=b/(2*u);return Ядро.checkedFinite((x*u+y*w)/r,"DOS");}
    public static double normalized(double energy, double gap, double broadening){return нормированная(energy, gap, broadening);}
}
