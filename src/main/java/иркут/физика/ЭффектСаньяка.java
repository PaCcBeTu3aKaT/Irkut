package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЭффектСаньяка {
    private ЭффектСаньяка() {}

    public static double задержка(double area, double omega) { if(!(area>=0&&Double.isFinite(area)&&Double.isFinite(omega)))throw new IllegalArgumentException();return 4*area*omega/(299792458.0*299792458.0); }
    public static double delay(double area, double omega) { return задержка(area, omega); }
    public static double фаза(double area, double omega, double wavelength) { if(!(wavelength>0&&Double.isFinite(wavelength)))throw new IllegalArgumentException();return 2*Math.PI*299792458.0*delay(area,omega)/wavelength; }
    public static double phase(double area, double omega, double wavelength) { return фаза(area, omega, wavelength); }
}
