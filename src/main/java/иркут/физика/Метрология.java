package иркут.физика;

public final class Метрология {
    private Метрология(){}
    public static double среднее(double[] x){if(x.length==0)throw new IllegalArgumentException("Нет измерений");double mean=0;for(int i=0;i<x.length;i++)mean+=(Физика.конечное(x[i])-mean)/(i+1);return Физика.конечное(mean);}
    public static double неопределённость_A(double[] x){if(x.length<2)throw new IllegalArgumentException("Не менее двух измерений");double m=среднее(x),s=0;for(double v:x)s=Math.hypot(s,v-m);return s/Math.sqrt(x.length*(x.length-1.0));}
    public static double прямоугольная(double полуширина){return Физика.неотрицательное(полуширина)/Math.sqrt(3);}
    public static double объединённая(double[] чувствительности,double[] неопределённости){if(чувствительности.length!=неопределённости.length||чувствительности.length==0)throw new IllegalArgumentException("Размеры");double u=0;for(int i=0;i<чувствительности.length;i++)u=Math.hypot(u,Физика.конечное(чувствительности[i])*Физика.неотрицательное(неопределённости[i]));return Физика.конечное(u);}
    public static double расширенная(double u,double k){return Физика.неотрицательное(u)*Физика.положительное(k);}

    public static double mean(double[] x){return среднее(x);}
    public static double uncertaintyA(double[] x){return неопределённость_A(x);}
    public static double rectangular(double полуширина){return прямоугольная(полуширина);}
    public static double combined(double[] чувствительности, double[] неопределённости){return объединённая(чувствительности,неопределённости);}
    public static double expanded(double u, double k){return расширенная(u,k);}
}
