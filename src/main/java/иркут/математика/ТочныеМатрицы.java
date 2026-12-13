package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ТочныеМатрицы {
    private ТочныеМатрицы() {}
    private static BigInteger[][] read(String a){String[] rows=a.split(";",-1);BigInteger[][] q=new BigInteger[rows.length][];for(int i=0;i<rows.length;i++){q[i]=Arrays.stream(rows[i].split(",",-1)).map(String::trim).map(BigInteger::new).toArray(BigInteger[]::new);if(q[i].length!=rows.length)throw new IllegalArgumentException("Квадратная матрица");}return q;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String определитель(String a) {
        BigInteger[][] q=read(a);int n=q.length,sign=1;BigInteger prev=BigInteger.ONE;for(int k=0;k<n-1;k++){int p=k;while(p<n&&q[p][k].signum()==0)p++;if(p==n)return "0";if(p!=k){var t=q[p];q[p]=q[k];q[k]=t;sign=-sign;}BigInteger pivot=q[k][k];for(int i=k+1;i<n;i++){for(int j=k+1;j<n;j++){BigInteger[] div=q[i][j].multiply(pivot).subtract(q[i][k].multiply(q[k][j])).divideAndRemainder(prev);if(div[1].signum()!=0)throw new ArithmeticException();q[i][j]=div[0];}q[i][k]=BigInteger.ZERO;}prev=pivot;}return (sign==1?q[n-1][n-1]:q[n-1][n-1].negate()).toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String determinant(String a) { return определитель(a); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String решить(String a, String b) {
        BigInteger[][] q=read(a);String[] rhs=b.split(",",-1);if(rhs.length!=q.length)throw new IllegalArgumentException();BigInteger d=new BigInteger(определитель(a));if(d.signum()==0)throw new ArithmeticException("Вырожденная матрица");StringJoiner out=new StringJoiner(",");for(int k=0;k<q.length;k++){StringJoiner rows=new StringJoiner(";");for(int i=0;i<q.length;i++){StringJoiner row=new StringJoiner(",");for(int j=0;j<q.length;j++)row.add(j==k?rhs[i].trim():q[i][j].toString());rows.add(row.toString());}BigInteger x=new BigInteger(определитель(rows.toString())),g=x.gcd(d);if(d.signum()<0)g=g.negate();BigInteger num=x.divide(g),den=d.divide(g);out.add(den.equals(BigInteger.ONE)?num.toString():num+"/"+den);}return out.toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String solve(String a, String b) { return решить(a, b); }
}
