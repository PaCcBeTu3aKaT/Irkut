package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УравнениеТелеграфиста {
    private УравнениеТелеграфиста() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица state, double inductance, double capacitance, double resistance, double conductance, double dx, double dt, int steps) { require(state.cols()==2&&inductance>0&&capacitance>0&&resistance>=0&&conductance>=0&&dx>0&&dt>=0&&steps>=0);finite(inductance,capacitance,resistance,conductance,dx,dt);require(dt/dx/Math.sqrt(inductance*capacitance)<=1);int n=state.rows();double[] a=state.data();finite(a);double ri=Math.exp(-.5*dt*resistance/inductance),gv=Math.exp(-.5*dt*conductance/capacitance);for(int k=0;k<steps;k++){for(int i=0;i<n;i++){a[i*2]*=gv;a[i*2+1]*=ri;}for(int i=0;i<n;i++)a[i*2+1]-=dt/(inductance*dx)*(a[((i+1)%n)*2]-a[i*2]);for(int i=0;i<n;i++)a[i*2]-=dt/(capacitance*dx)*(a[i*2+1]-a[((i+n-1)%n)*2+1]);for(int i=0;i<n;i++){a[i*2]*=gv;a[i*2+1]*=ri;finite(a[i*2],a[i*2+1]);}}return new Матрица(n,2,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица state, double inductance, double capacitance, double resistance, double conductance, double dx, double dt, int steps) { return эволюция(state, inductance, capacitance, resistance, conductance, dx, dt, steps); }
    public static double импеданс(double inductance, double capacitance) { finite(inductance,capacitance);require(inductance>0&&capacitance>0);return Math.sqrt(inductance)/Math.sqrt(capacitance); }
    public static double impedance(double inductance, double capacitance) { return импеданс(inductance, capacitance); }
}
