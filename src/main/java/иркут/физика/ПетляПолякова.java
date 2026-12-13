package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПетляПолякова {
    private ПетляПолякова() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор average(Матрица links, Вектор sizes, int axis) { int[] sh=Сетка.shape(sizes.data(),links.rows()/sizes.size(),1);if(links.cols()!=18)throw new IllegalArgumentException();return new Вектор(ЯдроКТП.polyakovFlat(links.data(),sh,axis)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор средняя(Матрица links, Вектор sizes, int axis) { return average(links, sizes, axis); }
}
