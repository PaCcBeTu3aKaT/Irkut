package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class Плавность {
    private Плавность(){}
    static double unit(double t){if(!(t>=0&&t<=1))throw new IllegalArgumentException("Прогресс 0–1");return t;}
    static double finite(double x){if(!Double.isFinite(x))throw new IllegalArgumentException("Неконечное число");return x;}
    static double time(double t){if(!(t>=0&&Double.isFinite(t)))throw new IllegalArgumentException("Время должно быть конечным и неотрицательным");return t==0?0:t;}
    static String mode(String name){String n=Objects.requireNonNull(name).strip().toLowerCase(Locale.ROOT);if(n.startsWith("кривая_безье(")){double[] b=bezierControls(n);return кривая_безье(b[0],b[1],b[2],b[3]);}return switch(n){case "линейная","ступенчатая","плавная","сверхплавная","ускорение","замедление","ускорение_замедление","кубическое_ускорение","кубическое_замедление","кубическое_ускорение_замедление","синусоидальное_ускорение","синусоидальное_замедление","синусоидальное_ускорение_замедление","экспоненциальное_ускорение","экспоненциальное_замедление","экспоненциальное_ускорение_замедление","отскок","перелёт","упругая"->n;case "ступень"->"ступенчатая";case "перелет"->"перелёт";default->throw new IllegalArgumentException("Неизвестная плавность: "+name);};}
    public static double применить(String name,double t){t=unit(t);String n=mode(name);if(t==0||t==1)return t;if(n.startsWith("кривая_безье(")){double[] b=bezierControls(n);return безье(t,b[0],b[1],b[2],b[3]);}return switch(n){case "линейная"->t;case "ступенчатая"->0;case "плавная"->t*t*(3-2*t);case "сверхплавная"->t*t*t*(t*(6*t-15)+10);case "ускорение"->t*t;case "замедление"->t*(2-t);case "ускорение_замедление"->t<.5?2*t*t:1-2*(1-t)*(1-t);case "кубическое_ускорение"->t*t*t;case "кубическое_замедление"->1-Math.pow(1-t,3);case "кубическое_ускорение_замедление"->t<.5?4*t*t*t:1-Math.pow(2-2*t,3)/2;case "синусоидальное_ускорение"->1-Math.cos(t*Math.PI/2);case "синусоидальное_замедление"->Math.sin(t*Math.PI/2);case "синусоидальное_ускорение_замедление"->(1-Math.cos(Math.PI*t))/2;case "экспоненциальное_ускорение"->Math.pow(2,10*t-10);case "экспоненциальное_замедление"->1-Math.pow(2,-10*t);case "экспоненциальное_ускорение_замедление"->t<.5?Math.pow(2,20*t-10)/2:1-Math.pow(2,10-20*t)/2;case "отскок"->bounce(t);case "перелёт"->{double u=t-1;yield 1+2.70158*u*u*u+1.70158*u*u;}case "упругая"->Math.pow(2,-10*t)*Math.sin((10*t-.75)*2*Math.PI/3)+1;default->throw new AssertionError();};}
    
    private static double[] bezierControls(String n){if(!n.endsWith(")"))throw new IllegalArgumentException("Параметры Безье");String[] parts=n.substring("кривая_безье(".length(),n.length()-1).split(",",-1);if(parts.length!=4)throw new IllegalArgumentException("Четыре параметра Безье");double[] b=new double[4];for(int i=0;i<4;i++)b[i]=finite(Double.parseDouble(parts[i].strip()));unit(b[0]);unit(b[2]);return b;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String кривая_безье(double x1,double y1,double x2,double y2){unit(x1);finite(y1);unit(x2);finite(y2);return "кривая_безье("+x1+","+y1+","+x2+","+y2+")";}
    
    private static double bounce(double t){double n=7.5625,d=2.75;if(t<1/d)return n*t*t;if(t<2/d){t-=1.5/d;return n*t*t+.75;}if(t<2.5/d){t-=2.25/d;return n*t*t+.9375;}t-=2.625/d;return n*t*t+.984375;}
    private static double bezier(double a,double b,double t){double u=1-t;return 3*u*u*t*a+3*u*t*t*b+t*t*t;}
    public static double безье(double t,double x1,double y1,double x2,double y2){unit(t);unit(x1);unit(x2);finite(y1);finite(y2);if(t==0||t==1)return t;double lo=0,hi=1;for(int i=0;i<60;i++){double m=(lo+hi)/2;if(bezier(x1,x2,m)<t)lo=m;else hi=m;}double result=bezier(y1,y2,(lo+hi)/2);if(!Double.isFinite(result))throw new ArithmeticException("Диапазон Безье");return result;}
    


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String русское_имя(String name){return mode(name);}
    public static double применить(ВидПлавности вид,double t){return применить(вид.имя(),t);}
}
