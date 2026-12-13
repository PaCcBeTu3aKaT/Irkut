package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class РавновесиеДоннана {
    private РавновесиеДоннана() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор концентрации(double salt, double fixedCharge) {
        finite(salt,fixedCharge);require(salt>0);double h=Math.hypot(fixedCharge*.5,salt),big=result(h+Math.abs(fixedCharge*.5)),small=salt*(salt/big);return new Вектор(fixedCharge>=0?new double[]{small,big}:new double[]{big,small});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор concentrations(double salt, double fixedCharge) { return концентрации(salt, fixedCharge); }
    public static double потенциал(double salt, double fixedCharge) {
        finite(salt,fixedCharge);require(salt>0);double ratio=Math.abs(fixedCharge)/salt,z=ratio*.5;double a=Double.isInfinite(ratio)?Math.log(Math.abs(fixedCharge))-Math.log(salt):z>1e150?Math.log(z)+Math.log(2):Math.log1p(z+z*z/(1+Math.hypot(1,z)));return Math.copySign(result(a),fixedCharge);
    }
    public static double potential(double salt, double fixedCharge) { return потенциал(salt, fixedCharge); }

}
