package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Программное аддитивное освещение в линейном RGB. Без теней и нормалей. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class Освещение2D {
    private final List<ИсточникСвета2D> lights=new ArrayList<>();private double ambient;
    public Освещение2D(double фон){фон(фон);}
    public void фон(double значение){if(!Double.isFinite(значение)||значение<0||значение>1)throw new IllegalArgumentException("Фоновый свет");ambient=значение;}
    public void добавить(ИсточникСвета2D свет){if(lights.size()>=64)throw new IllegalStateException("Лимит источников");lights.add(Objects.requireNonNull(свет));}
    public void очистить(){lights.clear();}
    private static double linear(int c){double v=c/255.0;return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);}
    private static int encode(double v){v=Math.min(1,Math.max(0,v));return (int)Math.round(255*(v<=.0031308?v*12.92:1.055*Math.pow(v,1/2.4)-.055));}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public Изображение применить(Изображение исходное){
        int w=исходное.ширина(),h=исходное.высота();if((long)w*h>4_000_000||(long)w*h*Math.max(1,lights.size())>64_000_000)throw new IllegalArgumentException("Бюджет освещения");int[] data=исходное.в_argb();
        double[][] rgb=new double[lights.size()][3];for(int i=0;i<lights.size();i++){Цвет c=lights.get(i).цвет();double a=c.альфа()/255.0;rgb[i]=new double[]{linear(c.красный())*a,linear(c.зелёный())*a,linear(c.синий())*a};}
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){double r=ambient,g=ambient,b=ambient;for(int i=0;i<lights.size();i++){double k=lights.get(i).вклад(x+.5,y+.5);r+=k*rgb[i][0];g+=k*rgb[i][1];b+=k*rgb[i][2];}int p=data[y*w+x];data[y*w+x]=(p&0xff000000)|(encode(linear(p>>>16&255)*r)<<16)|(encode(linear(p>>>8&255)*g)<<8)|encode(linear(p&255)*b);}
        return Изображение.из_argb(w,h,data);
    }
}
