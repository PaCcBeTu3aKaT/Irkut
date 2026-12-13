package иркут.математика;

import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import иркут.рантайм.IrkutMetadata;

public final class ИнтегральныеУравнения {
    private ИнтегральныеУравнения(){}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное значение");return x;}
    private static double step(double a,double b,int n){if(!(b>a&&Double.isFinite(a)&&Double.isFinite(b))||n<1||n==Integer.MAX_VALUE)throw new IllegalArgumentException("Интервал или число шагов");double h=(b-a)/n;if(!(h>0&&Double.isFinite(h)&&a+h>a&&b-h<b))throw new IllegalArgumentException("Шаг сетки");return h;}
    private static double node(double a,double b,double h,int n,int i){return i==n?b:a+i*h;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Вектор фредгольм(DoubleBinaryOperator kernel,DoubleUnaryOperator f,double lambda,double a,double b,int n){
        double h=step(a,b,n);finite(lambda);double[][] m=new double[n+1][n+1];double[] rhs=new double[n+1];
        for(int i=0;i<=n;i++){double x=node(a,b,h,n,i);rhs[i]=finite(f.applyAsDouble(x));for(int j=0;j<=n;j++){double w=j==0||j==n?h/2:h;double k=finite(kernel.applyAsDouble(x,node(a,b,h,n,j)));m[i][j]=finite((i==j?1:0)-lambda*w*k);}}
        return new Вектор(СистемыУравнений.gauss(m,rhs));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Вектор fredholm(DoubleBinaryOperator kernel,DoubleUnaryOperator f,double lambda,double a,double b,int n){return фредгольм(kernel,f,lambda,a,b,n);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Вектор вольтерра(DoubleBinaryOperator kernel,DoubleUnaryOperator f,double lambda,double a,double b,int n){
        double h=step(a,b,n);finite(lambda);double[] y=new double[n+1];y[0]=finite(f.applyAsDouble(a));
        for(int i=1;i<=n;i++){double x=node(a,b,h,n,i),rhs=finite(f.applyAsDouble(x)),sum=0,c=0;for(int j=0;j<i;j++){double k=finite(kernel.applyAsDouble(x,node(a,b,h,n,j))),t=finite(k*y[j]*(j==0?h/2:h))-c,s=finite(sum+t);c=(s-sum)-t;sum=s;}double d=finite(1-lambda*h/2*finite(kernel.applyAsDouble(x,x)));if(Math.abs(d)<=Math.ulp(1.0)*8)throw new ArithmeticException("Вырожденная диагональ");y[i]=finite((rhs+lambda*sum)/d);}
        return new Вектор(y);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Вектор volterra(DoubleBinaryOperator kernel,DoubleUnaryOperator f,double lambda,double a,double b,int n){return вольтерра(kernel,f,lambda,a,b,n);}
}
