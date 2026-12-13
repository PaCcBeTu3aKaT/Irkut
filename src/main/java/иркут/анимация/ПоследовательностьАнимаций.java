package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ПоследовательностьАнимаций {
    private final List<ДорожкаАнимации> дорожки=new ArrayList<>();
    private double длительность;
    public void добавить(ДорожкаАнимации дорожка){Objects.requireNonNull(дорожка);if(дорожка.длительность()<=0||дорожки.size()>=4096)throw new IllegalArgumentException("Длительность или лимит");double next=Плавность.finite(длительность+дорожка.длительность());if(next==длительность)throw new IllegalArgumentException("Недостаточная точность времени");дорожки.add(дорожка);длительность=next;}
    public int количество(){return дорожки.size();}
    public double длительность(){return длительность;}
    public double значение(double время){Плавность.time(время);if(дорожки.isEmpty())throw new IllegalStateException("Пустая последовательность");double offset=0;for(int i=0;i<дорожки.size();i++){var d=дорожки.get(i);double end=offset+d.длительность();if(время<end||i==дорожки.size()-1)return d.значение(Math.max(0,Math.min(d.длительность(),время-offset)));offset=end;}throw new AssertionError();}
}
