package иркут.физика;

public final class Электричество {
    private Электричество(){}
    public static double ток(double напряжение,double сопротивление){return Физика.конечное(напряжение)/Физика.положительное(сопротивление);}
    public static double напряжение(double ток,double сопротивление){return Физика.конечное(ток)*Физика.неотрицательное(сопротивление);}
    public static double мощность(double ток,double напряжение){return Физика.конечное(ток)*Физика.конечное(напряжение);}
    public static double энергия_конденсатора(double ёмкость,double напряжение){return 0.5*Физика.неотрицательное(ёмкость)*Math.pow(Физика.конечное(напряжение),2);}
    public static double заряд_rc(double U,double R,double C,double t){return Физика.положительное(C)*Физика.конечное(U)*(-Math.expm1(-Физика.неотрицательное(t)/(Физика.положительное(R)*C)));}


    public static double current(double напряжение, double сопротивление){return ток(напряжение,сопротивление);}
    public static double voltage(double ток, double сопротивление){return напряжение(ток,сопротивление);}
    public static double power(double ток, double напряжение){return мощность(ток,напряжение);}
    public static double capacitorEnergy(double ёмкость, double напряжение){return энергия_конденсатора(ёмкость,напряжение);}
    public static double rcCharge(double U, double R, double C, double t){return заряд_rc(U,R,C,t);}

    public static double[] узловые_потенциалы(int узлов,int[] начало,int[] конец,double[] ом,double[] ток){return nodalDC(узлов,начало,конец,ом,ток);}
    public static double[] nodalDC(int n,int[] a,int[] b,double[] r,double[] current){
        if(n<2||n>2048||a.length!=b.length||a.length!=r.length||current.length!=n-1)throw new IllegalArgumentException("Размер цепи");
        double[][] g=new double[n-1][n-1];
        for(int k=0;k<r.length;k++){int i=a[k],j=b[k];if(i<0||i>=n||j<0||j>=n||i==j)throw new IllegalArgumentException("Узлы резистора");double c=1/Физика.положительное(r[k]);if(!Double.isFinite(c)||c==0)throw new IllegalArgumentException("Проводимость");if(i!=0)g[i-1][i-1]+=c;if(j!=0)g[j-1][j-1]+=c;if(i!=0&&j!=0){g[i-1][j-1]-=c;g[j-1][i-1]-=c;}}
        double[] v=иркут.математика.СистемыУравнений.gauss(g,current);double[] result=new double[n];System.arraycopy(v,0,result,1,n-1);return result;
    }
}
