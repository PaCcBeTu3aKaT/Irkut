package иркут.математика;

import java.util.function.DoubleBinaryOperator;

public final class МногомерноеИнтегрирование {
    private МногомерноеИнтегрирование() {}
    public static double симпсон2D(DoubleBinaryOperator f, double ax, double bx, double ay, double by, int nx, int ny) {
        if (f == null || !Double.isFinite(ax) || !Double.isFinite(bx) || !Double.isFinite(ay) || !Double.isFinite(by) || nx < 2 || ny < 2 || (nx & 1) != 0 || (ny & 1) != 0 || ((long)nx+1)*((long)ny+1)>10_000_000L) throw new IllegalArgumentException("Параметры интегрирования");
        if (ax == bx || ay == by) return 0;
        double hx=(bx-ax)/nx, hy=(by-ay)/ny;
        if (!Double.isFinite(hx) || !Double.isFinite(hy) || hx==0 || hy==0 || ax+hx==ax || ay+hy==ay) throw new IllegalArgumentException("Недопустимый шаг");
        double sum=0, correction=0;
        for(int i=0;i<=nx;i++) for(int j=0;j<=ny;j++) {
            double x=i==nx?bx:ax+i*hx, y=j==ny?by:ay+j*hy;
            double v=f.applyAsDouble(x,y);
            if(!Double.isFinite(v)) throw new ArithmeticException("Неконечная функция");
            int wx=i==0||i==nx?1:(i%2==0?2:4), wy=j==0||j==ny?1:(j%2==0?2:4);
            double term=v*wx*wy-correction, next=sum+term;
            correction=(next-sum)-term; sum=next;
        }
        double result=sum*(hx/3)*(hy/3);
        if(!Double.isFinite(result)) throw new ArithmeticException("Неконечный интеграл");
        return result;
    }
    public static double simpson2D(DoubleBinaryOperator f,double ax,double bx,double ay,double by,int nx,int ny){return симпсон2D(f,ax,bx,ay,by,nx,ny);}
}
