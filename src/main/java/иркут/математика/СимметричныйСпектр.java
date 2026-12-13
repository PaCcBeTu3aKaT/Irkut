package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class СимметричныйСпектр {
    private СимметричныйСпектр() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица диагонализировать(Матрица a, double tol, int sweeps) {
        int n=a.rows();if(a.cols()!=n||!(tol>0&&Double.isFinite(tol))||sweeps<1)throw new IllegalArgumentException();double[] x=a.data(),v=new double[n*n];иркут.наука.внутреннее.Ядро.jacobiSymmetricFlat(x,v,n,tol,sweeps);double[] out=new double[(n+1)*n];for(int i=0;i<n;i++)out[i]=x[i*n+i];System.arraycopy(v,0,out,n,n*n);return new Матрица(n+1,n,out,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица diagonalize(Матрица a, double tol, int sweeps) { return диагонализировать(a, tol, sweeps); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица быстрый_спектр(Матрица a,double relativeTol) {
        int n=a.rows();if(a.cols()!=n||!Double.isFinite(relativeTol)||relativeTol<1e-14||relativeTol>=1)throw new IllegalArgumentException("Относительный допуск [1e-14,1)");
        double[] original=a.data();double max=0;for(int i=0;i<n;i++)for(int j=i;j<n;j++){double q=original[i*n+j];if(!Double.isFinite(q)||q!=original[j*n+i])throw new IllegalArgumentException("Симметрия");max=Math.max(max,Math.abs(q));}
        double scale=max==0?1:Math.scalb(1.0,Math.getExponent(max));
        for(int i=0;i<original.length;i++)original[i]/=scale;
        double[] x=original.clone(),v=new double[x.length];
        boolean valid=false;
        try{иркут.наука.внутреннее.Ядро.householderQLNormalized(x,v,n);valid=certified(original,x,v,n,relativeTol,max/scale);}catch(ArithmeticException ignored){}
        if(!valid){System.arraycopy(original,0,x,0,x.length);иркут.наука.внутреннее.Ядро.jacobiSymmetricFlat(x,v,n,Math.max(Double.MIN_VALUE,relativeTol*Math.max(max/scale,Double.MIN_VALUE)/(4.0*n)),100);if(!certified(original,x,v,n,relativeTol,max/scale))throw new ArithmeticException("Невязка спектра");}
        double[] out=new double[Math.multiplyExact(n+1,n)];boolean rounded=false;for(int i=0;i<n;i++){out[i]=иркут.наука.внутреннее.Ядро.checkedFinite(x[i*n+i]*scale,"Переполнение спектра");double q=out[i]/scale;rounded|=q!=x[i*n+i];x[i*n+i]=q;}if(rounded&&!certified(original,x,v,n,relativeTol,max/scale))throw new ArithmeticException("Точность спектра недостижима в double");System.arraycopy(v,0,out,n,n*n);return new Матрица(n+1,n,out,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица diagonalizeFast(Матрица a,double relativeTol){return быстрый_спектр(a,relativeTol);}
    private static boolean certified(double[] a,double[] x,double[] v,int n,double tol,double scale){
        for(int j=0;j<n;j++){
            иркут.наука.внутреннее.Ядро.cancel();double lambda=x[j*n+j];if(!Double.isFinite(lambda))return false;
            for(int i=0;i<n;i++){double r=0,ortho=0;for(int k=0;k<n;k++){r+=a[i*n+k]*v[k*n+j];ortho+=v[k*n+i]*v[k*n+j];}
                if(!(Math.abs(r-lambda*v[i*n+j])<=tol*scale)||!(Math.abs(ortho-(i==j?1:0))<=tol))return false;}
        }return true;
    }
}
