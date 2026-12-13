package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ГруппаАнимаций {
    private final Map<String,ДорожкаАнимации> дорожки=new LinkedHashMap<>();
    public void добавить(String имя,ДорожкаАнимации дорожка){if(Objects.requireNonNull(имя).isBlank()||Objects.requireNonNull(дорожка).количество()==0||дорожки.size()>=4096||дорожки.putIfAbsent(имя,дорожка)!=null)throw new IllegalArgumentException("Пустая или повторная дорожка, либо лимит");}
    public int количество(){return дорожки.size();}
    public double длительность(){double max=0;for(var d:дорожки.values())max=Math.max(max,d.длительность());return max;}
    public double значение(String имя,double время){var d=дорожки.get(имя);if(d==null)throw new IllegalArgumentException("Нет дорожки");return d.значение(время);}
}
