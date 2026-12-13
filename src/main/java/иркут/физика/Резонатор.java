package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Резонатор {
    private Резонатор() {}

    public static double амплитуда(double force, double mass, double omega0, double damping, double omega) {
        if(!(mass>0&&omega0>0&&damping>=0&&omega>=0&&Double.isFinite(force)))throw new IllegalArgumentException();return Math.abs(force/mass)/Math.hypot((omega0-omega)*(omega0+omega),2*damping*omega);
    }
    public static double amplitude(double force, double mass, double omega0, double damping, double omega) { return амплитуда(force, mass, omega0, damping, omega); }
    public static double фаза(double omega0, double damping, double omega) {
        if(!(omega0>0&&damping>=0&&omega>=0))throw new IllegalArgumentException();return Math.atan2(2*damping*omega,(omega0-omega)*(omega0+omega));
    }
    public static double phase(double omega0, double damping, double omega) { return фаза(omega0, damping, omega); }
}
