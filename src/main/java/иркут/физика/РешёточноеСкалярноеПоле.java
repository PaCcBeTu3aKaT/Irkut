package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class РешёточноеСкалярноеПоле {
    private РешёточноеСкалярноеПоле() {}

    public static double action(Вектор field, Вектор sizes, double massSquared, double coupling) { int[] sh=Сетка.shape(sizes.data(),field.size(),1);return ЯдроКТП.scalarAction(field.data(),sh,massSquared,coupling); }
    public static double действие(Вектор field, Вектор sizes, double massSquared, double coupling) { return action(field, sizes, massSquared, coupling); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор metropolis(Вектор initial, Вектор sizes, double massSquared, double coupling, double proposal, int sweeps, long seed) { int[] sh=Сетка.shape(sizes.data(),initial.size(),1);return new Вектор(ЯдроКТП.scalarMetropolis(initial.data(),sh,massSquared,coupling,proposal,sweeps,seed)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор метрополис(Вектор initial, Вектор sizes, double massSquared, double coupling, double proposal, int sweeps, long seed) { return metropolis(initial, sizes, massSquared, coupling, proposal, sweeps, seed); }
}
