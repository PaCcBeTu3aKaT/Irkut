package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Многослойная разреженная карта. Отрисовка ограничена видимой областью. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ЧанковаяКарта {
    private final НаборПлиток tiles;
    private final Map<String,ЧанковыйСлой> layers=new LinkedHashMap<>();
    private final int size,limit;
    public ЧанковаяКарта(НаборПлиток набор,int размер_чанка,int максимум_на_слой){
        tiles=Objects.requireNonNull(набор);new ЧанковыйСлой("проверка",размер_чанка,максимум_на_слой);size=размер_чанка;limit=максимум_на_слой;
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public НаборПлиток набор(){return tiles;}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public ЧанковыйСлой добавить_слой(String имя){if(layers.size()>=16||(long)(layers.size()+1)*size*size*limit>32_000_000)throw new IllegalStateException("Бюджет карты");if(layers.containsKey(имя))throw new IllegalArgumentException("Повтор слоя");var layer=new ЧанковыйСлой(имя,size,limit);layers.put(имя,layer);return layer;}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public ЧанковыйСлой слой(String имя){var result=layers.get(имя);if(result==null)throw new NoSuchElementException(имя);return result;}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public List<ЧанковыйСлой> слои(){return List.copyOf(layers.values());}
    public boolean твёрдая_ячейка(int x,int y){for(var l:layers.values()){int id=l.плитка(x,y);if(id!=0&&(l.твёрдый()||tiles.твёрдая(id)))return true;}return false;}
    public void рисовать(Холст холст,Прямоугольник область){Objects.requireNonNull(холст);Objects.requireNonNull(область);for(var l:layers.values())l.draw(холст,tiles,область);}
}
