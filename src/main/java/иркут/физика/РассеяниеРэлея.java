package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class РассеяниеРэлея {
    private РассеяниеРэлея() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор рэлеевский_предел(double radius, double wavelength, double relativeIndex) {
        if(!(radius>0&&wavelength>0&&relativeIndex>0&&Double.isFinite(radius+wavelength+relativeIndex)))throw new IllegalArgumentException();double x=2*Math.PI*radius/wavelength;if(x>0.1)throw new IllegalArgumentException("Вне области применимости Рэлея");double q=relativeIndex*relativeIndex,f=(q-1)/(q+2),eff=8.0/3*Math.pow(x,4)*f*f;return new Вектор(new double[]{eff,Math.PI*radius*radius*eff});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор rayleigh(double radius, double wavelength, double relativeIndex) { return рэлеевский_предел(radius, wavelength, relativeIndex); }
}
