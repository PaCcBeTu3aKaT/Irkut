package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МетодАдамса {
    private МетодАдамса() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ab4(ВекторноеПоле f, Вектор initial, double t, double dt, int steps) { if(!Double.isFinite(t)||!Double.isFinite(dt)||dt==0||steps<0)throw new IllegalArgumentException();Вектор y=initial;Вектор[] h=new Вектор[4];for(int i=0;i<steps;i++){Ядро.cancel();Вектор a=f.вычислить(t,y);h[i%4]=a;if(i<3){Вектор b=f.вычислить(t+dt/2,y.add(a.mul(dt/2))),c=f.вычислить(t+dt/2,y.add(b.mul(dt/2))),d=f.вычислить(t+dt,y.add(c.mul(dt)));y=y.add(a.add(b.mul(2)).add(c.mul(2)).add(d).mul(dt/6));}else y=y.add(a.mul(55).add(h[(i-1)%4].mul(-59)).add(h[(i-2)%4].mul(37)).add(h[(i-3)%4].mul(-9)).mul(dt/24));t+=dt;for(double z:y.data())if(!Double.isFinite(z))throw new ArithmeticException();}return y; }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор аб4(ВекторноеПоле f, Вектор initial, double t, double dt, int steps) { return ab4(f, initial, t, dt, steps); }
}
