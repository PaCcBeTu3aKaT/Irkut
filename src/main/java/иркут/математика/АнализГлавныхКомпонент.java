package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class АнализГлавныхКомпонент {
    private АнализГлавныхКомпонент() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица компоненты(Матрица data, double tol, int sweeps) {
        Матрица cov=МногомернаяСтатистика.covariance(data), eig=СимметричныйСпектр.diagonalize(cov,tol,sweeps);int d=cov.rows();Integer[] ix=new Integer[d];for(int i=0;i<d;i++)ix[i]=i;Arrays.sort(ix,(a,b)->Double.compare(eig.get(0,b),eig.get(0,a)));double[] out=new double[(d+1)*d];for(int k=0;k<d;k++){out[k]=eig.get(0,ix[k]);for(int i=0;i<d;i++)out[(i+1)*d+k]=eig.get(i+1,ix[k]);}return new Матрица(d+1,d,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица components(Матрица data, double tol, int sweeps) { return компоненты(data, tol, sweeps); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица проекции(Матрица data, int k, double tol, int sweeps) {
        int n=data.rows(),d=data.cols();require(k>=1&&k<=d);Матрица e=компоненты(data,tol,sweeps);double[] mean=new double[d],out=new double[Math.multiplyExact(n,k)];for(int i=0;i<n;i++)for(int j=0;j<d;j++)mean[j]+=(data.get(i,j)-mean[j])/(i+1);for(int i=0;i<n;i++)for(int j=0;j<k;j++)for(int q=0;q<d;q++)out[i*k+j]+=(data.get(i,q)-mean[q])*e.get(q+1,j);return new Матрица(n,k,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица scores(Матрица data, int k, double tol, int sweeps) { return проекции(data, k, tol, sweeps); }

}
