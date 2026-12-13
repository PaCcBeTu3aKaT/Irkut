package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.nio.file.Path;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class ФайловыйДиалог {
    private final РежимФайловогоДиалога mode;private final String title,dir,name;private final List<ФильтрФайлов> filters;
    public ФайловыйДиалог(РежимФайловогоДиалога mode,String title){this(mode,title,"","",List.of());}
    private ФайловыйДиалог(РежимФайловогоДиалога mode,String title,String dir,String name,List<ФильтрФайлов> filters){this.mode=Objects.requireNonNull(mode);this.title=Objects.requireNonNull(title);this.dir=Objects.requireNonNull(dir);this.name=Objects.requireNonNull(name);if(!dir.isEmpty())Path.of(dir);if(!name.isEmpty()&&(mode==РежимФайловогоДиалога.КАТАЛОГ||name.indexOf('/')>=0||name.indexOf('\\')>=0||name.equals(".")||name.equals("..")||name.indexOf('\0')>=0))throw new IllegalArgumentException("Начальное имя файла");this.filters=List.copyOf(filters);if(mode==РежимФайловогоДиалога.КАТАЛОГ&&!filters.isEmpty())throw new IllegalArgumentException("Фильтры каталога не поддерживаются");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ФайловыйДиалог открыть(String title){return new ФайловыйДиалог(РежимФайловогоДиалога.ОТКРЫТЬ,title);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ФайловыйДиалог открыть_несколько(String title){return new ФайловыйДиалог(РежимФайловогоДиалога.ОТКРЫТЬ_НЕСКОЛЬКО,title);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ФайловыйДиалог сохранить(String title){return new ФайловыйДиалог(РежимФайловогоДиалога.СОХРАНИТЬ,title);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ФайловыйДиалог каталог(String title){return new ФайловыйДиалог(РежимФайловогоДиалога.КАТАЛОГ,title);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФайловыйДиалог с_каталогом(String path){return new ФайловыйДиалог(mode,title,path,name,filters);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФайловыйДиалог с_именем(String filename){return new ФайловыйДиалог(mode,title,dir,filename,filters);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФайловыйДиалог с_фильтром(ФильтрФайлов filter){var a=new ArrayList<>(filters);a.add(Objects.requireNonNull(filter));return new ФайловыйДиалог(mode,title,dir,name,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РежимФайловогоДиалога режим(){return mode;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String заголовок(){return title;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String начальный_каталог(){return dir;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String начальное_имя(){return name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<ФильтрФайлов> фильтры(){return filters;}
}
