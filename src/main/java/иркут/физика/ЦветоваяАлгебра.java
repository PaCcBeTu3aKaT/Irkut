package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ЦветоваяАлгебра {
    private ЦветоваяАлгебра() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор multiply(Вектор a, Вектор b) { double[] x=a.data(),y=b.data();ЯдроКТП.validate(x);ЯдроКТП.validate(y);return new Вектор(ЯдроКТП.multiply(x,y)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор умножить(Вектор a, Вектор b) { return multiply(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор adjoint(Вектор a) { double[] x=a.data();ЯдроКТП.validate(x);return new Вектор(ЯдроКТП.adjoint(x)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор сопряжённая(Вектор a) { return adjoint(a); }
}
