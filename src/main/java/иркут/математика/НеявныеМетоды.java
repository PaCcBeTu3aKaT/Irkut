package иркут.математика;

import java.util.function.DoubleUnaryOperator;

public final class НеявныеМетоды {
    private НеявныеМетоды() {}
    public static double эйлер(DoubleUnaryOperator f,DoubleUnaryOperator df,double y,double dt,int steps,double tol,int maxNewton){
        if(f==null||df==null||!Double.isFinite(y)||!(dt>0&&Double.isFinite(dt))||steps<0||maxNewton<1||!(tol>0&&Double.isFinite(tol))||(long)steps*maxNewton>10_000_000L) throw new IllegalArgumentException("Параметры неявного метода");
        for(int i=0;i<steps;i++){
            double x=y;
            boolean converged=false;
            for(int j=0;j<=maxNewton;j++){
                double r=x-y-dt*f.applyAsDouble(x);
                if(!Double.isFinite(r)) throw new ArithmeticException("Неконечная невязка");
                if(Math.abs(r)<=tol){converged=true;break;}
                if(j==maxNewton)break;
                double d=1-dt*df.applyAsDouble(x);
                if(d==0||!Double.isFinite(d))throw new ArithmeticException("Вырожденная производная");
                double next=x-r/d;
                if(!Double.isFinite(next)||next==x)throw new ArithmeticException("Предел точности");
                x=next;
            }
            if(!converged)throw new ArithmeticException("Метод Ньютона не сошёлся");
            y=x;
        }
        return y;
    }
    public static double backwardEuler(DoubleUnaryOperator f,DoubleUnaryOperator df,double y,double dt,int steps,double tol,int maxNewton){return эйлер(f,df,y,dt,steps,tol,maxNewton);}
    public static double[] линейный_эйлер(double[][] a,double[] y,double dt,int steps){
        int n=y.length;
        if(n<1||n>256||a.length!=n||!(dt>0&&Double.isFinite(dt))||steps<0||(long)n*n*n*steps>100_000_000L)throw new IllegalArgumentException("Параметры линейной системы");
        double[][] m=new double[n][n];
        for(int i=0;i<n;i++){
            if(a[i].length!=n||!Double.isFinite(y[i]))throw new IllegalArgumentException("Размер или начальные данные");
            for(int j=0;j<n;j++){m[i][j]=(i==j?1:0)-dt*a[i][j];if(!Double.isFinite(m[i][j]))throw new IllegalArgumentException("Неконечный коэффициент");}
        }
        double[] x=y.clone();
        for(int i=0;i<steps;i++)x=СистемыУравнений.gauss(m,x);
        return x;
    }
    public static double[] linearBackwardEuler(double[][] a,double[] y,double dt,int steps){return линейный_эйлер(a,y,dt,steps);}
}
