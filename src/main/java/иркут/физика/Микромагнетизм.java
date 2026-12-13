package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class Микромагнетизм {
    private Микромагнетизм() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double обменная_энергия(Матрица magnetization, double exchange) {
        finite(exchange);require(exchange>=0&&magnetization.cols()==3);finite(magnetization.data());double s=0;int n=magnetization.rows();for(int i=0;i<n;i++)for(int k=0;k<3;k++){double q=magnetization.get((i+1)%n,k)-magnetization.get(i,k);s+=q*q;}return .5*exchange*s;
    }
    public static double exchangeEnergy(Матрица magnetization, double exchange) { return обменная_энергия(magnetization, exchange); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица обменное_поле(Матрица magnetization, double exchange) {
        finite(exchange);require(exchange>=0&&magnetization.cols()==3);finite(magnetization.data());int n=magnetization.rows();double[] out=new double[3*n];for(int i=0;i<n;i++)for(int k=0;k<3;k++){double q=magnetization.get(i,k);out[3*i+k]=exchange*((magnetization.get((i+1)%n,k)-q)+(magnetization.get((i+n-1)%n,k)-q));}return new Матрица(n,3,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица exchangeField(Матрица magnetization, double exchange) { return обменное_поле(magnetization, exchange); }

}
