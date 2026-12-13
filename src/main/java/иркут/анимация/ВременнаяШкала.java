package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ВременнаяШкала {
    private final Map<String,ДорожкаАнимации> numbers;private final Map<String,ЦветоваяДорожка> colors;
    public ВременнаяШкала(){this(Map.of(),Map.of());}
    private ВременнаяШкала(Map<String,ДорожкаАнимации> n,Map<String,ЦветоваяДорожка> c){numbers=Collections.unmodifiableMap(new LinkedHashMap<>(n));colors=Collections.unmodifiableMap(new LinkedHashMap<>(c));}
    private static String name(String name){if(Objects.requireNonNull(name).isBlank())throw new IllegalArgumentException("Пустое имя свойства");return switch(name){case "х"->"х";case "у"->"у";case "масштаб_х"->"масштаб_х";case "масштаб_у"->"масштаб_у";case "поворот"->"поворот";case "непрозрачность"->"непрозрачность";case "цвет"->"цвет";default->name;};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ВременнаяШкала создать(){return new ВременнаяШкала();} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВременнаяШкала с_дорожкой(String name,ДорожкаАнимации track){name=name(name);if(track.количество()==0||colors.containsKey(name))throw new IllegalArgumentException("Пустая дорожка или конфликт типа");var n=new LinkedHashMap<>(numbers);n.put(name,track);return new ВременнаяШкала(n,colors);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВременнаяШкала с_цветом(String name,ЦветоваяДорожка track){name=name(name);if(track.количество()==0||numbers.containsKey(name))throw new IllegalArgumentException("Пустая дорожка или конфликт типа");var c=new LinkedHashMap<>(colors);c.put(name,track);return new ВременнаяШкала(numbers,c);}
    
    public double длительность(){double t=0;for(var v:numbers.values())t=Math.max(t,v.длительность());for(var v:colors.values())t=Math.max(t,v.длительность());return t;} 
    public int количество(){return numbers.size()+colors.size();} 
    public boolean содержит(String name){name=name(name);return numbers.containsKey(name)||colors.containsKey(name);} 
    public double число(String name,double time){var t=numbers.get(name(name));if(t==null)throw new IllegalArgumentException("Нет числового свойства: "+name);return t.значение(time);} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет(String name,double time){var t=colors.get(name(name));if(t==null)throw new IllegalArgumentException("Нет цветового свойства: "+name);return t.значение(time);} 


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВременнаяШкала с_дорожкой(СвойствоАнимации name,ДорожкаАнимации track){return с_дорожкой(name.имя(),track);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВременнаяШкала с_цветом(СвойствоАнимации name,ЦветоваяДорожка track){return с_цветом(name.имя(),track);}
    public double число(СвойствоАнимации name,double time){return число(name.имя(),time);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет(СвойствоАнимации name,double time){return цвет(name.имя(),time);}
    public boolean содержит(СвойствоАнимации name){return содержит(name.имя());}
    boolean одинаковые_свойства(ВременнаяШкала другая){return numbers.keySet().equals(другая.numbers.keySet())&&colors.keySet().equals(другая.colors.keySet());}
}
