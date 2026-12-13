package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class ФильтрФайлов {
    private final String name; private final List<String> patterns;
    public ФильтрФайлов(String name,List<String> patterns){this.name=Objects.requireNonNull(name);if(name.isBlank())throw new IllegalArgumentException("Пустое название фильтра");this.patterns=List.copyOf(patterns);if(this.patterns.isEmpty())throw new IllegalArgumentException("Нет шаблонов");for(String p:this.patterns)if(p.isBlank()||p.indexOf('/')>=0||p.indexOf('\\')>=0||p.indexOf('\0')>=0)throw new IllegalArgumentException("Шаблон имени файла");}
    public ФильтрФайлов(String name,String pattern){this(name,List.of(pattern));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String название(){return name;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<String> шаблоны(){return patterns;}
}
