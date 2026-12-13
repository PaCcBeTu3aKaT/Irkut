package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ТуннельнаяСпектроскопия {
    private ТуннельнаяСпектроскопия(){}
    public static double проводимость(double bias, double gap, double broadening, double temperature, int intervals){Ядро.require(temperature>=0&&intervals>=2&&intervals%2==0&&Double.isFinite(temperature));Ядро.finite(bias);if(temperature==0)return ПлотностьСостоянийБКШ.normalized(bias,gap,broadening);double sum=0,h=40.0/intervals;for(int i=0;i<=intervals;i++){double x=-20+i*h,e=Math.exp(-Math.abs(x)),w=e/((1+e)*(1+e));sum+=(i==0||i==intervals?1:i%2==0?2:4)*w*ПлотностьСостоянийБКШ.normalized(bias+temperature*x,gap,broadening);}return sum*h/3;}
    public static double conductance(double bias, double gap, double broadening, double temperature, int intervals){return проводимость(bias, gap, broadening, temperature, intervals);}
}
