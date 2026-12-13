package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ИсточникПространственногоЗвука {
    final ТочкаЗвука p,v;final double gain;
    public ИсточникПространственногоЗвука(ТочкаЗвука p,ТочкаЗвука v,double gain){this.p=java.util.Objects.requireNonNull(p);this.v=java.util.Objects.requireNonNull(v);ЗвуковыеЭффекты.finite(gain,0,16);this.gain=gain;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука положение(){return p;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука скорость(){return v;}public double громкость(){return gain;}
}
