package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КулоновскаяСистема {
    private КулоновскаяСистема() {}

    private static void validate(Матрица p,Вектор q,double soft){if(p.cols()!=3||p.rows()!=q.size())throw new IllegalArgumentException("Размер");Физика.неотрицательное(soft);for(double x:p.data())Физика.конечное(x);for(double x:q.data())Физика.конечное(x);}
    private static double pair(double a,double b,double r){if(a==0||b==0)return 0;if(!(r>0&&Double.isFinite(r)))throw new ArithmeticException("Недопустимое расстояние зарядов");double p=a*b,q=p/r/(4*Math.PI*Физика.eps0);if(Double.isFinite(q)&&q!=0&&Math.abs(p)>=Double.MIN_NORMAL&&Double.isFinite(p))return q;return Физика.конечное(new BigDecimal(a).multiply(new BigDecimal(b)).divide(new BigDecimal(r),MathContext.DECIMAL128).divide(new BigDecimal(4*Math.PI*Физика.eps0),MathContext.DECIMAL128).doubleValue());}

    private static double forceComponent(double a,double b,double delta,double r){if(a==0||b==0||delta==0)return 0;double p=a*b,u=p/r/(4*Math.PI*Физика.eps0),dir=delta/r,f=u*dir/r;if(Double.isFinite(f)&&f!=0&&Math.abs(p)>=Double.MIN_NORMAL&&Math.abs(u)>=Double.MIN_NORMAL&&Math.abs(dir)>=Double.MIN_NORMAL&&Double.isFinite(p)&&Double.isFinite(u))return f;BigDecimal rr=new BigDecimal(r);return Физика.конечное(new BigDecimal(a).multiply(new BigDecimal(b)).multiply(new BigDecimal(delta)).divide(rr.multiply(rr).multiply(rr).multiply(new BigDecimal(4*Math.PI*Физика.eps0)),MathContext.DECIMAL128).doubleValue());}
    static double energyFlat(double[] p,double[] q,int n,double soft){Физика.неотрицательное(soft);double sum=0;for(int i=0;i<n;i++)for(int j=0;j<i;j++){double r=soft;int oi=i*3,oj=j*3;for(int k=0;k<3;k++)r=Math.hypot(r,Физика.конечное(p[oi+k]-p[oj+k]));sum+=pair(q[i],q[j],r);}return Физика.конечное(sum);}
    static void forcesFlat(double[] p,double[] q,int n,double soft,double[] f){Физика.неотрицательное(soft);java.util.Arrays.fill(f,0);double[] d=new double[3];for(int i=0;i<n;i++)for(int j=0;j<i;j++){double r=soft;int oi=i*3,oj=j*3;for(int k=0;k<3;k++){d[k]=Физика.конечное(p[oi+k]-p[oj+k]);r=Math.hypot(r,d[k]);}double a=q[i],b=q[j];if(a==0||b==0)continue;if(!(r>0&&Double.isFinite(r)))throw new ArithmeticException("Недопустимое расстояние зарядов");for(int k=0;k<3;k++){double x=forceComponent(a,b,d[k],r);f[oi+k]+=x;f[oj+k]-=x;}}for(double x:f)Физика.конечное(x);}
    public static double энергия(Матрица points, Вектор charges, double softening) { validate(points,charges,softening);double sum=0;for(int i=0;i<points.rows();i++)for(int j=0;j<i;j++){double r=softening;for(int k=0;k<3;k++)r=Math.hypot(r,Физика.конечное(points.get(i,k)-points.get(j,k)));sum+=pair(charges.get(i),charges.get(j),r);}return Физика.конечное(sum); }
    public static double energy(Матрица points, Вектор charges, double softening) { return энергия(points, charges, softening); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица силы(Матрица points, Вектор charges, double softening) { validate(points,charges,softening);int n=points.rows();double[] f=new double[n*3],d=new double[3];for(int i=0;i<n;i++)for(int j=0;j<i;j++){double r=softening;for(int k=0;k<3;k++){d[k]=Физика.конечное(points.get(i,k)-points.get(j,k));r=Math.hypot(r,d[k]);}double a=charges.get(i),b=charges.get(j);if(a==0||b==0)continue;if(!(r>0&&Double.isFinite(r)))throw new ArithmeticException("Недопустимое расстояние зарядов");for(int k=0;k<3;k++){double x=forceComponent(a,b,d[k],r);f[i*3+k]+=x;f[j*3+k]-=x;}}for(double x:f)Физика.конечное(x);return new Матрица(n,3,f); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица forces(Матрица points, Вектор charges, double softening) { return силы(points, charges, softening); }
}
