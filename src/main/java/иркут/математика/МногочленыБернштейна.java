package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МногочленыБернштейна {
    private МногочленыБернштейна() {}

    public static double значение(Вектор coefficients, double t) {
        if(!(t>=0&&t<=1)||coefficients.size()==0)throw new IllegalArgumentException();double[] a=coefficients.data();for(int n=a.length-1;n>0;n--)for(int i=0;i<n;i++)a[i]=(1-t)*a[i]+t*a[i+1];return a[0];
    }
    public static double evaluate(Вектор coefficients, double t) { return значение(coefficients, t); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор производная(Вектор coefficients) {
        int n=coefficients.size()-1;if(n<0)throw new IllegalArgumentException();if(n==0)return new Вектор(new double[]{0});double[] a=new double[n];for(int i=0;i<n;i++)a[i]=n*(coefficients.get(i+1)-coefficients.get(i));return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор derivative(Вектор coefficients) { return производная(coefficients); }
}
