package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class СпиновыеЦепочки {
    private СпиновыеЦепочки() {}

    private static int spinCount(int spins){if(spins<1||spins>29)throw new IllegalArgumentException("Пространство спинов");return 1<<spins;}
    private static void bond(double[] a,int i,int j,double angle){int bi=1<<i,bj=1<<j;double c=Math.cos(angle),s=Math.sin(angle);for(int k=0;k<a.length/2;k++)if((k&bi)!=0&&(k&bj)==0){int l=k^bi^bj;double x=a[2*k],y=a[2*k+1],u=a[2*l],v=a[2*l+1];a[2*k]=c*x+s*v;a[2*k+1]=c*y-s*u;a[2*l]=c*u+s*y;a[2*l+1]=c*v-s*x;}}
    private static double diag(int k,int spins,boolean periodic,double exchange,Вектор fields){double e=0;for(int i=0;i<spins;i++){double z=(k&(1<<i))==0?.5:-.5;e+=fields.get(i)*z;if(i<spins-1||periodic){int j=(i+1)%spins;double w=(k&(1<<j))==0?.5:-.5;e+=exchange*z*w;}}return e;}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица гейзенберг(Матрица initial, Вектор fields, double exchange, boolean periodic, double dt, int steps) {
        int spins=fields.size(),n=spinCount(spins);if(initial.rows()!=n||initial.cols()!=2||periodic&&spins<3||steps<0||!Double.isFinite(dt)||!Double.isFinite(exchange))throw new IllegalArgumentException();for(double q:fields.data())Физика.конечное(q);double[] a=initial.data(),ph=new double[n];for(double q:a)Физика.конечное(q);for(int i=0;i<n;i++)ph[i]=Физика.конечное(diag(i,spins,periodic,exchange,fields)*dt/2);int bonds=periodic?spins:spins-1;for(int t=0;t<steps;t++){СеткаРасчёта.cancel();for(int rep=0;rep<2;rep++){for(int k=0;k<n;k++){double c=Math.cos(ph[k]),s=Math.sin(ph[k]),r=a[2*k],v=a[2*k+1];a[2*k]=c*r+s*v;a[2*k+1]=c*v-s*r;}if(rep==0){for(int i=0;i<bonds;i++)bond(a,i,(i+1)%spins,exchange*dt/4);for(int i=bonds-1;i>=0;i--)bond(a,i,(i+1)%spins,exchange*dt/4);}}}return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица heisenberg(Матрица initial, Вектор fields, double exchange, boolean periodic, double dt, int steps) { return гейзенберг(initial, fields, exchange, periodic, dt, steps); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор намагниченность(Матрица state, int spins) {
        int n=spinCount(spins);if(state.rows()!=n||state.cols()!=2)throw new IllegalArgumentException();double[] out=new double[spins];double norm=0;for(int k=0;k<n;k++){double r=state.get(k,0),i=state.get(k,1),p=r*r+i*i;norm+=p;for(int j=0;j<spins;j++)out[j]+=((k&(1<<j))==0?.5:-.5)*p;}Физика.положительное(norm);for(int j=0;j<spins;j++)out[j]/=norm;return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор magnetization(Матрица state, int spins) { return намагниченность(state, spins); }
}
