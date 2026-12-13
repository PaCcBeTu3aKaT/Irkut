package иркут.математика;

public final class Сигналы {
    private Сигналы(){}
    public static double[] свёртка(double[] a,double[] b){if(a.length==0||b.length==0)throw new IllegalArgumentException("Пустой сигнал");double[] y=new double[Math.addExact(a.length,b.length)-1];for(int i=0;i<a.length;i++)for(int j=0;j<b.length;j++)y[i+j]+=a[i]*b[j];return y;}
    public static double[] окно_ханна(int n){if(n<2)throw new IllegalArgumentException("Длина окна");double[] a=new double[n];for(int i=0;i<n;i++)a[i]=0.5-0.5*Math.cos(2*Math.PI*i/(n-1));return a;}
    public static double[] скользящее_среднее(double[] a,int окно){if(окно<1||окно>a.length)throw new IllegalArgumentException("Размер окна");double[] y=new double[a.length-окно+1];double s=0;for(int i=0;i<a.length;i++){s+=a[i];if(i>=окно)s-=a[i-окно];if(i>=окно-1)y[i-окно+1]=s/окно;}return y;}
    public static double[][] dft(double[] re,double[] im,boolean обратное){if(re.length==0||re.length!=im.length)throw new IllegalArgumentException("Размер сигнала");int n=re.length;double[][] y=new double[2][n];double sign=обратное?1:-1;for(int k=0;k<n;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double r=0,m=0;for(int j=0;j<n;j++){double p=sign*2*Math.PI*((long)k*j%n)/n,c=Math.cos(p),s=Math.sin(p);r+=re[j]*c-im[j]*s;m+=re[j]*s+im[j]*c;}y[0][k]=обратное?r/n:r;y[1][k]=обратное?m/n:m;}return y;}

    public static double[] conv(double[] a, double[] b){return свёртка(a,b);}
    public static double[] hann(int n){return окно_ханна(n);}
    public static double[] movAvg(double[] a, int окно){return скользящее_среднее(a,окно);}
    public static double[][] дискретное_преобразование_фурье(double[] re, double[] im, boolean обратное){return dft(re,im,обратное);}

    public static double[] вейвлет_хаара(double[] сигнал){return haar(сигнал);}
    public static double[] обратный_вейвлет_хаара(double[] коэффициенты){return ihaar(коэффициенты);}
    public static double[] haar(double[] a){
        double[] x=haarInput(a), t=new double[x.length]; double q=1/Math.sqrt(2);
        for(int n=x.length;n>1;n/=2){for(int i=0;i<n/2;i++){double u=x[2*i]*q,v=x[2*i+1]*q;t[i]=u+v;t[i+n/2]=u-v;}System.arraycopy(t,0,x,0,n);}
        return haarResult(x);
    }
    public static double[] ihaar(double[] a){
        double[] x=haarInput(a), t=new double[x.length]; double q=1/Math.sqrt(2);
        for(int n=1;n<x.length;n*=2){for(int i=0;i<n;i++){double u=x[i]*q,v=x[n+i]*q;t[2*i]=u+v;t[2*i+1]=u-v;}System.arraycopy(t,0,x,0,2*n);}
        return haarResult(x);
    }
    private static double[] haarInput(double[] a){if(a.length==0||(a.length&(a.length-1))!=0)throw new IllegalArgumentException("Длина должна быть степенью двух");for(double x:a)if(!Double.isFinite(x))throw new IllegalArgumentException("Неконечный сигнал");return a.clone();}
    private static double[] haarResult(double[] x){for(double v:x)if(!Double.isFinite(v))throw new ArithmeticException("Переполнение сигнала");return x;}
}
