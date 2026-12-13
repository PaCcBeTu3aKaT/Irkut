package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class АкустикаND {

    private АкустикаND() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица волна(Матрица initial, Вектор sizes, Вектор spacing, Вектор density, Вектор bulk, double dt, int steps) {
        int d=sizes.size(),n=initial.rows(),cols=d+1;int[] shape=СеткаРасчёта.shape(sizes,n),stride=СеткаРасчёта.stride(shape);if(initial.cols()!=cols||spacing.size()!=d||density.size()!=n||bulk.size()!=n||steps<0)throw new IllegalArgumentException("Размер");Физика.положительное(dt);double[] den=density.data(),blk=bulk.data(),sp=spacing.data(),a=initial.data();double minR=Double.POSITIVE_INFINITY,maxK=0,cfl=0;for(int i=0;i<n;i++){minR=Math.min(minR,Физика.положительное(den[i]));maxK=Math.max(maxK,Физика.положительное(blk[i]));}for(double x:sp)cfl=Math.hypot(cfl,dt/Физика.положительное(x));if(!(Math.sqrt(maxK)/Math.sqrt(minR)*cfl<=1))throw new IllegalArgumentException("CFL");for(double x:a)Физика.конечное(x);for(int s=0;s<steps;s++){СеткаРасчёта.cancel();for(int i=0;i<n;i++){int iOff=i*cols;for(int k=0;k<d;k++){int j=СеткаРасчёта.neighbor(i,k,1,shape,stride);a[iOff+k+1]=Физика.конечное(a[iOff+k+1]-dt/sp[k]/(.5*den[i]+.5*den[j])*(a[j*cols]-a[iOff]));}}for(int i=0;i<n;i++){int iOff=i*cols;double div=0;for(int k=0;k<d;k++){int j=СеткаРасчёта.neighbor(i,k,-1,shape,stride);div+=(a[iOff+k+1]-a[j*cols+k+1])/sp[k];}a[iOff]=Физика.конечное(a[iOff]-dt*blk[i]*div);}}return new Матрица(n,cols,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица wave(Матрица initial, Вектор sizes, Вектор spacing, Вектор density, Вектор bulk, double dt, int steps) { return волна(initial, sizes, spacing, density, bulk, dt, steps); }
}

final class СеткаРасчёта {
    private СеткаРасчёта(){}
    static int[] shape(Вектор sizes,int n){return иркут.наука.внутреннее.Сетка.shape(sizes.data(),n,1);}
    static int[] stride(int[] a){return иркут.наука.внутреннее.Сетка.stride(a);}
    static int neighbor(int i,int k,int delta,int[] a,int[] s){return иркут.наука.внутреннее.Сетка.neighbor(i,k,delta,a,s);}
    static void cancel(){иркут.наука.внутреннее.Ядро.cancel();}
}
