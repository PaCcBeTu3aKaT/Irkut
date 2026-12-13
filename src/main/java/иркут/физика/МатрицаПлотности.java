package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МатрицаПлотности {
    private МатрицаПлотности() {}

    private static void check(Матрица rho){if(rho.cols()!=Math.multiplyExact(2,rho.rows()))throw new IllegalArgumentException("Комплексная матрица плотности");for(double x:rho.data())Физика.конечное(x);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица чистое(Матрица state) { if(state.cols()!=2)throw new IllegalArgumentException("Комплексное состояние");int n=state.rows(),cols=Math.multiplyExact(n,2);double[] normalized=new Вектор(state.data()).normalize().data(),r=new double[Math.multiplyExact(n,cols)];for(int i=0;i<n;i++){double a=normalized[2*i],b=normalized[2*i+1];int ro=i*cols;for(int j=0;j<n;j++){double c=normalized[2*j],d=normalized[2*j+1];r[ro+2*j]=a*c+b*d;r[ro+2*j+1]=b*c-a*d;}}return new Матрица(n,cols,r); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица pure(Матрица state) { return чистое(state); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица частичный_след(Матрица rho, int dimA, int dimB, boolean keepA) { check(rho);if(dimA<1||dimB<1||Math.multiplyExact(dimA,dimB)!=rho.rows())throw new IllegalArgumentException("Размер");int n=keepA?dimA:dimB,m=keepA?dimB:dimA,cols=Math.multiplyExact(2,n);double[] r=new double[Math.multiplyExact(n,cols)];for(int i=0;i<n;i++){int ro=i*cols;for(int j=0;j<n;j++)for(int k=0;k<m;k++){int a=keepA?i*dimB+k:k*dimB+i,b=keepA?j*dimB+k:k*dimB+j;r[ro+2*j]+=rho.get(a,2*b);r[ro+2*j+1]+=rho.get(a,2*b+1);}}for(double x:r)Физика.конечное(x);return new Матрица(n,cols,r); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица partialTrace(Матрица rho, int dimA, int dimB, boolean keepA) { return частичный_след(rho, dimA, dimB, keepA); }
    public static double чистота(Матрица rho) { check(rho);double s=0;for(int i=0;i<rho.rows();i++)for(int j=0;j<rho.rows();j++)s+=rho.get(i,2*j)*rho.get(j,2*i)-rho.get(i,2*j+1)*rho.get(j,2*i+1);return Физика.конечное(s); }
    public static double purity(Матрица rho) { return чистота(rho); }
    public static boolean физическое(Матрица rho,double tolerance){
        check(rho);if(!(tolerance>=0&&tolerance<1&&Double.isFinite(tolerance)))throw new IllegalArgumentException("Точность");int n=rho.rows();double trace=0;for(int i=0;i<n;i++){trace+=rho.get(i,2*i);for(int j=0;j<n;j++)if(Math.abs(rho.get(i,2*j)-rho.get(j,2*i))>tolerance||Math.abs(rho.get(i,2*j+1)+rho.get(j,2*i+1))>tolerance)return false;}if(Math.abs(trace-1)>tolerance)return false;
        double[][] re=new double[n][n],im=new double[n][n];double[] d=new double[n];for(int i=0;i<n;i++){double q=rho.get(i,2*i);for(int k=0;k<i;k++)q-=d[k]*(re[i][k]*re[i][k]+im[i][k]*im[i][k]);if(!Double.isFinite(q)||q < -tolerance)return false;d[i]=Math.max(0,q);for(int j=i+1;j<n;j++){double a=rho.get(j,2*i),b=rho.get(j,2*i+1);for(int k=0;k<i;k++){a-=d[k]*(re[j][k]*re[i][k]+im[j][k]*im[i][k]);b-=d[k]*(im[j][k]*re[i][k]-re[j][k]*im[i][k]);}if(d[i]==0){if(Math.hypot(a,b)>tolerance)return false;d[i]=0;}else{re[j][i]=a/d[i];im[j][i]=b/d[i];if(!Double.isFinite(re[j][i])||!Double.isFinite(im[j][i]))return false;}}}return true;
    }
    public static boolean isPhysical(Матрица rho,double tolerance){return физическое(rho,tolerance);}
}
