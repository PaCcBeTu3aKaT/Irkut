package иркут.физика;

public final class Упругость {
    private Упругость() {}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double момент_инерции_прямоугольника(double width,double height){return result(Физика.положительное(width)*Math.pow(Физика.положительное(height),3)/12);}
    public static double rectangularInertia(double width,double height){return момент_инерции_прямоугольника(width,height);}
    public static double момент_инерции_круга(double radius){return result(Math.PI*Math.pow(Физика.положительное(radius),4)/4);}
    public static double circularInertia(double radius){return момент_инерции_круга(radius);}
    public static double прогиб_консоли(double force,double length,double young,double inertia){return result(Физика.конечное(force)*Math.pow(Физика.положительное(length),3)/3/Физика.положительное(young)/Физика.положительное(inertia));}
    public static double cantileverDeflection(double force,double length,double young,double inertia){return прогиб_консоли(force,length,young,inertia);}
    public static double прогиб_балки(double force,double length,double young,double inertia){return result(Физика.конечное(force)*Math.pow(Физика.положительное(length),3)/48/Физика.положительное(young)/Физика.положительное(inertia));}
    public static double simplySupportedDeflection(double force,double length,double young,double inertia){return прогиб_балки(force,length,young,inertia);}
    public static double критическая_сила_эйлера(double young,double inertia,double effectiveLength){double l=Физика.положительное(effectiveLength);return result(Math.PI*Math.PI*Физика.положительное(young)*Физика.положительное(inertia)/l/l);}
    public static double eulerBucklingLoad(double young,double inertia,double effectiveLength){return критическая_сила_эйлера(young,inertia,effectiveLength);}
}
