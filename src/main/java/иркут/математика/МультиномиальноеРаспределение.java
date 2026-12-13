package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МультиномиальноеРаспределение {
    private МультиномиальноеРаспределение() {}
private static double lf(int k){double s=0;for(long i=2;i<=k;i++){if((i&4095)==0)Ядро.cancel();s+=Math.log(i);}return s;}
    public static double logProbability(Вектор counts, Вектор probabilities) { int n=counts.size(),total=0;if(probabilities.size()!=n)throw new IllegalArgumentException();double s=0,p=0;boolean zero=false;for(int i=0;i<n;i++){double x=counts.get(i),q=probabilities.get(i);if(!(x>=0&&x<=Integer.MAX_VALUE&&x==(int)x&&q>=0&&q<=1))throw new IllegalArgumentException();int k=(int)x;total=Math.addExact(total,k);p+=q;if(k>0){if(q==0)zero=true;else s+=k*Math.log(q);s-=lf(k);}}if(Math.abs(p-1)>1e-12)throw new IllegalArgumentException();return zero?Double.NEGATIVE_INFINITY:lf(total)+s; }
    public static double логарифм_вероятности(Вектор counts, Вектор probabilities) { return logProbability(counts, probabilities); }
}
