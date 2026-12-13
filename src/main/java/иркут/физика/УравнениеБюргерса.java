package иркут.физика;

public final class УравнениеБюргерса {
    private УравнениеБюргерса() {}
    private static double flux(double l,double r){return (l*l+r*r)/4-Math.max(Math.abs(l),Math.abs(r))*(r-l)/2;}
    public static double[] вязкое(double[] initial,double viscosity,double dx,double dt,int steps){
        Физика.неотрицательное(viscosity);Физика.положительное(dx);Физика.положительное(dt);
        if(initial==null||initial.length<3||initial.length>1_000_000||steps<0||(long)initial.length*steps>100_000_000L)throw new IllegalArgumentException("Размер сетки или число шагов");
        double[] u=initial.clone(),v=new double[u.length];double adv=dt/dx,diff=viscosity/dx*adv;
        if(!Double.isFinite(adv)||!Double.isFinite(diff)||adv==0)throw new IllegalArgumentException("Шаг сетки");
        for(double x:u)Физика.конечное(x);
        for(int k=0;k<steps;k++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double max=0;for(double x:u)max=Math.max(max,Math.abs(x));if(max*adv+2*diff>1)throw new IllegalArgumentException("Нарушено условие CFL");
            for(int i=0;i<u.length;i++){double l=u[i==0?u.length-1:i-1],m=u[i],r=u[i+1==u.length?0:i+1];v[i]=m-adv*(flux(m,r)-flux(l,m))+diff*(l-2*m+r);if(!Double.isFinite(v[i]))throw new ArithmeticException("Неконечное состояние");}
            double[] swap=u;u=v;v=swap;
        }
        return u;
    }
    public static double[] viscous(double[] initial,double viscosity,double dx,double dt,int steps){return вязкое(initial,viscosity,dx,dt,steps);}
}
