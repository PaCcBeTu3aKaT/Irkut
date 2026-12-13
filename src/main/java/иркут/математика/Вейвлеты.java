package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class Вейвлеты {
    private Вейвлеты() {}

    private static final double[] H={(1+Math.sqrt(3))/(4*Math.sqrt(2)),(3+Math.sqrt(3))/(4*Math.sqrt(2)),(3-Math.sqrt(3))/(4*Math.sqrt(2)),(1-Math.sqrt(3))/(4*Math.sqrt(2))};
    private static void check(int n,int levels){if(levels<0)throw new IllegalArgumentException("Уровни");for(int i=0;i<levels;i++){if(n<4||(n&1)!=0)throw new IllegalArgumentException("Длина D4");n/=2;}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор добеши4(Вектор input, int levels) { double[] a=input.data();check(a.length,levels);double[] b=a.clone();for(int n=a.length,l=0;l<levels;l++,n/=2){Arrays.fill(b,0,n,0);for(int i=0;i<n/2;i++)for(int j=0;j<4;j++){double v=a[(2*i+j)%n];b[i]+=H[j]*v;b[i+n/2]+=(j%2==0?1:-1)*H[3-j]*v;}System.arraycopy(b,0,a,0,n);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор d4(Вектор input, int levels) { return добеши4(input, levels); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор обратное_добеши4(Вектор input, int levels) { double[] a=input.data();check(a.length,levels);double[] b=a.clone();for(int l=levels-1;l>=0;l--){int n=a.length>>l;Arrays.fill(b,0,n,0);for(int i=0;i<n/2;i++)for(int j=0;j<4;j++)b[(2*i+j)%n]+=H[j]*a[i]+(j%2==0?1:-1)*H[3-j]*a[i+n/2];System.arraycopy(b,0,a,0,n);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор id4(Вектор input, int levels) { return обратное_добеши4(input, levels); }

    private static void liftingCheck(int n,int levels){if(levels<0)throw new IllegalArgumentException("Уровни");for(int l=0;l<levels;l++,n/=2)if(n<2||(n&1)!=0)throw new IllegalArgumentException("Длина CDF 5/3");}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вперед53(Вектор input, int levels) { double[] a=input.data(),b=a.clone();liftingCheck(a.length,levels);for(int l=0,n=a.length;l<levels;l++,n/=2){int m=n/2;for(int i=0;i<m;i++)b[i+m]=a[2*i+1]-.5*(a[2*i]+a[2*((i+1)%m)]);for(int i=0;i<m;i++)b[i]=a[2*i]+.25*(b[i+m]+b[(i+m-1)%m+m]);System.arraycopy(b,0,a,0,n);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор cdf53(Вектор input, int levels) { return вперед53(input, levels); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор назад53(Вектор input, int levels) { double[] a=input.data(),b=a.clone();liftingCheck(a.length,levels);for(int l=levels-1;l>=0;l--){int n=a.length>>l,m=n/2;for(int i=0;i<m;i++)b[2*i]=a[i]-.25*(a[i+m]+a[(i+m-1)%m+m]);for(int i=0;i<m;i++)b[2*i+1]=a[i+m]+.5*(b[2*i]+b[2*((i+1)%m)]);System.arraycopy(b,0,a,0,n);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор icdf53(Вектор input, int levels) { return назад53(input, levels); }
}
