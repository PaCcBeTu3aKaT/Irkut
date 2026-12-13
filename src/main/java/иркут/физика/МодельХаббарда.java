package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МодельХаббарда {
    private МодельХаббарда() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица синглет(double hopping, double interaction) {
        finite(hopping,interaction);return Матрица.ofRows(new double[][]{{interaction,0,-Math.sqrt(2)*hopping},{0,interaction,-Math.sqrt(2)*hopping},{-Math.sqrt(2)*hopping,-Math.sqrt(2)*hopping,0}});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица singlet(double hopping, double interaction) { return синглет(hopping, interaction); }
    public static double основная_энергия(double hopping, double interaction) {
        finite(hopping,interaction);double scale=Math.max(Math.abs(hopping),Math.abs(interaction));if(scale==0)return 0;double u=interaction/scale*.5,t=2*(hopping/scale),h=Math.hypot(u,t);if(u>0&&h>0){double q=t/(h+u);return result(-(hopping*q)*2);}return result(scale*(u-h));
    }
    public static double groundEnergy(double hopping, double interaction) { return основная_энергия(hopping, interaction); }

}
