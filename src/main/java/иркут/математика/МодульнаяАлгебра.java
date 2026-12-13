package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МодульнаяАлгебра {

    private МодульнаяАлгебра() {}
    static void prime(int p){if(p<2)throw new IllegalArgumentException("Не простое поле");for(int k=2;(long)k*k<=p;k++)if(p%k==0)throw new IllegalArgumentException("Не простое поле");}
    static int residue(double x,int p){if(!Double.isFinite(x)||x!=Math.rint(x)||Math.abs(x)>9007199254740991d)throw new IllegalArgumentException("Целый коэффициент");return (int)Math.floorMod((long)x,(long)p);}
    private static int[] echelon(Матрица a,int p,boolean output){prime(p);int m=a.rows(),n=a.cols(),rank=0;long[][] b=new long[m][n];for(int i=0;i<m;i++)for(int j=0;j<n;j++)b[i][j]=residue(a.get(i,j),p);for(int j=0;j<n&&rank<m;j++){int k=rank;while(k<m&&b[k][j]==0)k++;if(k==m)continue;long[] t=b[k];b[k]=b[rank];b[rank]=t;long inv=BigInteger.valueOf(b[rank][j]).modInverse(BigInteger.valueOf(p)).longValueExact();for(int l=j;l<n;l++)b[rank][l]=b[rank][l]*inv%p;for(int i=0;i<m;i++)if(i!=rank){long v=b[i][j];for(int l=j;l<n;l++)b[i][l]=Math.floorMod(b[i][l]-v*b[rank][l],(long)p);}rank++;}int[] result=new int[output?Math.addExact(1,Math.multiplyExact(m,n)):1];result[0]=rank;if(output)for(int i=0;i<m;i++)for(int j=0;j<n;j++)result[1+i*n+j]=(int)b[i][j];return result;}

    public static int ранг(Матрица a, int p) {
        return echelon(a,p,false)[0];
    }
    public static int rank(Матрица a, int p) { return ранг(a, p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица ступенчатая(Матрица a, int p) {
        int[] raw=echelon(a,p,true);double[] v=new double[raw.length-1];for(int i=0;i<v.length;i++)v[i]=raw[i+1];return new Матрица(a.rows(),a.cols(),v);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица rref(Матрица a, int p) { return ступенчатая(a, p); }
}
