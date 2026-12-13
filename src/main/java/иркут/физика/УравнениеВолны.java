package иркут.физика;

public final class УравнениеВолны {
    private УравнениеВолны(){}
    public static double[] одномерное(double[] положение,double[] скорость,double c,double dx,double dt,int шаги){
        int n=положение.length;if(n<3||скорость.length!=n||шаги<0)throw new IllegalArgumentException("Сетка");double r=Физика.неотрицательное(c)*Физика.положительное(dt)/Физика.положительное(dx);if(!(r<=1))throw new IllegalArgumentException("Условие CFL: c*dt/dx <= 1");
        double[] prev=положение.clone(),now=new double[n],next=new double[n];for(int i=0;i<n;i++){Физика.конечное(prev[i]);Физика.конечное(скорость[i]);}if(prev[0]!=0||prev[n-1]!=0||скорость[0]!=0||скорость[n-1]!=0)throw new IllegalArgumentException("Закреплённые нулевые границы");if(шаги==0)return prev;double q=r*r;
        for(int i=1;i<n-1;i++)now[i]=prev[i]+dt*скорость[i]+0.5*q*(prev[i-1]-2*prev[i]+prev[i+1]);
        for(int t=1;t<шаги;t++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=1;i<n-1;i++)next[i]=2*now[i]-prev[i]+q*(now[i-1]-2*now[i]+now[i+1]);double[] a=prev;prev=now;now=next;next=a;}
        for(double v:now)Физика.конечное(v);return now;
    }

    public static double[] solve1D(double[] положение, double[] скорость, double c, double dx, double dt, int шаги){return одномерное(положение,скорость,c,dx,dt,шаги);}
}
