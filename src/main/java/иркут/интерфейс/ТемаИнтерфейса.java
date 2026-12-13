package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Неизменяемая тема окна. Явный стиль элемента имеет приоритет над правилами темы. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ТемаИнтерфейса {
    public static final ТемаИнтерфейса СИСТЕМНАЯ = new ТемаИнтерфейса(true, Цвета.БЕЛЫЙ, Цвета.ЧЁРНЫЙ, Цвет.из_hex("#3565BE"), Map.of());
    public static final ТемаИнтерфейса СВЕТЛАЯ = new ТемаИнтерфейса(Цвет.из_hex("#F4F5F7"), Цвет.из_hex("#20242C"), Цвет.из_hex("#3565BE"));
    public static final ТемаИнтерфейса ТЁМНАЯ = new ТемаИнтерфейса(Цвет.из_hex("#252932"), Цвет.из_hex("#E3E6EB"), Цвет.из_hex("#7395DB"));
    private final boolean system;
    private final Цвет background, text, accent;
    private final Map<String,Стиль> rules;
    public ТемаИнтерфейса(Цвет фон, Цвет текст, Цвет акцент) {this(false,фон,текст,акцент,Map.of());}
    private ТемаИнтерфейса(boolean s, Цвет b, Цвет t, Цвет a, Map<String,Стиль> r) {
        system=s; background=Objects.requireNonNull(b); text=Objects.requireNonNull(t); accent=Objects.requireNonNull(a); rules=Map.copyOf(r);
        if(b.альфа()!=255||t.альфа()!=255||a.альфа()!=255)throw new IllegalArgumentException("Цвета темы должны быть непрозрачными");
    }
    public boolean системная(){return system;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет фон(){return background;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет_текста(){return text;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет акцент(){return accent;}
    /** Правило по простому имени класса; учитываются также родительские классы. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТемаИнтерфейса с_правилом(String тип, Стиль стиль){if(Objects.requireNonNull(тип).isBlank()||тип.length()>256)throw new IllegalArgumentException("Имя типа");var copy=new HashMap<>(rules);copy.put(тип,Objects.requireNonNull(стиль));if(copy.size()>4096)throw new IllegalArgumentException("Слишком много правил темы");return new ТемаИнтерфейса(system,background,text,accent,copy);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Map<String,Стиль> правила(){return rules;}
    public boolean имеет_правило(Элемент элемент){return rule(элемент)!=null;}
    private Стиль rule(Элемент e){for(Class<?> c=Objects.requireNonNull(e).getClass();c!=null&&Элемент.class.isAssignableFrom(c);c=c.getSuperclass()){Стиль s=rules.get(c.getSimpleName());if(s!=null)return s;}return null;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль стиль_элемента(Элемент элемент){if(элемент.задан_стиль())return элемент.стиль();Стиль s=rule(элемент);return s==null?элемент.стиль():s;}
}
