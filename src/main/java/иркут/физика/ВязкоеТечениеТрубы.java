package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ВязкоеТечениеТрубы {
    private ВязкоеТечениеТрубы() {}

    public static double расход(double radius, double length, double viscosity, double pressureDrop) {
        if(!(radius>0&&length>0&&viscosity>0&&Double.isFinite(pressureDrop)))throw new IllegalArgumentException();return Math.PI*Math.pow(radius,4)*pressureDrop/(8*viscosity*length);
    }
    public static double flow(double radius, double length, double viscosity, double pressureDrop) { return расход(radius, length, viscosity, pressureDrop); }
    public static double скорость(double radius, double r, double length, double viscosity, double pressureDrop) {
        if(!(radius>0&&r>=0&&r<=radius&&length>0&&viscosity>0&&Double.isFinite(pressureDrop)))throw new IllegalArgumentException();return pressureDrop*(radius-r)*(radius+r)/(4*viscosity*length);
    }
    public static double velocity(double radius, double r, double length, double viscosity, double pressureDrop) { return скорость(radius, r, length, viscosity, pressureDrop); }
}
