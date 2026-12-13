package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class Полупроводники {
    private Полупроводники() {}

    private static double bern(double x){if(!Double.isFinite(x))throw new ArithmeticException("Потенциал");if(Math.abs(x)<1e-5)return 1-x/2+x*x/12;if(x>700)return 0;return x/Math.expm1(x);}

    public static double ферми(double energy, double chemicalPotential, double temperature) { double x=(Физика.конечное(energy)-Физика.конечное(chemicalPotential))/(Физика.kB*Физика.положительное(temperature));return x>=0?Math.exp(-x)/(1+Math.exp(-x)):1/(1+Math.exp(x)); }
    public static double fermiDirac(double energy, double chemicalPotential, double temperature) { return ферми(energy, chemicalPotential, temperature); }
    public static double проводимость(double electrons, double holes, double mobilityN, double mobilityP) { if(!(electrons>=0&&holes>=0&&mobilityN>=0&&mobilityP>=0))throw new IllegalArgumentException("Плотность или подвижность");return Физика.конечное(Физика.e*(electrons*mobilityN+holes*mobilityP)); }
    public static double conductivity(double electrons, double holes, double mobilityN, double mobilityP) { return проводимость(electrons, holes, mobilityN, mobilityP); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор дрейф_диффузия(Вектор density, Вектор reducedEnergy, double diffusion, double dx, double dt, int steps) { int n=density.size();if(reducedEnergy.size()!=n||!(diffusion>=0&&Double.isFinite(diffusion)&&dx>0&&Double.isFinite(dx)&&dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException("Перенос");double[] a=density.data(),right=new double[n],left=new double[n];double s=diffusion*dt/dx/dx;for(int i=0;i<n;i++){if(!(a[i]>=0&&Double.isFinite(a[i])))throw new IllegalArgumentException("Плотность");double z=reducedEnergy.get((i+1)%n)-reducedEnergy.get(i);right[i]=s*bern(z);left[i]=s*bern(-z);}for(int i=0;i<n;i++)if(!(right[i]+left[(i+n-1)%n]<=1))throw new IllegalArgumentException("CFL SG");for(int k=0;k<steps;k++){double[] b=new double[n];for(int i=0;i<n;i++){int j=(i+n-1)%n;b[i]=(1-right[i]-left[j])*a[i]+right[j]*a[j]+left[i]*a[(i+1)%n];}a=b;}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор driftDiffusion(Вектор density, Вектор reducedEnergy, double diffusion, double dx, double dt, int steps) { return дрейф_диффузия(density, reducedEnergy, diffusion, dx, dt, steps); }

    private static double[] poisson(double[] n,double[] p,double[] doping,double coupling,double dx,double tol){int l=n.length;double[] q=new double[l],e=new double[l],v=new double[l];double sum=0,scale=0;for(int i=0;i<l;i++){if(!(n[i]>=0&&p[i]>=0&&Double.isFinite(n[i])&&Double.isFinite(p[i])&&Double.isFinite(doping[i])))throw new IllegalArgumentException("Носители");q[i]=p[i]-n[i]+doping[i];sum+=q[i];scale+=Math.abs(p[i])+Math.abs(n[i])+Math.abs(doping[i]);}if(!Double.isFinite(sum)||!Double.isFinite(scale)||Math.abs(sum)>tol*Math.max(1,scale))throw new IllegalArgumentException("Периодическое уравнение Пуассона требует нейтральности");double mean=sum/l,k=coupling*dx*dx,acc=0,m=0;for(int i=0;i<l;i++){acc-=k*(q[i]-mean);e[i]=acc;m+=acc/l;}double center=0;for(int i=1;i<l;i++){v[i]=v[i-1]+e[i-1]-m;center+=v[i]/l;}for(int i=0;i<l;i++)v[i]=Физика.конечное(v[i]-center);return v;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица пуассон_дрейф_диффузия(Вектор electrons, Вектор holes, Вектор doping, double diffusionN, double diffusionP, double coupling, double dx, double dt, int steps, double neutralityTolerance) { int l=electrons.size();if(l<2||holes.size()!=l||doping.size()!=l||!(diffusionN>=0&&Double.isFinite(diffusionN)&&diffusionP>=0&&Double.isFinite(diffusionP)&&coupling>=0&&Double.isFinite(coupling)&&dx>0&&Double.isFinite(dx)&&dt>=0&&Double.isFinite(dt)&&neutralityTolerance>=0&&neutralityTolerance<1)||steps<0)throw new IllegalArgumentException("Параметры");double[] n=electrons.data(),p=holes.data(),d=doping.data(),v=null;for(int k=0;k<=steps;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();v=poisson(n,p,d,coupling,dx,neutralityTolerance);if(k==steps)break;Вектор potential=new Вектор(v);n=дрейф_диффузия(new Вектор(n),potential.mul(-1),diffusionN,dx,dt,1).data();p=дрейф_диффузия(new Вектор(p),potential,diffusionP,dx,dt,1).data();}double[] out=new double[Math.multiplyExact(l,3)];for(int i=0;i<l;i++){int o=i*3;out[o]=n[i];out[o+1]=p[i];out[o+2]=v[i];}return new Матрица(l,3,out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица poissonDriftDiffusion(Вектор electrons, Вектор holes, Вектор doping, double diffusionN, double diffusionP, double coupling, double dx, double dt, int steps, double neutralityTolerance) { return пуассон_дрейф_диффузия(electrons, holes, doping, diffusionN, diffusionP, coupling, dx, dt, steps, neutralityTolerance); }
}
