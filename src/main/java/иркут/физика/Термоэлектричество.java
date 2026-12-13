package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Термоэлектричество {
    private Термоэлектричество() {}

    public static double эффект_пельтье(double seebeck, double temperature, double current) { if(!(temperature>=0&&Double.isFinite(seebeck)&&Double.isFinite(temperature)&&Double.isFinite(current)))throw new IllegalArgumentException();return seebeck*temperature*current; }
    public static double peltier(double seebeck, double temperature, double current) { return эффект_пельтье(seebeck, temperature, current); }
    public static double тепловой_поток(double seebeck, double cold, double hot, double current, double resistance, double conductance) { if(!(hot>=cold&&cold>=0&&resistance>=0&&conductance>=0&&Double.isFinite(hot+cold+current+resistance+conductance+seebeck)))throw new IllegalArgumentException();return peltier(seebeck,cold,current)-0.5*current*current*resistance-conductance*(hot-cold); }
    public static double coldHeat(double seebeck, double cold, double hot, double current, double resistance, double conductance) { return тепловой_поток(seebeck, cold, hot, current, resistance, conductance); }
}
