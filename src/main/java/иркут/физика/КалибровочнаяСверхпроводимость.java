package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class КалибровочнаяСверхпроводимость {
    private КалибровочнаяСверхпроводимость(){}
    public static double энергия(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return ЯдроСверхпроводимости.energyFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1),alpha,beta,stiffness,magnetic);}
    public static double energy(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return энергия(state, sizes, alpha, beta, stiffness, magnetic);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица градиент(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return new Матрица(state.rows(),state.cols(),ЯдроСверхпроводимости.gradientFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1),alpha,beta,stiffness,magnetic));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица gradient(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic){return градиент(state, sizes, alpha, beta, stiffness, magnetic);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица релаксация(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic, double step, int steps){return new Матрица(state.rows(),state.cols(),ЯдроСверхпроводимости.relaxFlat(state.data(),Сетка.shape(sizes.data(),state.rows(),1),alpha,beta,stiffness,magnetic,step,steps));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица relax(Матрица state, Вектор sizes, double alpha, double beta, double stiffness, double magnetic, double step, int steps){return релаксация(state, sizes, alpha, beta, stiffness, magnetic, step, steps);}
}
