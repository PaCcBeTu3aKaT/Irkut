package иркут.физика;

public final class ПереносВещества {
    private ПереносВещества() {}
    public static double[] адвекция_диффузия(double[] начальные,double скорость,double диффузия,double dx,double dt,int steps){
        int n=начальные.length;
        if(n<3||n>1_000_000||steps<0||(long)n*steps>100_000_000L)throw new IllegalArgumentException("Размер сетки или число шагов");
        Физика.конечное(скорость);Физика.неотрицательное(диффузия);Физика.положительное(dx);Физика.положительное(dt);
        double c=скорость*dt/dx, d=диффузия*dt/dx/dx;
        if(!Double.isFinite(c)||!Double.isFinite(d)||Math.abs(c)+2*d>1)throw new IllegalArgumentException("Нарушено условие устойчивости |C|+2D <= 1");
        double left=d+Math.max(c,0), right=d+Math.max(-c,0), center=1-Math.abs(c)-2*d;
        double[] u=начальные.clone(), v=new double[n];
        for(double x:u)Физика.конечное(x);
        for(int k=0;k<steps;k++){
            for(int i=0;i<n;i++){
                v[i]=left*u[i==0?n-1:i-1]+center*u[i]+right*u[i==n-1?0:i+1];
                if(!Double.isFinite(v[i]))throw new ArithmeticException("Неконечное решение");
            }
            double[] swap=u;u=v;v=swap;
        }
        return u;
    }
    public static double[] advectionDiffusion(double[] initial,double velocity,double diffusivity,double dx,double dt,int steps){return адвекция_диффузия(initial,velocity,diffusivity,dx,dt,steps);}
}
