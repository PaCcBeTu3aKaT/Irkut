package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Выбор варианта плитки по четырём соседям. Биты: север 1, восток 2, юг 4, запад 8. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class Автотайлинг {
    private Автотайлинг(){}
    public static int маска(boolean север,boolean восток,boolean юг,boolean запад){return (север?1:0)|(восток?2:0)|(юг?4:0)|(запад?8:0);}
    private static boolean same(СлойПлиток s,long x,long y,int id){return x>=0&&y>=0&&x<s.ширина()&&y<s.высота()&&s.плитка((int)x,(int)y)==id;}
    public static int маска(СлойПлиток слой,int x,int y,int id){if(id<=0||!слой.в_границах(x,y))throw new IllegalArgumentException("Ячейка или тип");return маска(same(слой,x,(long)y-1,id),same(слой,(long)x+1,y,id),same(слой,x,(long)y+1,id),same(слой,(long)x-1,y,id));}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public static СлойПлиток преобразовать(СлойПлиток слой,int id,int... варианты){
        Objects.requireNonNull(варианты);if(варианты.length!=16||id<=0)throw new IllegalArgumentException("16 вариантов");for(int v:варианты)if(v<=0)throw new IllegalArgumentException("Плитка");
        if((long)слой.ширина()*слой.высота()>8_000_000)throw new IllegalArgumentException("Размер слоя");
        var out=new СлойПлиток(слой.имя(),слой.ширина(),слой.высота());out.видим(слой.видим());out.твёрдый(слой.твёрдый());out.прозрачность(слой.прозрачность());
        for(int y=0;y<слой.высота();y++)for(int x=0;x<слой.ширина();x++){int v=слой.плитка(x,y);out.установить(x,y,v==id?варианты[маска(слой,x,y,id)]:v);}return out;
    }
}
