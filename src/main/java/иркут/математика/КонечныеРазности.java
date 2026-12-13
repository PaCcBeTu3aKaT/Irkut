package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КонечныеРазности {
    private КонечныеРазности() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор веса(Вектор nodes, double x, int derivative) {
        int n=nodes.size();if(derivative<0||derivative>=n||!Double.isFinite(x))throw new IllegalArgumentException();double[][] c=new double[n][derivative+1];c[0][0]=1;double c1=1,c4=nodes.get(0)-x;for(int i=1;i<n;i++){int mn=Math.min(i,derivative);double c2=1,c5=c4;c4=nodes.get(i)-x;for(int j=0;j<i;j++){double c3=nodes.get(i)-nodes.get(j);if(c3==0||!Double.isFinite(c3))throw new IllegalArgumentException("Узлы");c2*=c3;if(j==i-1){for(int k=mn;k>=1;k--)c[i][k]=c1*(k*c[i-1][k-1]-c5*c[i-1][k])/c2;c[i][0]=-c1*c5*c[i-1][0]/c2;}for(int k=mn;k>=1;k--)c[j][k]=(c4*c[j][k]-k*c[j][k-1])/c3;c[j][0]=c4*c[j][0]/c3;}c1=c2;}double[] w=new double[n];for(int i=0;i<n;i++){w[i]=c[i][derivative];if(!Double.isFinite(w[i]))throw new ArithmeticException();}return new Вектор(w);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор weights(Вектор nodes, double x, int derivative) { return веса(nodes, x, derivative); }
}
