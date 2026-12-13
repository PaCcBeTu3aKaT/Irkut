package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПетлиВильсона {
    private ПетлиВильсона() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор loop(Матрица links, Вектор sizes, int start, Вектор path) { int[] sh=Сетка.shape(sizes.data(),links.rows()/sizes.size(),1);if(links.cols()!=18)throw new IllegalArgumentException();return new Вектор(ЯдроКТП.loopFlat(links.data(),sh,start,path.data())); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор петля(Матрица links, Вектор sizes, int start, Вектор path) { return loop(links, sizes, start, path); }
}
