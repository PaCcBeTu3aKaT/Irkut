package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПроксимальныеОператоры {
    private ПроксимальныеОператоры() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор мягкий_порог(Вектор x, double lambda) {
        finite(lambda);require(lambda>=0);double[] a=x.data();finite(a);for(int i=0;i<a.length;i++)a[i]=Math.copySign(Math.max(0,Math.abs(a[i])-lambda),a[i]);return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор softThreshold(Вектор x, double lambda) { return мягкий_порог(x, lambda); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор групповой_порог(Вектор x, double lambda) {
        finite(lambda);require(lambda>=0);double[] a=x.data();finite(a);double norm=0;for(double q:a)norm=Math.hypot(norm,q);double k=norm==0?0:Math.max(0,1-lambda/norm);for(int i=0;i<a.length;i++)a[i]*=k;return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор groupThreshold(Вектор x, double lambda) { return групповой_порог(x, lambda); }

}
