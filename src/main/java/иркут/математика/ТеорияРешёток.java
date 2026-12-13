package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ТеорияРешёток {
    private ТеорияРешёток() {}

    private static void gs(double[] b,int n,int d,double[] mu,double[] norm,double[] q){for(int i=0;i<n;i++){int ib=i*d;System.arraycopy(b,ib,q,ib,d);for(int j=0;j<i;j++){int jb=j*d;double p=0;for(int k=0;k<d;k++)p+=b[ib+k]*q[jb+k];double mij=p/norm[j];mu[i*n+j]=mij;for(int k=0;k<d;k++)q[ib+k]-=mij*q[jb+k];}double s=0;for(int k=0;k<d;k++)s+=q[ib+k]*q[ib+k];norm[i]=s;if(!(s>0&&Double.isFinite(s)))throw new ArithmeticException("Зависимый или плохо обусловленный базис");}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица ллл(Матрица basis, double delta, int maxIterations) { if(!(delta>.25&&delta<1)||maxIterations<1||basis.rows()>basis.cols())throw new IllegalArgumentException("LLL");int n=basis.rows(),d=basis.cols();double[] b=basis.data(),mu=new double[n*n],norm=new double[n],q=new double[n*d];gs(b,n,d,mu,norm,q);int k=1;for(int it=0;k<n;it++){if(it>=maxIterations)throw new ArithmeticException("LLL лимит");int kb=k*d;for(int j=k-1;j>=0;j--){double r=Math.rint(mu[k*n+j]);if(r!=0){int jb=j*d;for(int l=0;l<d;l++)b[kb+l]-=r*b[jb+l];gs(b,n,d,mu,norm,q);}}double m=mu[k*n+(k-1)];if(norm[k]>=(delta-m*m)*norm[k-1])k++;else{int kb1=(k-1)*d;for(int l=0;l<d;l++){double v=b[kb+l];b[kb+l]=b[kb1+l];b[kb1+l]=v;}gs(b,n,d,mu,norm,q);k=Math.max(1,k-1);}}return new Матрица(n,d,b,true); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица lll(Матрица basis, double delta, int maxIterations) { return ллл(basis, delta, maxIterations); }
    public static boolean делимость(long a, long b) { return a==0?b==0:b%a==0; }
    public static boolean divides(long a, long b) { return делимость(a, b); }
    public static long встреча(long a, long b) { return BigInteger.valueOf(a).gcd(BigInteger.valueOf(b)).longValueExact(); }
    public static long meet(long a, long b) { return встреча(a, b); }
    public static long объединение(long a, long b) { if(a==0||b==0)return 0;var x=BigInteger.valueOf(a);var y=BigInteger.valueOf(b);return x.divide(x.gcd(y)).multiply(y).abs().longValueExact(); }
    public static long join(long a, long b) { return объединение(a, b); }

    private static boolean[][] poset(Матрица order){if(order.rows()!=order.cols())throw new IllegalArgumentException("Порядок");int n=order.rows();boolean[][] r=new boolean[n][n];for(int i=0;i<n;i++)for(int j=0;j<n;j++){double q=order.get(i,j);if(q!=0&&q!=1)throw new IllegalArgumentException("Булева матрица");r[i][j]=q==1;}for(int i=0;i<n;i++){if(!r[i][i])throw new IllegalArgumentException("Рефлексивность");for(int j=0;j<n;j++){if(i!=j&&r[i][j]&&r[j][i])throw new IllegalArgumentException("Антисимметричность");if(r[i][j])for(int k=0;k<n;k++)if(r[j][k]&&!r[i][k])throw new IllegalArgumentException("Транзитивность");}}return r;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица операции_решётки(Матрица order) { boolean[][] r=poset(order);int n=r.length,nn=Math.multiplyExact(n,n);double[] out=new double[Math.multiplyExact(nn,2)];for(int a=0;a<n;a++)for(int b=0;b<n;b++){int meet=-1,join=-1;for(int x=0;x<n;x++){if(r[x][a]&&r[x][b]&&(meet<0||r[meet][x]))meet=x;if(r[a][x]&&r[b][x]&&(join<0||r[x][join]))join=x;}if(meet<0||join<0)throw new IllegalArgumentException("Не решётка");for(int x=0;x<n;x++){if((r[x][a]&&r[x][b]&&!r[x][meet])||(r[a][x]&&r[b][x]&&!r[join][x]))throw new IllegalArgumentException("Не решётка");}int pos=(a*n+b)*2;out[pos]=meet;out[pos+1]=join;}return new Матрица(nn,2,out,true); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица latticeOperations(Матрица order) { return операции_решётки(order); }
}
