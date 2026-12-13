package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class РезонаторГельмгольца {
    private РезонаторГельмгольца() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double частота(double speed, double neckArea, double volume, double effectiveLength) {
        finite(speed,neckArea,volume,effectiveLength);require(speed>0&&neckArea>0&&volume>0&&effectiveLength>0);return speed/(2*Math.PI)*Math.sqrt(neckArea/volume/effectiveLength);
    }
    public static double frequency(double speed, double neckArea, double volume, double effectiveLength) { return частота(speed, neckArea, volume, effectiveLength); }

}
