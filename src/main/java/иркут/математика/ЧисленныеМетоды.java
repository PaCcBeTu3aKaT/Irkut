package иркут.математика;

import java.util.function.DoubleUnaryOperator;
public final class ЧисленныеМетоды {
    private ЧисленныеМетоды(){}
    public static double производная(DoubleUnaryOperator f,double x,double шаг){if(!(шаг>0)||!Double.isFinite(шаг)||!Double.isFinite(x)||x+шаг==x||x-шаг==x)throw new IllegalArgumentException("Некорректный шаг");return (f.applyAsDouble(x+шаг)-f.applyAsDouble(x-шаг))/((x+шаг)-(x-шаг));}
    public static double интеграл(DoubleUnaryOperator f,double a,double b,int шаги){if(шаги<=0||(шаги&1)!=0||!Double.isFinite(a)||!Double.isFinite(b))throw new IllegalArgumentException("Требуется положительное чётное число шагов и конечные границы");if(a==b)return 0;double h=(b-a)/шаги,sum=f.applyAsDouble(a)+f.applyAsDouble(b);for(int i=1;i<шаги;i++)sum+=(i%2==0?2:4)*f.applyAsDouble(a+h*i);return sum*h/3;}
    public static double бисекция(DoubleUnaryOperator f,double a,double b,double точность,int максимум){if(!Double.isFinite(a)||!Double.isFinite(b)||a>b||!(точность>0)||!Double.isFinite(точность)||максимум<=0)throw new IllegalArgumentException("Некорректные параметры");double fa=f.applyAsDouble(a),fb=f.applyAsDouble(b);if(!Double.isFinite(fa)||!Double.isFinite(fb))throw new ArithmeticException("Неконечное значение функции");if(fa==0)return a;if(fb==0)return b;if(Math.signum(fa)==Math.signum(fb))throw new IllegalArgumentException("На границах требуются разные знаки");for(int i=0;i<максимум;i++){double m=a/2+b/2,fm=f.applyAsDouble(m);if(!Double.isFinite(fm))throw new ArithmeticException("Неконечное значение функции");if(fm==0||Math.abs(b/2-a/2)<=точность)return m;if(m==a||m==b)throw new ArithmeticException("Достигнут предел точности");if(Math.signum(fm)==Math.signum(fa)){a=m;fa=fm;}else b=m;}throw new ArithmeticException("Не достигнута заданная точность");}

    public static double derivative(java.util.function.DoubleUnaryOperator f, double x, double шаг){return производная(f,x,шаг);}
    public static double integral(java.util.function.DoubleUnaryOperator f, double a, double b, int шаги){return интеграл(f,a,b,шаги);}
    public static double bisect(java.util.function.DoubleUnaryOperator f, double a, double b, double точность, int максимум){return бисекция(f,a,b,точность,максимум);}
}
