package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class МатериалЗвука {
    final double low,high;
    public МатериалЗвука(double low,double high){ЗвуковыеЭффекты.finite(low,0,1);ЗвуковыеЭффекты.finite(high,0,1);this.low=low;this.high=high;}
    public double отражение_низких(){return Math.sqrt(1-low);}public double отражение_высоких(){return Math.sqrt(1-high);}
}
