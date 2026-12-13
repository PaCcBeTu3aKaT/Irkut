package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class Когомологии {
    private Когомологии() {}
    private static int residue(double v,int p){if(!Double.isFinite(v)||v!=Math.rint(v)||Math.abs(v)>9007199254740991d)throw new IllegalArgumentException("Целый коэффициент");return (int)Math.floorMod((long)v,(long)p);}
    private static void prime(int p){if(p<2)throw new IllegalArgumentException("Простое поле");for(int k=2;(long)k*k<=p;k++)if(p%k==0)throw new IllegalArgumentException("Простое поле");}
    private static int rank0(Матрица m,int p){int r=m.rows(),c=m.cols(),k=0;long[][] a=new long[r][c];for(int i=0;i<r;i++)for(int j=0;j<c;j++)a[i][j]=residue(m.get(i,j),p);for(int j=0;j<c&&k<r;j++){int i=k;while(i<r&&a[i][j]==0)i++;if(i==r)continue;long[] t=a[i];a[i]=a[k];a[k]=t;long inv=BigInteger.valueOf(a[k][j]).modInverse(BigInteger.valueOf(p)).longValue();for(int l=j;l<c;l++)a[k][l]=a[k][l]*inv%p;for(i=k+1;i<r;i++){long v=a[i][j];for(int l=j;l<c;l++)a[i][l]=Math.floorMod(a[i][l]-v*a[k][l],(long)p);}k++;}return k;}

    public static int размерность(Матрица previous, Матрица next, int p) {
        prime(p);if(previous.rows()!=next.cols())throw new IllegalArgumentException("Размер комплекса");
        for(int i=0;i<next.rows();i++)for(int j=0;j<previous.cols();j++){long sum=0;for(int k=0;k<next.cols();k++)sum=(sum+(long)residue(next.get(i,k),p)*residue(previous.get(k,j),p))%p;if(sum!=0)throw new IllegalArgumentException("Кограничные операторы не образуют комплекс");}
        return previous.rows()-rank0(previous,p)-rank0(next,p);
    }
    public static int dimension(Матрица previous, Матрица next, int p) { return размерность(previous, next, p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор кограница(Матрица differential, Вектор cochain, int p) {
        prime(p);if(differential.cols()!=cochain.size())throw new IllegalArgumentException("Размер коцепи");double[] out=new double[differential.rows()];for(int i=0;i<out.length;i++){long sum=0;for(int j=0;j<cochain.size();j++)sum=(sum+(long)residue(differential.get(i,j),p)*residue(cochain.get(j),p))%p;out[i]=sum;}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор coboundary(Матрица differential, Вектор cochain, int p) { return кограница(differential, cochain, p); }
}
