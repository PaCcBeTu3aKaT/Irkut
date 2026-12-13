package иркут.графика;
import иркут.рантайм.IrkutMetadata;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public enum СоединениеЛиний { КРУГЛОЕ("круглый"), СРЕЗАННОЕ("срезанный"), ОСТРОЕ("острый"); private final String name; СоединениеЛиний(String name){this.name=name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;} }
