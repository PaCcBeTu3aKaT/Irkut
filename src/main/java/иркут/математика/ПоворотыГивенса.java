package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПоворотыГивенса {
    private ПоворотыГивенса() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор rotation(double a, double b) { if(!Double.isFinite(a)||!Double.isFinite(b))throw new IllegalArgumentException();double scale=Math.max(Math.abs(a),Math.abs(b));if(scale==0)return new Вектор(new double[]{1,0});double x=a/scale,y=b/scale,n=Math.hypot(x,y);return new Вектор(new double[]{x/n,y/n}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор поворот(double a, double b) { return rotation(a, b); }
}
