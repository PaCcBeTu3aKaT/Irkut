package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КонвекцияРэлеяБенара {
    private КонвекцияРэлеяБенара() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double рэлея(double gravity, double expansion, double difference, double height, double viscosity, double diffusivity) {
        finite(gravity,expansion,difference,height,viscosity,diffusivity);require(gravity>=0&&expansion>=0&&height>0&&viscosity>0&&diffusivity>0);return result(gravity*expansion*difference*height*height*height/(viscosity*diffusivity));
    }
    public static double rayleigh(double gravity, double expansion, double difference, double height, double viscosity, double diffusivity) { return рэлея(gravity, expansion, difference, height, viscosity, diffusivity); }
    public static double нейтральное(double waveNumber) {
        finite(waveNumber);require(waveNumber>0);double q=waveNumber*waveNumber+Math.PI*Math.PI;return result(q*q*q/(waveNumber*waveNumber));
    }
    public static double neutral(double waveNumber) { return нейтральное(waveNumber); }

}
