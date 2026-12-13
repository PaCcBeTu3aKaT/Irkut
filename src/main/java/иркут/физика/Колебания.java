package иркут.физика;

public final class Колебания {
    private Колебания(){}
    public static double гармоническое_смещение(double амплитуда,double омега,double фаза,double время){return Физика.неотрицательное(амплитуда)*Math.cos(Физика.неотрицательное(омега)*Физика.конечное(время)+Физика.конечное(фаза));}
    public static double[] осциллятор(double масса,double k,double x,double v,double dt,int шаги){Физика.положительное(масса);Физика.неотрицательное(k);Физика.положительное(dt);Физика.конечное(x);Физика.конечное(v);if(шаги<0)throw new IllegalArgumentException();double w2=k/масса;if(!(dt*Math.sqrt(w2)<2))throw new IllegalArgumentException("Неустойчивый шаг");for(int i=0;i<шаги;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double a=-w2*x;double next=x+dt*v+0.5*dt*dt*a;v+=0.5*dt*(a-w2*next);x=next;}return new double[]{x,v};}

    public static double harmonicDisplacement(double амплитуда, double омега, double фаза, double время){return гармоническое_смещение(амплитуда,омега,фаза,время);}
    public static double[] oscillator(double масса, double k, double x, double v, double dt, int шаги){return осциллятор(масса,k,x,v,dt,шаги);}
}
