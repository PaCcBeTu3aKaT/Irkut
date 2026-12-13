package иркут.физика;

public final class ГравитационнаяСистема {
    private ГравитационнаяСистема(){}
    private static double[][] copy(double[][] a,int n){if(a.length!=n)throw new IllegalArgumentException("Количество тел");double[][] r=new double[n][3];for(int i=0;i<n;i++){if(a[i].length!=3)throw new IllegalArgumentException("Три координаты");for(int j=0;j<3;j++)r[i][j]=Физика.конечное(a[i][j]);}return r;}
    private static void masses(double[] m){if(m.length==0)throw new IllegalArgumentException("Нет тел");for(double v:m)Физика.положительное(v);}
    private static double distance(double[] a,double[] b,double eps){double d=Math.hypot(Math.hypot(a[0]-b[0],a[1]-b[1]),Math.hypot(a[2]-b[2],eps));if(!(d>0&&Double.isFinite(d)))throw new ArithmeticException("Совпадение тел или неконечное расстояние");return d;}
    private static double[][] acc(double[] m,double[][] p,double eps){int n=m.length;double[][] a=new double[n][3];for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){double d=distance(p[i],p[j],eps);double k=Физика.ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ/d/d;for(int q=0;q<3;q++){double f=k*((p[j][q]-p[i][q])/d);a[i][q]+=f*m[j];a[j][q]-=f*m[i];}}return a;}
    public static double[][] ускорения(double[] массы,double[][] координаты,double смягчение){masses(массы);return acc(массы,copy(координаты,массы.length),Физика.неотрицательное(смягчение));}
    public static double[][][] шаги(double[] массы,double[][] координаты,double[][] скорости,double dt,int шаги,double смягчение){masses(массы);Физика.положительное(dt);Физика.неотрицательное(смягчение);if(шаги<0)throw new IllegalArgumentException("Число шагов");int n=массы.length;double[][] p=copy(координаты,n),v=copy(скорости,n),a=acc(массы,p,смягчение);for(int k=0;k<шаги;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++)for(int j=0;j<3;j++){v[i][j]+=0.5*dt*a[i][j];p[i][j]+=dt*v[i][j];}a=acc(массы,p,смягчение);for(int i=0;i<n;i++)for(int j=0;j<3;j++)v[i][j]+=0.5*dt*a[i][j];}return new double[][][]{copy(p,n),copy(v,n)};}
    public static double энергия(double[] массы,double[][] координаты,double[][] скорости,double смягчение){masses(массы);Физика.неотрицательное(смягчение);int n=массы.length;double[][] p=copy(координаты,n),v=copy(скорости,n);double e=0;for(int i=0;i<n;i++){for(int k=0;k<3;k++)e+=0.5*массы[i]*v[i][k]*v[i][k];for(int j=i+1;j<n;j++)e-=Физика.ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ*массы[i]*(массы[j]/distance(p[i],p[j],смягчение));}return Физика.конечное(e);}

    public static double[][] accelerations(double[] массы, double[][] координаты, double смягчение){return ускорения(массы,координаты,смягчение);}
    public static double[][][] steps(double[] массы, double[][] координаты, double[][] скорости, double dt, int шаги, double смягчение){return шаги(массы,координаты,скорости,dt,шаги,смягчение);}
    public static double energy(double[] массы, double[][] координаты, double[][] скорости, double смягчение){return энергия(массы,координаты,скорости,смягчение);}
}
