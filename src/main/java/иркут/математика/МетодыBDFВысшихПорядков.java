package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МетодыBDFВысшихПорядков {
    private МетодыBDFВысшихПорядков() {}

    private static final double[][] A={{1,-1},{1.5,-2,.5},{11.0/6,-3,1.5,-1.0/3},{25.0/12,-4,3,-4.0/3,.25},{137.0/60,-5,5,-10.0/3,1.25,-.2},{147.0/60,-6,7.5,-20.0/3,3.75,-1.2,1.0/6}};

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, int order, double tol, int maxNewton) { if(order<1||order>6||steps<1||maxNewton<1||!(tol>0&&tol<1)||!Double.isFinite(t0)||!Double.isFinite(t1)||!Double.isFinite(t1-t0))throw new IllegalArgumentException("Параметры BDF");for(double q:initial.data())if(!Double.isFinite(q))throw new IllegalArgumentException("Начальное состояние");if(t0==t1)return initial;double h=(t1-t0)/steps;if(h==0||t0+h==t0)throw new ArithmeticException("Шаг");double[][] history=new double[order][];history[0]=initial.data();Вектор y=initial;for(int k=1;k<=steps;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double t=k==steps?t1:t0+k*h;if(k<order){y=МетодРадау5.adaptive(f,t0+(k-1)*h,t,y,Math.abs(h),tol*.1,tol*.1,10000,maxNewton);}else{double[] rhs=new double[y.size()];for(int j=1;j<=order;j++)for(int i=0;i<rhs.length;i++)rhs[i]-=A[order-1][j]*history[j-1][i];y=new Вектор(МетодыBDF.solve(f,t,h,A[order-1][0],rhs,history[0],tol,maxNewton));}for(int j=order-1;j>0;j--)history[j]=history[j-1];history[0]=y.data();if(k==steps)break;}return y; }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, int order, double tol, int maxNewton) { return решить(f, t0, t1, initial, steps, order, tol, maxNewton); }
}
