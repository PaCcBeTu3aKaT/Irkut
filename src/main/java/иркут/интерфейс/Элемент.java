package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public abstract class Элемент {
    private String id="",hint=""; private final Свойство<Boolean> visible=Свойство.логическое(true),enabled=Свойство.логическое(true);private double width=-1,height=-1;private Стиль style=new Стиль();private boolean customStyle;private Контейнер parent;
    private final КонтекстноеМеню context=new КонтекстноеМеню();
    protected Элемент(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КонтекстноеМеню контекстное_меню(){return context;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return id;} public void имя(String x){id=Objects.requireNonNull(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String подсказка(){return hint;} public void подсказка(String x){hint=Objects.requireNonNull(x);}
    public boolean видим(){return visible.значение();} public void видим(boolean x){visible.значение(x);}
    public boolean доступен(){return enabled.значение();} public void доступен(boolean x){enabled.значение(x);}
    public boolean активен(){for(Элемент e=this;e!=null;e=e.parent)if(!e.visible.значение()||!e.enabled.значение())return false;return true;}
    public double ширина(){return width;} public double высота(){return height;} public void размер(double w,double h){if(!(w==-1||w>=0&&Double.isFinite(w))||!(h==-1||h>=0&&Double.isFinite(h)))throw new IllegalArgumentException("Размер");width=w;height=h;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль стиль(){return style;} public void стиль(Стиль x){style=Objects.requireNonNull(x);customStyle=true;} public boolean задан_стиль(){return customStyle;}
    final Контейнер parent(){return parent;} final void parent(Контейнер p){parent=p;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Boolean> свойство_видимости(){return visible;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Boolean> свойство_доступности(){return enabled;}
    public void сбросить_стиль(){style=new Стиль();customStyle=false;}
}
