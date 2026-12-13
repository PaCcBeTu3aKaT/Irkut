package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class Термостаты {
    private Термостаты() {}
    private static void validate(Матрица v,Вектор m){if(v.cols()!=3||v.rows()!=m.size())throw new IllegalArgumentException("Размер скоростей");for(int i=0;i<m.size();i++){Физика.положительное(m.get(i));for(int j=0;j<3;j++)Физика.конечное(v.get(i,j));}}

    public static double температура(Матрица velocities, Вектор masses) {
        validate(velocities,masses);double energy=0;for(int i=0;i<masses.size();i++)for(int j=0;j<3;j++){double x=velocities.get(i,j);energy+=masses.get(i)*x*x;}return Физика.конечное(energy/(3.0*masses.size())/Физика.kB);
    }
    public static double temperature(Матрица velocities, Вектор masses) { return температура(velocities, masses); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица ланжевен(Матрица velocities, Вектор masses, double temperature, double friction, double dt, long seed) {
        validate(velocities,masses);if(!(temperature>=0&&Double.isFinite(temperature)&&friction>=0&&Double.isFinite(friction)&&dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException("Термостат");double decay=Math.exp(-friction*dt),var=-Math.expm1(-2*friction*dt);if(dt==0||friction==0)return velocities;int n=velocities.rows();double[] out=velocities.data();Random rng=new Random(seed);for(int i=0;i<n;i++){double sd=Math.sqrt(Физика.kB*temperature/masses.get(i)*var);int o=i*3;for(int j=0;j<3;j++)out[o+j]=Физика.конечное(decay*out[o+j]+sd*rng.nextGaussian());}return new Матрица(n,3,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица langevin(Матрица velocities, Вектор masses, double temperature, double friction, double dt, long seed) { return ланжевен(velocities, masses, temperature, friction, dt, seed); }
}
