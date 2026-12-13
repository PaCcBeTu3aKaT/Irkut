package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class Пьезоэлектричество {
    private Пьезоэлектричество() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор отклик(double stress, double field, double compliance, double piezo, double permittivity) {
        finite(stress,field,compliance,piezo,permittivity);require(compliance>0&&permittivity>0&&Math.abs(piezo)/Math.sqrt(compliance)<Math.sqrt(permittivity));return new Вектор(new double[]{compliance*stress+piezo*field,piezo*stress+permittivity*field});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор response(double stress, double field, double compliance, double piezo, double permittivity) { return отклик(stress, field, compliance, piezo, permittivity); }

}
