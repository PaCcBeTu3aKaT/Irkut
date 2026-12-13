package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class КвантоваяЭнтропия {
    private КвантоваяЭнтропия() {}

    public static double entropy(Вектор probabilities) { double sum=0,s=0;for(double x:probabilities.data()){if(!(x>=0&&x<=1))throw new IllegalArgumentException();sum+=x;if(x>0)s-=x*Math.log(x);}if(Math.abs(sum-1)>1e-10)throw new IllegalArgumentException();return s; }
    public static double энтропия(Вектор probabilities) { return entropy(probabilities); }
    public static double entanglement(Матрица amplitudes, double tolerance, int sweeps) { Матрица g=amplitudes.mul(amplitudes.T());double tr=0;for(int i=0;i<g.rows();i++)tr+=g.get(i,i);if(!(tr>0&&Double.isFinite(tr)))throw new IllegalArgumentException();Матрица eig=СимметричныйСпектр.diagonalize(g.mul(1/tr),tolerance,sweeps);double[] p=new double[g.rows()];for(int i=0;i<p.length;i++){double x=eig.get(0,i);if(x < -tolerance)throw new ArithmeticException();p[i]=Math.max(0,Math.min(1,x));}return entropy(new Вектор(p)); }
    public static double запутанность(Матрица amplitudes, double tolerance, int sweeps) { return entanglement(amplitudes, tolerance, sweeps); }
}
