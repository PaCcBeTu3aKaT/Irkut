package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class Интерполяция {
    private Интерполяция(){}
    static double blend(double a,double b,double t){Плавность.finite(a);Плавность.finite(b);Плавность.finite(t);if(t==0)return a;if(t==1)return b;double q=(1-t)*a+t*b;if(!Double.isFinite(q))throw new ArithmeticException("Диапазон интерполяции");return q;}
    public static double линейная(double a,double b,double t){return blend(a,b,Плавность.unit(t));}
    
    public static double с_плавностью(double a,double b,double t,String easing){return blend(a,b,Плавность.применить(easing,t));}
    private static double eased(double a,double b,double t,String easing){return с_плавностью(a,b,t,easing);}
    static double normalize(double a){double v=Плавность.finite(a)%360;double q=v<0?v+360:v;return q==360||q==0?0:q;}
    public static double угол(double a,double b,double t){Плавность.unit(t);a=normalize(a);b=normalize(b);double d=(b-a+540)%360-180;return normalize(a+d*t);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет цвет(Цвет a,Цвет b,double t,boolean linearLight){Плавность.unit(t);return linearLight?a.смешать_линейно(b,t):a.смешать(b,t);}
    


    public static double с_плавностью(double a,double b,double t,ВидПлавности вид){return eased(a,b,t,вид.имя());}
}
