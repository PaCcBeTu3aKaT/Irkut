package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class СпектральныеКорреляторы {
    private СпектральныеКорреляторы() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор effectiveMass(Вектор correlator, double dt, boolean periodic) { if(!(dt>0&&Double.isFinite(dt))||correlator.size()<(periodic?3:2))throw new IllegalArgumentException();for(double x:correlator.data())if(!(x>0&&Double.isFinite(x)))throw new IllegalArgumentException();int n=correlator.size()-(periodic?2:1);double[] a=new double[n];for(int i=0;i<n;i++){if(!periodic)a[i]=(Math.log(correlator.get(i))-Math.log(correlator.get(i+1)))/dt;else{double z=(correlator.get(i)/correlator.get(i+1)+correlator.get(i+2)/correlator.get(i+1))/2;if(z<1)throw new ArithmeticException("No real cosh mass");a[i]=(Math.log(z+Math.sqrt(z-1)*Math.sqrt(z+1)))/dt;}}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эффективная_масса(Вектор correlator, double dt, boolean periodic) { return effectiveMass(correlator, dt, periodic); }
}
