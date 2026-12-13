package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ОбластьИзображения {
    private final int x,y,w,h;
    public ОбластьИзображения(int x,int y,int width,int height){if(width<=0||height<=0)throw new IllegalArgumentException("Область");Math.addExact(x,width);Math.addExact(y,height);this.x=x;this.y=y;w=width;h=height;}
    private int x(){return x;} private int y(){return y;}
    public int ширина(){return w;} 
    public int высота(){return h;} 
    public boolean содержит(int px,int py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    

    public int х(){return x();} public int у(){return y();}
}
