package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class РавновесиеХимическихРеакций {
    private РавновесиеХимическихРеакций() {}

    public static double константа(double deltaG, double temperature) {
        if(!(temperature>0&&Double.isFinite(temperature)&&Double.isFinite(deltaG)))throw new IllegalArgumentException();return Math.exp(-deltaG/(8.31446261815324*temperature));
    }
    public static double equilibriumConstant(double deltaG, double temperature) { return константа(deltaG, temperature); }
    public static double степень_диссоциации(double k, double pressureRatio) {
        if(!(k>=0&&pressureRatio>0&&Double.isFinite(k)&&Double.isFinite(pressureRatio)))throw new IllegalArgumentException();return Math.sqrt(k/(k+4*pressureRatio));
    }
    public static double dissociation(double k, double pressureRatio) { return степень_диссоциации(k, pressureRatio); }
}
