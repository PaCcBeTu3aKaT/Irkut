package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class СлушательЗвука {
    final ТочкаЗвука p,v,forward,left,up;
    public СлушательЗвука(ТочкаЗвука p,ТочкаЗвука v,ТочкаЗвука forward,ТочкаЗвука up){this.p=java.util.Objects.requireNonNull(p);this.v=java.util.Objects.requireNonNull(v);this.forward=forward.нормировать();left=up.нормировать().векторное(this.forward).нормировать();this.up=this.forward.векторное(left).нормировать();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука положение(){return p;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука скорость(){return v;}
}
