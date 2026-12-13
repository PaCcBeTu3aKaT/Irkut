package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ОрбитальныйПотенциал {

    private ОрбитальныйПотенциал() {}
    private static void local(double[] a,int i,double phi){int j=2*i;double x=a[j],y=a[j+1],c=Math.cos(phi),s=Math.sin(phi);a[j]=c*x-s*y;a[j+1]=s*x+c*y;}
    private static void bond(double[] a,int i,int j,double phase,double theta){int x=2*i,y=2*j;double ar=a[x],ai=a[x+1],br=a[y],bi=a[y+1],c=Math.cos(theta),s=Math.sin(theta),p=Math.cos(phase),q=Math.sin(phase);a[x]=c*ar-s*(p*bi+q*br);a[x+1]=c*ai+s*(p*br-q*bi);a[y]=c*br-s*(p*ai-q*ar);a[y+1]=c*bi+s*(p*ar+q*ai);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция1D(Матрица state, Вектор phase, Вектор potential, double mass, double dx, double dt, int steps) {
        int n=state.rows();if(n<2||state.cols()!=2||phase.size()!=n||potential.size()!=n||steps<0)throw new IllegalArgumentException("Размер");Физика.положительное(mass);Физика.положительное(dx);Физика.конечное(dt);double[] a=state.data();for(double x:a)Физика.конечное(x);for(double x:phase.data())Физика.конечное(x);for(double x:potential.data())Физика.конечное(x);double k=Физика.конечное(Физика.hbar/mass/dx/dx/2*dt);for(int s=0;s<steps;s++){СеткаРасчёта.cancel();for(int i=0;i<n;i++)local(a,i,Физика.конечное(-(2*k+potential.get(i)/Физика.hbar*dt)/2));for(int i=0;i<n;i++)bond(a,i,(i+1)%n,phase.get(i),k/2);for(int i=n-1;i>=0;i--)bond(a,i,(i+1)%n,phase.get(i),k/2);for(int i=0;i<n;i++)local(a,i,Физика.конечное(-(2*k+potential.get(i)/Физика.hbar*dt)/2));}return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve1D(Матрица state, Вектор phase, Вектор potential, double mass, double dx, double dt, int steps) { return эволюция1D(state, phase, potential, mass, dx, dt, steps); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюцияND(Матрица state, Матрица phase, Вектор potential, Вектор sizes, Вектор spacing, double mass, double dt, int steps) { int d=sizes.size(),n=1;if(spacing.size()!=d||steps<0||state.cols()!=2)throw new IllegalArgumentException("Размер");Физика.положительное(mass);Физика.конечное(dt);int[] shape=new int[d],stride=new int[d];double[] k=new double[d];double total=0;for(int j=0;j<d;j++){double x=sizes.get(j);if(!(x>=2&&x<=Integer.MAX_VALUE&&x==Math.rint(x)))throw new IllegalArgumentException("Сетка");shape[j]=(int)x;stride[j]=n;n=Math.multiplyExact(n,shape[j]);double h=Физика.положительное(spacing.get(j));k[j]=Физика.конечное(Физика.hbar/mass/h/h*dt/2);total+=k[j];}if(state.rows()!=n||phase.rows()!=n||phase.cols()!=d||potential.size()!=n)throw new IllegalArgumentException("Размер");double[] a=state.data(),angle=new double[n];for(double x:a)Физика.конечное(x);for(double x:phase.data())Физика.конечное(x);for(int i=0;i<n;i++)angle[i]=Физика.конечное(-total-potential.get(i)/Физика.hbar*dt/2);for(int s=0;s<steps;s++){СеткаРасчёта.cancel();for(int i=0;i<n;i++)local(a,i,angle[i]);for(int j=0;j<d;j++)for(int i=0;i<n;i++){int next=i/stride[j]%shape[j]==shape[j]-1?i-(shape[j]-1)*stride[j]:i+stride[j];bond(a,i,next,phase.get(i,j),k[j]/2);}for(int j=d-1;j>=0;j--)for(int i=n-1;i>=0;i--){int next=i/stride[j]%shape[j]==shape[j]-1?i-(shape[j]-1)*stride[j]:i+stride[j];bond(a,i,next,phase.get(i,j),k[j]/2);}for(int i=0;i<n;i++)local(a,i,angle[i]);}return new Матрица(n,2,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolveND(Матрица state, Матрица phase, Вектор potential, Вектор sizes, Вектор spacing, double mass, double dt, int steps) { return эволюцияND(state, phase, potential, sizes, spacing, mass, dt, steps); }
}
