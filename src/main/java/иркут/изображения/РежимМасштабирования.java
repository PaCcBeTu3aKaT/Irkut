package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public enum РежимМасштабирования { БЛИЖАЙШИЙ("ближайший"), БИЛИНЕЙНЫЙ("билинейный"), БИКУБИЧЕСКИЙ("бикубический"); private final String name; РежимМасштабирования(String name){this.name=name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;} }
