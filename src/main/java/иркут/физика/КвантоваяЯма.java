package иркут.физика;

public final class КвантоваяЯма {
    private КвантоваяЯма(){}
    public static double бесконечная_яма(double масса,double ширина,int n){if(n<1)throw new IllegalArgumentException("Квантовое число");double p=n*Math.PI*Физика.ПРИВЕДЁННАЯ_ПОСТОЯННАЯ_ПЛАНКА/Физика.положительное(ширина);return 0.5*p*(p/Физика.положительное(масса));}
    public static double[] уровни(double масса,double dx,double[] потенциал,int количество,double точность){
        int n=потенциал.length;if(n<1||количество<1||количество>n||!(точность>0&&Double.isFinite(точность)))throw new IllegalArgumentException("Параметры сетки");double p=Физика.ПРИВЕДЁННАЯ_ПОСТОЯННАЯ_ПЛАНКА/Физика.положительное(dx),t=0.5*p*(p/Физика.положительное(масса));if(!(t>0&&Double.isFinite(t)))throw new ArithmeticException("Масштаб гамильтониана");
        double scale=t;for(double v:потенциал)scale=Math.max(scale,Math.abs(Физика.конечное(v)));double q=t/scale;double[] d=new double[n];double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;for(int i=0;i<n;i++){d[i]=потенциал[i]/scale+2*q;lo=Math.min(lo,d[i]-2*q);hi=Math.max(hi,d[i]+2*q);}lo=Math.nextDown(lo);hi=Math.nextUp(hi);double eps=точность/scale;if(!(eps>0&&Double.isFinite(eps)))throw new ArithmeticException("Масштаб точности энергии");double[] result=new double[количество];for(int k=0;k<количество;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double a=lo,b=hi;for(int j=0;j<1100;j++){double m=a/2+b/2;if(b-a<=2*eps){result[k]=m*scale;break;}if(m==a||m==b)throw new ArithmeticException("Предел точности энергии");if(count(d,q,m)<=k)a=m;else b=m;if(j==1099)throw new ArithmeticException("Лимит поиска спектра");}}return result;
    }
    private static int count(double[] d,double off,double x){double floor=Math.max(Double.MIN_NORMAL,off*off*Double.MIN_NORMAL),p=d[0]-x;int count=0;if(Math.abs(p)<floor)p=-floor;if(p<0)count++;for(int i=1;i<d.length;i++){p=d[i]-x-(off/p)*off;if(Math.abs(p)<floor)p=-floor;if(p<0)count++;}return count;}

    public static double infiniteWell(double масса, double ширина, int n){return бесконечная_яма(масса,ширина,n);}
    public static double[] levels(double масса, double dx, double[] потенциал, int количество, double точность){return уровни(масса,dx,потенциал,количество,точность);}
}
