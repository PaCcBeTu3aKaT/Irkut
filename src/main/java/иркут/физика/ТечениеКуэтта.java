package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ТечениеКуэтта {
    private ТечениеКуэтта() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double скорость(double y, double height, double lower, double upper, double pressureGradient, double viscosity) {
        finite(y,height,lower,upper,pressureGradient,viscosity);require(height>0&&y>=0&&y<=height&&viscosity>0);double t=y/height;return result((1-t)*lower+t*upper-pressureGradient/(2*viscosity)*y*(height-y));
    }
    public static double velocity(double y, double height, double lower, double upper, double pressureGradient, double viscosity) { return скорость(y, height, lower, upper, pressureGradient, viscosity); }
    public static double расход(double height, double lower, double upper, double pressureGradient, double viscosity) {
        finite(height,lower,upper,pressureGradient,viscosity);require(height>0&&viscosity>0);return result(height*(lower*.5+upper*.5)-pressureGradient/(12*viscosity)*height*height*height);
    }
    public static double flow(double height, double lower, double upper, double pressureGradient, double viscosity) { return расход(height, lower, upper, pressureGradient, viscosity); }

}
