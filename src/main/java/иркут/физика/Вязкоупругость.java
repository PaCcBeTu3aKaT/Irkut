package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class Вязкоупругость {
    private Вязкоупругость() {}


    public static double релаксация_максвелла(double initialStress, double modulus, double viscosity, double strainRate, double dt) {
        Физика.положительное(modulus);Физика.положительное(viscosity);Физика.конечное(initialStress);Физика.конечное(strainRate);if(!(dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException();double x=dt*modulus/viscosity;return Физика.конечное(initialStress*Math.exp(-x)-viscosity*strainRate*Math.expm1(-x));
    }
    public static double maxwellRelaxation(double initialStress, double modulus, double viscosity, double strainRate, double dt) { return релаксация_максвелла(initialStress, modulus, viscosity, strainRate, dt); }

    public static double ползучесть_кельвина(double initialStrain, double stress, double modulus, double viscosity, double dt) {
        Физика.положительное(modulus);Физика.положительное(viscosity);Физика.конечное(initialStrain);Физика.конечное(stress);if(!(dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException();double x=dt*modulus/viscosity;return Физика.конечное(initialStrain*Math.exp(-x)-stress/modulus*Math.expm1(-x));
    }
    public static double kelvinCreep(double initialStrain, double stress, double modulus, double viscosity, double dt) { return ползучесть_кельвина(initialStrain, stress, modulus, viscosity, dt); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор обобщённый_максвелл(Вектор strain, double equilibriumModulus, Вектор moduli, Вектор times, double dt) {
        if(moduli.size()!=times.size()||!(equilibriumModulus>=0&&Double.isFinite(equilibriumModulus)))throw new IllegalArgumentException();Физика.положительное(dt);double[] s=new double[moduli.size()],out=new double[strain.size()];for(int j=0;j<s.length;j++){Физика.положительное(moduli.get(j));Физика.положительное(times.get(j));}out[0]=equilibriumModulus*Физика.конечное(strain.get(0));for(int i=1;i<out.length;i++){double x=Физика.конечное(strain.get(i)),rate=(x-strain.get(i-1))/dt;out[i]=equilibriumModulus*x;for(int j=0;j<s.length;j++){double a=dt/times.get(j);s[j]=s[j]*Math.exp(-a)-moduli.get(j)*times.get(j)*rate*Math.expm1(-a);out[i]+=s[j];}Физика.конечное(out[i]);}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор generalizedMaxwell(Вектор strain, double equilibriumModulus, Вектор moduli, Вектор times, double dt) { return обобщённый_максвелл(strain, equilibriumModulus, moduli, times, dt); }
}
