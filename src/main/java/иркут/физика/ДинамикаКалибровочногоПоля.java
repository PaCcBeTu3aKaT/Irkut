package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ДинамикаКалибровочногоПоля {
    private ДинамикаКалибровочногоПоля(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic, double dt, int steps){return new Матрица(state.rows(),state.cols(),ЯдроСверхпроводимости.evolveFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1),alpha,beta,stiffness,magnetic,dt,steps));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic, double dt, int steps){return эволюция(state, sizes, alpha, beta, stiffness, magnetic, dt, steps);}
    public static double энергия(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return ЯдроСверхпроводимости.hamiltonianFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1),alpha,beta,stiffness,magnetic);}
    public static double energy(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return энергия(state, sizes, alpha, beta, stiffness, magnetic);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор гаусс(Матрица state, Вектор sizes){return new Вектор(ЯдроСверхпроводимости.gaussFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор gauss(Матрица state, Вектор sizes){return гаусс(state, sizes);}
}
