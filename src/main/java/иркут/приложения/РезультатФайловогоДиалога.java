package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.nio.file.Path;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class РезультатФайловогоДиалога {
    private final List<String> paths;
    public РезультатФайловогоДиалога(List<String> paths){var p=new ArrayList<String>();for(String s:List.copyOf(paths)){if(s.isEmpty())throw new IllegalArgumentException("Пустой путь");p.add(Path.of(s).toAbsolutePath().normalize().toString());}this.paths=List.copyOf(p);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static РезультатФайловогоДиалога отмена(){return new РезультатФайловогоДиалога(List.of());}
    public boolean выбран(){return !paths.isEmpty();}public int количество(){return paths.size();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<String> пути(){return paths;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String путь(){if(paths.size()!=1)throw new IllegalStateException("Требуется ровно один выбранный путь");return paths.get(0);}
}
