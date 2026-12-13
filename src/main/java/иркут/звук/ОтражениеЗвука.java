package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ОтражениеЗвука {
    final double distance,low,high;final int order;
    ОтражениеЗвука(double d,double l,double h,int order){distance=d;low=l;high=h;this.order=order;}
    public double расстояние(){return distance;}public double задержка(double c){ЗвуковыеЭффекты.finite(c,1,10000);return distance/c;}public double низкие(){return low;}public double высокие(){return high;}public int порядок(){return order;}
}
