package иркут.математика;

import java.util.function.DoubleUnaryOperator;

public final class СистемыУравнений {
    private СистемыУравнений(){}
    public static double[] трёхдиагональная(double[] нижняя,double[] диагональ,double[] верхняя,double[] b){
        int n=диагональ.length;if(n<1||нижняя.length!=n-1||верхняя.length!=n-1||b.length!=n)throw new IllegalArgumentException("Размер системы");double[] d=диагональ.clone(),x=b.clone();
        for(double[] v:new double[][]{нижняя,диагональ,верхняя,b})for(double k:v)if(!Double.isFinite(k))throw new IllegalArgumentException("Неконечный коэффициент");
        for(int i=1;i<n;i++){pivot(d[i-1]);double k=нижняя[i-1]/d[i-1];d[i]-=k*верхняя[i-1];x[i]-=k*x[i-1];}pivot(d[n-1]);x[n-1]/=d[n-1];for(int i=n-2;i>=0;i--){pivot(d[i]);x[i]=(x[i]-верхняя[i]*x[i+1])/d[i];}for(double z:x)if(!Double.isFinite(z))throw new ArithmeticException("Неконечное решение");return x;
    }
    private static void pivot(double x){if(x==0||!Double.isFinite(x))throw new ArithmeticException("Нулевой или неконечный ведущий элемент; метод без перестановок");}
    public static double ньютон(DoubleUnaryOperator f,DoubleUnaryOperator df,double x,double точность,int лимит){if(!Double.isFinite(x)||!(точность>0&&Double.isFinite(точность))||лимит<1)throw new IllegalArgumentException("Параметры");for(int i=0;i<лимит;i++){double y=f.applyAsDouble(x);if(!Double.isFinite(y))throw new ArithmeticException("Неконечная функция");if(Math.abs(y)<=точность)return x;double d=df.applyAsDouble(x);if(d==0||!Double.isFinite(d))throw new ArithmeticException("Нулевая или неконечная производная");double next=x-y/d;if(!Double.isFinite(next)||next==x)throw new ArithmeticException("Предел точности");x=next;}double y=f.applyAsDouble(x);if(Double.isFinite(y)&&Math.abs(y)<=точность)return x;throw new ArithmeticException("Не достигнута невязка");}

    public static double[] tridiag(double[] нижняя, double[] диагональ, double[] верхняя, double[] b){return трёхдиагональная(нижняя,диагональ,верхняя,b);}
    public static double newton(java.util.function.DoubleUnaryOperator f, java.util.function.DoubleUnaryOperator df, double x, double точность, int лимит){return ньютон(f,df,x,точность,лимит);}

    public static double[] гаусс(double[][] a,double[] b){return gauss(a,b);}
    public static double[] gauss(double[][] a,double[] b){
        int n=b.length;if(n==0||a.length!=n)throw new IllegalArgumentException("Размер системы");double[][] m=new double[n][];double[] x=b.clone(),scale=new double[n];
        for(int i=0;i<n;i++){if(a[i].length!=n||!Double.isFinite(x[i]))throw new IllegalArgumentException("Размер или правая часть");m[i]=a[i].clone();for(double v:m[i]){if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечный коэффициент");scale[i]=Math.max(scale[i],Math.abs(v));}if(scale[i]==0)throw new ArithmeticException("Вырожденная система");}
        for(int k=0;k<n;k++){int p=k;for(int i=k+1;i<n;i++)if(Math.abs(m[i][k])/scale[i]>Math.abs(m[p][k])/scale[p])p=i;
            double[] row=m[k];m[k]=m[p];m[p]=row;double z=x[k];x[k]=x[p];x[p]=z;z=scale[k];scale[k]=scale[p];scale[p]=z;
            pivot(m[k][k]);if(Math.abs(m[k][k])/scale[k]<=Math.ulp(1.0)*n)throw new ArithmeticException("Вырожденная или плохо обусловленная система");
            for(int i=k+1;i<n;i++){double f=m[i][k]/m[k][k];m[i][k]=0;for(int j=k+1;j<n;j++)m[i][j]-=f*m[k][j];x[i]-=f*x[k];}
        }
        for(int i=n-1;i>=0;i--){for(int j=i+1;j<n;j++)x[i]-=m[i][j]*x[j];x[i]/=m[i][i];if(!Double.isFinite(x[i]))throw new ArithmeticException("Неконечное решение");}return x;
    }
    static double[] gaussFlat(double[] a,double[] b,int n){
        if(n==0||a.length!=Math.multiplyExact(n,n)||b.length!=n)throw new IllegalArgumentException("Размер системы");
        double[] m=a.clone(),x=b.clone(),scale=new double[n];
        for(int i=0;i<n;i++){
            if(!Double.isFinite(x[i]))throw new IllegalArgumentException("Размер или правая часть");
            int row=i*n;double sc=0;
            for(int j=0;j<n;j++){double v=m[row+j];if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечный коэффициент");sc=Math.max(sc,Math.abs(v));}
            if(sc==0)throw new ArithmeticException("Вырожденная система");
            scale[i]=sc;
        }
        for(int k=0;k<n;k++){
            int p=k;double best=Math.abs(m[k*n+k])/scale[k];
            for(int i=k+1;i<n;i++){double cand=Math.abs(m[i*n+k])/scale[i];if(cand>best){best=cand;p=i;}}
            if(p!=k){int rk=k*n,rp=p*n;for(int j=0;j<n;j++){double t=m[rk+j];m[rk+j]=m[rp+j];m[rp+j]=t;}double z=x[k];x[k]=x[p];x[p]=z;z=scale[k];scale[k]=scale[p];scale[p]=z;}
            int rk=k*n;double piv=m[rk+k];pivot(piv);if(Math.abs(piv)/scale[k]<=Math.ulp(1.0)*n)throw new ArithmeticException("Вырожденная или плохо обусловленная система");
            for(int i=k+1;i<n;i++){int ri=i*n;double f=m[ri+k]/piv;m[ri+k]=0;for(int j=k+1;j<n;j++)m[ri+j]-=f*m[rk+j];x[i]-=f*x[k];}
        }
        for(int i=n-1;i>=0;i--){int ri=i*n;for(int j=i+1;j<n;j++)x[i]-=m[ri+j]*x[j];x[i]/=m[ri+i];if(!Double.isFinite(x[i]))throw new ArithmeticException("Неконечное решение");}
        return x;
    }
}
