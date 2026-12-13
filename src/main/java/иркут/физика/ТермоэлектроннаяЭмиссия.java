package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ТермоэлектроннаяЭмиссия {
    private ТермоэлектроннаяЭмиссия() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double плотность_тока(double temperature, double workEv, double richardson) {
        finite(temperature,workEv,richardson);require(temperature>0&&workEv>=0&&richardson>=0);if(richardson==0)return 0;return Math.exp(Math.log(richardson)+2*Math.log(temperature)-workEv/(8.617333262145e-5*temperature));
    }
    public static double currentDensity(double temperature, double workEv, double richardson) { return плотность_тока(temperature, workEv, richardson); }

}
