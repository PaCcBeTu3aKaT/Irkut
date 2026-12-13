package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Рисование {
    private Рисование(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение создать(int w,int h,Цвет background){return Изображение.создать(w,h,background);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение градиент(int w,int h,Градиент gradient,boolean horizontal){Изображение out=new Изображение(w,h);int n=horizontal?w:h;Цвет[] colors=new Цвет[n];for(int i=0;i<n;i++)colors[i]=gradient.цвет(n==1?0:i/(n-1.0));for(int y=0;y<h;y++)for(int x=0;x<w;x++)out.установить_пиксель(x,y,colors[horizontal?x:y]);return out;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение маска(Изображение source,Путь path){Изображение mask=new Изображение(source.ширина(),source.высота());Холст c=new Холст(mask);try{c.заливка(path,Кисть.сплошная(Цвета.БЕЛЫЙ));}finally{c.close();}return ПреобразованияИзображений.маска(source,mask);}
    
}
