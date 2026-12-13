package иркут.математика;

import java.util.Random;
import java.util.function.BiFunction;

public final class СтохастическиеОДУ {
    private СтохастическиеОДУ() {}

    public static double[] эйлер_маруяма(BiFunction<Double,double[],double[]> drift,
            BiFunction<Double,double[],double[][]> diffusion, double t0, double t1,
            double[] initial, int steps, int noiseDimension, long seed) {
        if (drift==null||diffusion==null||initial==null||initial.length==0||steps<=0||noiseDimension<=0||!Double.isFinite(t0)||!Double.isFinite(t1)||t1<t0)
            throw new IllegalArgumentException("Параметры СДУ");
        double[] y=initial.clone();
        for(double x:y) finite(x);
        if(t1==t0)return y;
        double dt=(t1-t0)/steps;
        if(!(dt>0&&Double.isFinite(dt)&&t0+dt>t0))throw new IllegalArgumentException("Шаг СДУ");
        Random rng=new Random(seed);
        double[] noise=new double[noiseDimension];
        double root=Math.sqrt(dt);
        for(int s=0;s<steps;s++) {
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            double t=t0+s*dt;
            double[] a=drift.apply(t,y.clone());
            double[][] b=diffusion.apply(t,y.clone());
            if(a==null||b==null||a.length!=y.length||b.length!=y.length)throw new IllegalArgumentException("Размер коэффициентов СДУ");
            for(int j=0;j<noiseDimension;j++)noise[j]=root*rng.nextGaussian();
            for(int i=0;i<y.length;i++) {
                if(b[i]==null||b[i].length!=noiseDimension)throw new IllegalArgumentException("Размер матрицы диффузии");
                double d=finite(a[i])*dt;
                for(int j=0;j<noiseDimension;j++)d=Math.fma(finite(b[i][j]),noise[j],d);
                y[i]=finite(y[i]+d);
            }
        }
        return y;
    }
    public static double[] eulerMaruyama(BiFunction<Double,double[],double[]> drift,BiFunction<Double,double[],double[][]> diffusion,double t0,double t1,double[] initial,int steps,int noiseDimension,long seed){return эйлер_маруяма(drift,diffusion,t0,t1,initial,steps,noiseDimension,seed);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор аддитивный_шум(ВекторноеПоле drift,Матрица diffusion,double t0,double t1,Вектор initial,int steps,long seed){
        if(drift==null||diffusion==null||initial==null||diffusion.строки()!=initial.размер())throw new IllegalArgumentException("Размер матрицы диффузии");
        int n=diffusion.строки(),m=diffusion.столбцы();double[][] b=new double[n][m];
        for(int i=0;i<n;i++)for(int j=0;j<m;j++)b[i][j]=diffusion.получить(i,j);
        return new Вектор(эйлер_маруяма((t,y)->drift.вычислить(t,new Вектор(y)).данные(),(t,y)->b,t0,t1,initial.данные(),steps,m,seed));
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор additiveNoise(ВекторноеПоле drift,Матрица diffusion,double t0,double t1,Вектор initial,int steps,long seed){return аддитивный_шум(drift,diffusion,t0,t1,initial,steps,seed);}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное значение СДУ");return x;}
}
