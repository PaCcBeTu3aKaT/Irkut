package иркут.физика;

public final class Теплоперенос {
    private Теплоперенос(){}
    public static double[] одномерный(double[] начальное,double alpha,double dx,double dt,int шаги,double левая,double правая){
        if(начальное.length<3||шаги<0)throw new IllegalArgumentException("Сетка или количество шагов");
        double r=Физика.неотрицательное(alpha)*Физика.положительное(dt)/Math.pow(Физика.положительное(dx),2);
        if(!(r<=0.5))throw new IllegalArgumentException("Неустойчивый шаг: alpha*dt/dx² должен быть <= 0.5");
        double[] a=начальное.clone(),b=new double[a.length];for(double x:a)Физика.конечное(x);a[0]=Физика.конечное(левая);a[a.length-1]=Физика.конечное(правая);
        b[0]=левая;b[b.length-1]=правая;
        for(int t=0;t<шаги;t++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=1;i<a.length-1;i++)b[i]=(1-2*r)*a[i]+r*a[i-1]+r*a[i+1];double[] tmp=a;a=b;b=tmp;}
        return a;
    }
    public static double[][] двумерный(double[][] начальное,double alpha,double dx,double dy,double dt,int шаги){
        int n=начальное.length;if(n<3||начальное[0].length<3||шаги<0)throw new IllegalArgumentException("Сетка");int m=начальное[0].length;
        double rx=Физика.неотрицательное(alpha)*Физика.положительное(dt)/Math.pow(Физика.положительное(dx),2),ry=alpha*dt/Math.pow(Физика.положительное(dy),2);
        if(!(rx+ry<=0.5))throw new IllegalArgumentException("Условие устойчивости rx+ry <= 0.5");
        double[][] a=new double[n][m],b=new double[n][m];for(int i=0;i<n;i++){if(начальное[i].length!=m)throw new IllegalArgumentException("Неровная сетка");for(int j=0;j<m;j++)a[i][j]=b[i][j]=Физика.конечное(начальное[i][j]);}
        for(int t=0;t<шаги;t++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=1;i<n-1;i++)for(int j=1;j<m-1;j++)b[i][j]=(1-2*rx-2*ry)*a[i][j]+rx*(a[i][j-1]+a[i][j+1])+ry*(a[i-1][j]+a[i+1][j]);double[][] tmp=a;a=b;b=tmp;}
        return a;
    }

    public static double[] solve1D(double[] начальное, double alpha, double dx, double dt, int шаги, double левая, double правая){return одномерный(начальное,alpha,dx,dt,шаги,левая,правая);}
    public static double[][] solve2D(double[][] начальное, double alpha, double dx, double dy, double dt, int шаги){return двумерный(начальное,alpha,dx,dy,dt,шаги);}
}
