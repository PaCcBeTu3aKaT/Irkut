package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЧислаПодобия {
    private ЧислаПодобия() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вычислить(double density, double velocity, double length, double viscosity, double diffusivity, double surfaceTension) {
        finite(density,velocity,length,viscosity,diffusivity,surfaceTension);require(density>0&&velocity>=0&&length>0&&viscosity>0&&diffusivity>0&&surfaceTension>0);double nu=viscosity/density;return new Вектор(new double[]{velocity*length/nu,velocity*length/diffusivity,nu/diffusivity,density*velocity*velocity*length/surfaceTension});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор numbers(double density, double velocity, double length, double viscosity, double diffusivity, double surfaceTension) { return вычислить(density, velocity, length, viscosity, diffusivity, surfaceTension); }

}
