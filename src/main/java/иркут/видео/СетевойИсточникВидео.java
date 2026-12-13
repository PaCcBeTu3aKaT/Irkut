package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface СетевойИсточникВидео extends ИсточникПоверхностей { @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ПараметрыСетевогоВидео параметры(); }
