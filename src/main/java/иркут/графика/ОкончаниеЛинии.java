package иркут.графика;
import иркут.рантайм.IrkutMetadata;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public enum ОкончаниеЛинии { КРУГЛОЕ("круглый"), ПЛОСКОЕ("плоский"), КВАДРАТНОЕ("квадратный"); private final String name; ОкончаниеЛинии(String name){this.name=name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;} }
