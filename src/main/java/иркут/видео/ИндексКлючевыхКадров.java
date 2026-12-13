package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ИндексКлючевыхКадров {
 private final List<МеткаВремени> keys;private final МеткаВремени origin;
 public ИндексКлючевыхКадров(МеткаВремени origin,List<МеткаВремени> keys){this.origin=Objects.requireNonNull(origin);if(keys.isEmpty()||keys.size()>1000000)throw new IllegalArgumentException("Размер индекса");var sorted=new TreeSet<МеткаВремени>(keys);this.keys=List.copyOf(sorted);}
 public int количество(){return keys.size();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public МеткаВремени метка(int i){return keys.get(i);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public МеткаВремени начало(){return origin;}
 public double время(int i){return keys.get(i).разность(origin);}
 public int предшествующий(double time){if(!Double.isFinite(time)||time<0)throw new IllegalArgumentException("Время");int a=0,b=keys.size();while(a<b){int m=(a+b)>>>1;if(время(m)<=time)a=m+1;else b=m;}return a-1;}
}
