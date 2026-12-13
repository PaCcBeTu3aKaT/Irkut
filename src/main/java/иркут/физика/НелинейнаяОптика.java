package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class НелинейнаяОптика {
    private НелинейнаяОптика() {}


    public static double керр(double index, double n2, double intensity) {
        Физика.положительное(index);Физика.конечное(n2);if(!(intensity>=0&&Double.isFinite(intensity)))throw new IllegalArgumentException();return Физика.конечное(Math.fma(n2,intensity,index));
    }
    public static double kerrIndex(double index, double n2, double intensity) { return керр(index, n2, intensity); }

    public static double фазовое_рассогласование(double mismatch, double length) {
        if(!(length>=0&&Double.isFinite(length)))throw new IllegalArgumentException();double x=Физика.конечное(mismatch*length/2);double q=x==0?1:Math.sin(x)/x;return q*q;
    }
    public static double phaseMatching(double mismatch, double length) { return фазовое_рассогласование(mismatch, length); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица самофазовая_модуляция(Матрица envelope, double coefficient, double length) {
        if(envelope.cols()!=2||!(length>=0&&Double.isFinite(length)))throw new IllegalArgumentException();Физика.конечное(coefficient);int n=envelope.rows();double[] a=envelope.data();for(int k=0;k<n;k++){int o=k*2;double r=a[o],i=a[o+1],phase=Физика.конечное(coefficient*length*(r*r+i*i)),c=Math.cos(phase),s=Math.sin(phase);a[o]=Физика.конечное(c*r-s*i);a[o+1]=Физика.конечное(s*r+c*i);}return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица selfPhaseModulation(Матрица envelope, double coefficient, double length) { return самофазовая_модуляция(envelope, coefficient, length); }
}
