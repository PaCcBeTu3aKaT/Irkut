package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПсевдофермионныйРешатель {
    private ПсевдофермионныйРешатель() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица operator, Вектор phi, double tolerance, int iterations) { if(operator.cols()!=2*operator.rows())throw new IllegalArgumentException();return new Вектор(ЯдроКТП.normalSolveFlat(operator.data(),operator.rows(),phi.data(),tolerance,iterations)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица operator, Вектор phi, double tolerance, int iterations) { return solve(operator, phi, tolerance, iterations); }
    public static double action(Матрица operator, Вектор phi, double tolerance, int iterations) { if(operator.cols()!=2*operator.rows())throw new IllegalArgumentException();double[] a=phi.data(),x=ЯдроКТП.normalSolveFlat(operator.data(),operator.rows(),a,tolerance,iterations);return Ядро.dot(a,x); }
    public static double действие(Матрица operator, Вектор phi, double tolerance, int iterations) { return action(operator, phi, tolerance, iterations); }
}
