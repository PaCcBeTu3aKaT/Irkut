package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class УравнениеПаули {
    private УравнениеПаули() {}
    private static void localFlat(double[] state,int n,Матрица omega,double h){double[] sp=new double[4],om=new double[3];for(int i=0;i<n;i++){int o=i*4;System.arraycopy(state,o,sp,0,4);om[0]=omega.get(i,0);om[1]=omega.get(i,1);om[2]=omega.get(i,2);Вектор out=КвантовыйСпин.evolve(new Вектор(sp),new Вектор(om),h);System.arraycopy(out.data(),0,state,o,4);}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Вектор potential, Матрица omega, double mass, double dx, double dt, int steps) {
        int n=initial.rows();if(initial.cols()!=4||potential.size()!=n||omega.rows()!=n||omega.cols()!=3||steps<0)throw new IllegalArgumentException("Размер спинорной сетки");Физика.положительное(mass);Физика.положительное(dx);Физика.конечное(dt);double[] state=initial.data();for(double q:state)Физика.конечное(q);for(double q:omega.data())Физика.конечное(q);double[] v=potential.data();for(double q:v)Физика.конечное(q);double[] a=new double[Math.multiplyExact(n,2)];for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();localFlat(state,n,omega,dt/2);for(int component=0;component<2;component++){for(int i=0;i<n;i++){a[i*2]=state[i*4+2*component];a[i*2+1]=state[i*4+2*component+1];}Матрица b=КвантоваяДинамика3D.solve(new Матрица(n,2,a),v,new int[]{n},new double[]{dx},mass,dt,1);for(int i=0;i<n;i++){state[i*4+2*component]=b.get(i,0);state[i*4+2*component+1]=b.get(i,1);}}localFlat(state,n,omega,dt/2);}return new Матрица(n,4,state);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Вектор potential, Матрица omega, double mass, double dx, double dt, int steps) { return эволюция(initial, potential, omega, mass, dx, dt, steps); }
    public static double норма(Матрица state, double dx) {
        if(state.cols()!=4)throw new IllegalArgumentException("Спинор");Физика.положительное(dx);double s=0;for(double v:state.data())s=Math.hypot(s,Физика.конечное(v)*Math.sqrt(dx));return Физика.конечное(s*s);
    }
    public static double norm(Матрица state, double dx) { return норма(state, dx); }


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюцияND(Матрица initial,Вектор potential,Матрица omega,Вектор sizes,Вектор spacing,double mass,double dt,int steps){int d=sizes.size(),n=1;if(spacing.size()!=d||d<1||d>3||initial.cols()!=4||steps<0)throw new IllegalArgumentException("Размер сетки");int[] shape=new int[d],stride=new int[d];for(int a=0;a<d;a++){double k=sizes.get(a);if(!(k>=1&&k<=Integer.MAX_VALUE&&k==Math.rint(k)))throw new IllegalArgumentException("Сетка");stride[a]=n;shape[a]=(int)k;n=Math.multiplyExact(n,shape[a]);Физика.положительное(spacing.get(a));}if(initial.rows()!=n||potential.size()!=n||omega.rows()!=n||omega.cols()!=3)throw new IllegalArgumentException("Размер");Физика.положительное(mass);Физика.конечное(dt);double[] state=initial.data();for(double q:state)Физика.конечное(q);for(double q:omega.data())Физика.конечное(q);double[] v=potential.data();for(double q:v)Физика.конечное(q);double[] re=new double[n],im=new double[n];for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();localFlat(state,n,omega,dt/2);for(int c=0;c<2;c++){for(int i=0;i<n;i++){re[i]=state[i*4+2*c];im[i]=state[i*4+2*c+1];}КвантоваяДинамика3D.phase(re,im,v,dt/2);for(int a=0;a<d;a++)КвантоваяДинамика3D.axis(re,im,shape,stride,a,mass,spacing.get(a),dt);КвантоваяДинамика3D.phase(re,im,v,dt/2);for(int i=0;i<n;i++){state[i*4+2*c]=re[i];state[i*4+2*c+1]=im[i];}}localFlat(state,n,omega,dt/2);}return new Матрица(n,4,state);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolveND(Матрица initial,Вектор potential,Матрица omega,Вектор sizes,Вектор spacing,double mass,double dt,int steps){return эволюцияND(initial,potential,omega,sizes,spacing,mass,dt,steps);}

}
