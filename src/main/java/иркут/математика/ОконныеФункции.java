package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ОконныеФункции {
    private ОконныеФункции() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор window(int n, int kind) { if(n<1||kind<0||kind>2)throw new IllegalArgumentException();double[] a=new double[n];if(n==1)a[0]=1;else for(int i=0;i<n;i++){double t=2*Math.PI*i/(n-1);a[i]=kind==0?.5-.5*Math.cos(t):kind==1?.54-.46*Math.cos(t):.42-.5*Math.cos(t)+.08*Math.cos(2*t);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор окно(int n, int kind) { return window(n, kind); }
}
