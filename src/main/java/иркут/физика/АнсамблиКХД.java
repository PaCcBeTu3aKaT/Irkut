package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class АнсамблиКХД {
    private АнсамблиКХД() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица measure(Матрица initial, Вектор sizes, double beta, double mass, double wilson, double dt, int trajectorySteps, int burn, int samples, int stride, int axis, long seed) { if(burn<0||samples<1||stride<1||sizes.size()<2||!(beta>=0&&Double.isFinite(beta)))throw new IllegalArgumentException();Random rng=new Random(seed);Матрица u=КвантовоеПоле.hmcSU3(initial,sizes,beta,mass,wilson,dt,trajectorySteps,burn,rng.nextLong());double[] out=new double[Math.multiplyExact(samples,3)];int d=sizes.size(),n=u.rows()/d;for(int j=0;j<samples;j++){Ядро.cancel();u=КвантовоеПоле.hmcSU3(u,sizes,beta,mass,wilson,dt,trajectorySteps,stride,rng.nextLong());int base=j*3;out[base]=1-КвантовоеПоле.wilsonSU3(u,sizes,1)/(n*d*(d-1)/2.0);Вектор p=ПетляПолякова.average(u,sizes,axis);out[base+1]=p.get(0);out[base+2]=p.get(1);}return new Матрица(samples,3,out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица измерить(Матрица initial, Вектор sizes, double beta, double mass, double wilson, double dt, int trajectorySteps, int burn, int samples, int stride, int axis, long seed) { return measure(initial, sizes, beta, mass, wilson, dt, trajectorySteps, burn, samples, stride, axis, seed); }
}
