package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Седиментация {
    private Седиментация() {}

    public static double стокс(double radius, double densityParticle, double densityFluid, double viscosity, double gravity) { if(!(radius>=0&&densityParticle>=0&&densityFluid>=0&&viscosity>0&&gravity>=0&&Double.isFinite(radius+densityParticle+densityFluid+viscosity+gravity)))throw new IllegalArgumentException();return 2*radius*radius*(densityParticle-densityFluid)*gravity/(9*viscosity); }
    public static double stokesVelocity(double radius, double densityParticle, double densityFluid, double viscosity, double gravity) { return стокс(radius, densityParticle, densityFluid, viscosity, gravity); }
    public static double релаксация(double radius, double densityParticle, double viscosity) { if(!(radius>=0&&densityParticle>0&&viscosity>0&&Double.isFinite(radius+densityParticle+viscosity)))throw new IllegalArgumentException();return 2*densityParticle*radius*radius/(9*viscosity); }
    public static double relaxationTime(double radius, double densityParticle, double viscosity) { return релаксация(radius, densityParticle, viscosity); }
}
