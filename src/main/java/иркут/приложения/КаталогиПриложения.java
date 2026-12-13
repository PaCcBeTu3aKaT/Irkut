package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.nio.file.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class КаталогиПриложения {
    private КаталогиПриложения(){}
    private static String id(String s){Objects.requireNonNull(s);if(!s.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}._-]{0,79}")||s.endsWith(".")||s.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?"))throw new IllegalArgumentException("Недопустимый идентификатор приложения");return s;}
    private static Path home(){return Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();}
    private static Path env(String name,Path fallback){String x=System.getenv(name);if(x==null||x.isBlank())return fallback;try{Path p=Path.of(x);return p.isAbsolute()?p.normalize():fallback;}catch(InvalidPathException e){return fallback;}}
    private static Path root(int kind){String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);Path h=home();if(os.startsWith("windows")){Path roaming=env("APPDATA",h.resolve("AppData/Roaming")),local=env("LOCALAPPDATA",h.resolve("AppData/Local"));return kind==0?roaming:local;}if(os.contains("mac")||os.contains("darwin"))return h.resolve(kind==2?"Library/Caches":"Library/Application Support");return switch(kind){case 0->env("XDG_CONFIG_HOME",h.resolve(".config"));case 1->env("XDG_DATA_HOME",h.resolve(".local/share"));default->env("XDG_CACHE_HOME",h.resolve(".cache"));};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String настройки(String app){return root(0).resolve(id(app)).toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String данные(String app){return root(1).resolve(id(app)).toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String кэш(String app){Path p=root(2).resolve(id(app));if(System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows"))p=p.resolve("Cache");return p.toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String домашний(){return home().toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String временный(){return Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize().toString();}
}
