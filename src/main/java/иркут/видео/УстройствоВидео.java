package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class УстройствоВидео {
 private final String name,path;public УстройствоВидео(String name,String path){if(!java.util.Set.of("vaapi","d3d11va","cuda","qsv","vulkan").contains(name)||path==null||path.length()>1024)throw new IllegalArgumentException("Устройство");this.name=name;this.path=path;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String технология(){return name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String путь(){return path;}
}
