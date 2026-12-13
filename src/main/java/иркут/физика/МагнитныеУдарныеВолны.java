package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МагнитныеУдарныеВолны {
    private МагнитныеУдарныеВолны() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, double gamma, double bx, double dx, double dt, int steps, boolean periodic) { if(initial.cols()!=7)throw new IllegalArgumentException();return new Матрица(initial.rows(),7,иркут.наука.внутреннее.ЯдроMHD.evolveFlat(initial.data(),initial.rows(),gamma,bx,dx,dt,steps,periodic)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, double gamma, double bx, double dx, double dt, int steps, boolean periodic) { return evolve(initial, gamma, bx, dx, dt, steps, periodic); }
}
