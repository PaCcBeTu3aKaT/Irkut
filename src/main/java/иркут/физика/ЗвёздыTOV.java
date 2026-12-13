package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ЗвёздыTOV {
    private ЗвёздыTOV() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица polytrope(double centralDensity, double k, double gamma, double dr, int maxSteps) { double[] flat=ЯдроОТО.tovFlat(centralDensity,k,gamma,dr,maxSteps);return new Матрица(flat.length/5,5,flat); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица политропа(double centralDensity, double k, double gamma, double dr, int maxSteps) { return polytrope(centralDensity, k, gamma, dr, maxSteps); }
}
