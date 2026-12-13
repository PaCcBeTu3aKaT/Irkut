package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class НеотрицательнаяФакторизация {
    private НеотрицательнаяФакторизация() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица факторы(Матрица data, int rank, int iterations, long seed) {
        int n=data.rows(),m=data.cols();require(rank>=1&&rank<=Math.min(n,m)&&iterations>=1);double[] x=data.data();for(double t:x)require(Double.isFinite(t)&&t>=0);Random rng=new Random(seed);double[][] w=new double[n][rank],h=new double[rank][m];for(double[] row:w)for(int k=0;k<rank;k++)row[k]=.1+rng.nextDouble();for(double[] row:h)for(int j=0;j<m;j++)row[j]=.1+rng.nextDouble();for(int it=0;it<iterations;it++){иркут.наука.внутреннее.Ядро.cancel();double[][] gram=new double[rank][rank];for(int k=0;k<rank;k++)for(int l=0;l<rank;l++)for(int i=0;i<n;i++)gram[k][l]+=w[i][k]*w[i][l];double[][] nextH=new double[rank][m];for(int k=0;k<rank;k++)for(int j=0;j<m;j++){double num=0,den=0;for(int i=0;i<n;i++)num+=w[i][k]*x[i*m+j];for(int l=0;l<rank;l++)den+=gram[k][l]*h[l][j];nextH[k][j]=den==0?0:h[k][j]*(num/den);}h=nextH;gram=new double[rank][rank];for(int k=0;k<rank;k++)for(int l=0;l<rank;l++)for(int j=0;j<m;j++)gram[k][l]+=h[k][j]*h[l][j];double[][] nextW=new double[n][rank];for(int i=0;i<n;i++)for(int k=0;k<rank;k++){double num=0,den=0;for(int j=0;j<m;j++)num+=x[i*m+j]*h[k][j];for(int l=0;l<rank;l++)den+=w[i][l]*gram[l][k];nextW[i][k]=den==0?0:w[i][k]*(num/den);}w=nextW;}double[][] out=new double[n+rank][Math.max(rank,m)];for(int i=0;i<n;i++)System.arraycopy(w[i],0,out[i],0,rank);for(int k=0;k<rank;k++)System.arraycopy(h[k],0,out[n+k],0,m);for(double[] row:out)for(double q:row)if(!Double.isFinite(q)||q<0)throw new ArithmeticException("NMF");return Матрица.ofRows(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица factor(Матрица data, int rank, int iterations, long seed) { return факторы(data, rank, iterations, seed); }

}
