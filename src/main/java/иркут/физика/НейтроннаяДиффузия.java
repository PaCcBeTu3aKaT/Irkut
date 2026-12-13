package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class НейтроннаяДиффузия {
    private НейтроннаяДиффузия() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор стационарная_1D(Вектор source, double diffusion, double absorption, double dx) { if(!(diffusion>0&&absorption>=0&&dx>0&&Double.isFinite(diffusion+absorption+dx)))throw new IllegalArgumentException();int n=source.size();double q=diffusion/dx/dx;double[] l=new double[n],u=new double[n],d=new double[n];Arrays.fill(l,-q);Arrays.fill(u,-q);Arrays.fill(d,2*q+absorption);return ТрёхдиагональныеСистемы.solve(new Вектор(l),new Вектор(d),new Вектор(u),source); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор steady1D(Вектор source, double diffusion, double absorption, double dx) { return стационарная_1D(source, diffusion, absorption, dx); }
}
