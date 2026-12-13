package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПредобуславливаниеILU {
    private ПредобуславливаниеILU() {}

    static double[] triangular(int[] ptr,int[] col,double[] lu,double[] b){double[] x=b.clone();for(int i=0;i<x.length;i++)for(int k=ptr[i];k<ptr[i+1]&&col[k]<i;k++)x[i]-=lu[k]*x[col[k]];for(int i=x.length-1;i>=0;i--){double d=0;for(int k=ptr[i];k<ptr[i+1];k++){int j=col[k];if(j==i)d=lu[k];else if(j>i)x[i]-=lu[k]*x[j];}x[i]/=d;if(!Double.isFinite(x[i]))throw new ArithmeticException("ILU: неконечное решение");}return x;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(РазреженнаяМатрица a, Вектор b, int restart, int max, double tol) { if(a.rows()!=a.cols()||a.rows()!=b.size())throw new IllegalArgumentException("Размер");return new ФакторыILU(a).solve(b,restart,max,tol); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(РазреженнаяМатрица a, Вектор b, int restart, int max, double tol) { return решить(a, b, restart, max, tol); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static ФакторыILU пороговый(РазреженнаяМатрица a,double drop,int fill){return new ФакторыILU(a,drop,fill);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static ФакторыILU ilut(РазреженнаяМатрица a,double drop,int fill){return пороговый(a,drop,fill);}
}
