package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ВозможностиВидео {
 private final java.util.List<String> modes; public ВозможностиВидео(java.util.List<String> modes){this.modes=java.util.List.copyOf(modes);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public java.util.List<String> объявленные_бэкенды(){return modes;} public boolean объявлен(String name){return modes.contains(name);}
}
