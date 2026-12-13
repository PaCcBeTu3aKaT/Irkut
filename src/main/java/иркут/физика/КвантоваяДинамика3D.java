package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class КвантоваяДинамика3D {
    private КвантоваяДинамика3D() {}
    private static double phaseAngle(double v,double dt){if(dt==0||v==0)return 0;double q=v/Физика.hbar,a=-q*dt;if(!Double.isFinite(a)||a==0||Math.abs(q)<Double.MIN_NORMAL)a=new java.math.BigDecimal(v).multiply(new java.math.BigDecimal(dt)).negate().divide(new java.math.BigDecimal(Физика.hbar),java.math.MathContext.DECIMAL128).doubleValue();return Физика.конечное(a);}
    static void phase(double[] re,double[] im,double[] v,double dt){for(int i=0;i<re.length;i++){double a=phaseAngle(v[i],dt),c=Math.cos(a),s=Math.sin(a),r=re[i],q=im[i];re[i]=r*c-q*s;im[i]=r*s+q*c;}}
    static void axis(double[] re,double[] im,int[] shape,int[] stride,int axis,double mass,double spacing,double dt){int n=shape[axis],step=stride[axis];double k=Физика.конечное(Физика.hbar/mass/spacing/spacing*dt/4);double[] cr=new double[n],ci=new double[n],ir=new double[n],ii=new double[n],rr=new double[n],ri=new double[n];
        for(int j=0;j<n;j++){double a=1,b=2*k;if(j>0){a-=k*ci[j-1];b+=k*cr[j-1];}double scale=Math.max(Math.abs(a),Math.abs(b)),as=a/scale,bs=b/scale,den=as*as+bs*bs;ir[j]=as/den/scale;ii[j]=-bs/den/scale;cr[j]=k*ii[j];ci[j]=-k*ir[j];}
        for(int start=0;start<re.length;start++){if(start/step%n!=0)continue;for(int j=0;j<n;j++){int i=start+j*step;double r=re[i]+2*k*im[i],q=im[i]-2*k*re[i];if(j>0){r-=k*im[i-step]+k*ri[j-1];q+=k*re[i-step]+k*rr[j-1];}if(j+1<n){r-=k*im[i+step];q+=k*re[i+step];}rr[j]=r*ir[j]-q*ii[j];ri[j]=r*ii[j]+q*ir[j];}
            for(int j=n-1;j>=0;j--){int i=start+j*step;double r=rr[j],q=ri[j];if(j+1<n){r-=cr[j]*re[i+step]-ci[j]*im[i+step];q-=cr[j]*im[i+step]+ci[j]*re[i+step];}re[i]=Физика.конечное(r);im[i]=Физика.конечное(q);}}
    }
    static Матрица solve(Матрица initial,double[] v,int[] shape,double[] spacing,double mass,double dt,int steps){return solveTime(initial,v,null,shape,spacing,mass,0,dt,steps);}
    static Матрица solveTime(Матрица initial,double[] v,java.util.function.DoubleFunction<Вектор> potential,int[] shape,double[] spacing,double mass,double t0,double dt,int steps){int n=1;int[] stride=new int[shape.length];for(int i=0;i<shape.length;i++){if(shape[i]<1)throw new IllegalArgumentException("Размер сетки");stride[i]=n;n=Math.multiplyExact(n,shape[i]);Физика.положительное(spacing[i]);}if(initial.rows()!=n||initial.cols()!=2||(v!=null&&v.length!=n)||steps<0)throw new IllegalArgumentException("Размер сетки");Физика.положительное(mass);Физика.конечное(dt);Физика.конечное(t0);if(potential!=null)Физика.конечное(t0+dt*steps);double[] r=new double[n],q=new double[n];for(int i=0;i<n;i++){r[i]=Физика.конечное(initial.get(i,0));q[i]=Физика.конечное(initial.get(i,1));if(v!=null)Физика.конечное(v[i]);}for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(potential!=null){v=potential.apply(t0+(s+.5)*dt).data();if(v.length!=n)throw new IllegalArgumentException("Размер потенциала");for(double value:v)Физика.конечное(value);}phase(r,q,v,dt/2);for(int a=0;a<shape.length;a++)axis(r,q,shape,stride,a,mass,spacing[a],dt);phase(r,q,v,dt/2);}double[] out=new double[n*2];for(int i=0;i<n;i++){out[i*2]=Физика.конечное(r[i]);out[i*2+1]=Физика.конечное(q[i]);}return new Матрица(n,2,out);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Вектор potential, int nx, int ny, int nz, double mass, double dx, double dy, double dz, double dt, int steps) {
        return solve(initial,potential.data(),new int[]{nx,ny,nz},new double[]{dx,dy,dz},mass,dt,steps);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Вектор potential, int nx, int ny, int nz, double mass, double dx, double dy, double dz, double dt, int steps) { return эволюция(initial, potential, nx, ny, nz, mass, dx, dy, dz, dt, steps); }
    public static double норма(Матрица state, double dx, double dy, double dz) {
        if(state.cols()!=2)throw new IllegalArgumentException("Две компоненты волновой функции");double sx=Math.sqrt(Физика.положительное(dx)),sy=Math.sqrt(Физика.положительное(dy)),sz=Math.sqrt(Физика.положительное(dz)),sum=0;for(double x:state.data())sum=Math.hypot(sum,КвантоваяДинамика2D.weighted(Физика.конечное(x),sx,sy,sz));return Физика.конечное(sum*sum);
    }
    public static double norm(Матрица state, double dx, double dy, double dz) { return норма(state, dx, dy, dz); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция_во_времени(Матрица initial,java.util.function.DoubleFunction<Вектор> potential,int nx,int ny,int nz,double mass,double dx,double dy,double dz,double t0,double dt,int steps){Objects.requireNonNull(potential);return solveTime(initial,null,potential,new int[]{nx,ny,nz},new double[]{dx,dy,dz},mass,t0,dt,steps);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolveTime(Матрица initial,java.util.function.DoubleFunction<Вектор> potential,int nx,int ny,int nz,double mass,double dx,double dy,double dz,double t0,double dt,int steps){return эволюция_во_времени(initial,potential,nx,ny,nz,mass,dx,dy,dz,t0,dt,steps);}

}
