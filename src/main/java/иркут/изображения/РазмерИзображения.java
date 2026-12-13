package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class РазмерИзображения {
    private final int w,h;
    public РазмерИзображения(int width,int height){if(width<=0||height<=0)throw new IllegalArgumentException("Размер");Math.multiplyExact(width,height);w=width;h=height;}
    public int ширина(){return w;} 
    public int высота(){return h;} 
    public int площадь(){return w*h;} 
    @Override public boolean equals(Object o){return o instanceof РазмерИзображения s&&w==s.w&&h==s.h;}
    @Override public int hashCode(){return 31*w+h;}
    @Override public String toString(){return w+"×"+h;}
}
