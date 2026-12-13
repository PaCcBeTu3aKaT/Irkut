package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ДиффузияНернстаПланка {
    private ДиффузияНернстаПланка() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double поток(double left, double right, double dimensionlessPotentialDifference, double diffusivity, double dx) {
        finite(left,right,dimensionlessPotentialDifference,diffusivity,dx);require(left>=0&&right>=0&&diffusivity>=0&&dx>0);double z=dimensionlessPotentialDifference;return diffusivity/dx*(left*bernoulli(z)-right*bernoulli(-z));
    }
    public static double flux(double left, double right, double dimensionlessPotentialDifference, double diffusivity, double dx) { return поток(left, right, dimensionlessPotentialDifference, diffusivity, dx); }
    private static double bernoulli(double x){if(Math.abs(x)<1e-5)return 1-x/2+x*x/12;if(x>700)return 0;return x/Math.expm1(x);}

}
