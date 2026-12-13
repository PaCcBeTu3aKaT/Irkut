package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class РеакцияДиффузия {
    private РеакцияДиффузия() {}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Вектор sizes, Вектор spacing, Вектор diffusion, ВекторноеПоле reaction, double dt, int steps) {
        int n=initial.rows(),d=sizes.size(),m=initial.cols();if(spacing.size()!=d||diffusion.size()!=m||!(dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException();int[] shape=СеткаРасчёта.shape(sizes,n),stride=СеткаРасчёта.stride(shape);double factor=0,maxD=0;for(double h:spacing.data()){Физика.положительное(h);factor+=1/h/h;}for(double a:diffusion.data()){if(!(a>=0&&Double.isFinite(a)))throw new IllegalArgumentException();maxD=Math.max(maxD,a);}if(!(dt*2*maxD*factor<=1))throw new IllegalArgumentException("CFL диффузии");double[] a=initial.data();for(double q:a)Физика.конечное(q);if(steps>0){double[] b=new double[a.length],row=new double[m];for(int t=0;t<steps;t++){СеткаРасчёта.cancel();for(int i=0;i<n;i++){int o=i*m;System.arraycopy(a,o,row,0,m);Вектор r=reaction.evaluate(t*dt,new Вектор(row));if(r.size()!=m)throw new IllegalArgumentException("Размер реакции");for(int k=0;k<m;k++){double lap=0;for(int j=0;j<d;j++){int x=СеткаРасчёта.neighbor(i,j,1,shape,stride)*m,y=СеткаРасчёта.neighbor(i,j,-1,shape,stride)*m;double hj=spacing.get(j);lap+=(a[x+k]-2*a[o+k]+a[y+k])/hj/hj;}b[o+k]=Физика.конечное(a[o+k]+dt*(diffusion.get(k)*lap+r.get(k)));}}double[] sw=a;a=b;b=sw;}}return new Матрица(n,m,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Вектор sizes, Вектор spacing, Вектор diffusion, ВекторноеПоле reaction, double dt, int steps) { return эволюция(initial, sizes, spacing, diffusion, reaction, dt, steps); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица грей_скотт(Матрица initial, Вектор sizes, Вектор spacing, double diffusionU, double diffusionV, double feed, double kill, double dt, int steps) {
        if(initial.cols()!=2||!(feed>=0&&Double.isFinite(feed)&&kill>=0&&Double.isFinite(kill)))throw new IllegalArgumentException();return эволюция(initial,sizes,spacing,new Вектор(new double[]{diffusionU,diffusionV}),(t,x)->{double u=x.get(0),v=x.get(1),r=u*v*v;return new Вектор(new double[]{-r+feed*(1-u),r-(feed+kill)*v});},dt,steps);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица grayScott(Матрица initial, Вектор sizes, Вектор spacing, double diffusionU, double diffusionV, double feed, double kill, double dt, int steps) { return грей_скотт(initial, sizes, spacing, diffusionU, diffusionV, feed, kill, dt, steps); }
}
