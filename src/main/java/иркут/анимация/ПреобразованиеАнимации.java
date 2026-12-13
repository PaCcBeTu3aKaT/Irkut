package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.изображения.Изображение;
import иркут.графика.Холст;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ПреобразованиеАнимации {
    private final double x,y,sx,sy,rotation,opacity;
    public ПреобразованиеАнимации(double x,double y,double sx,double sy,double rotation,double opacity){this.x=Плавность.finite(x);this.y=Плавность.finite(y);this.sx=Плавность.finite(sx);this.sy=Плавность.finite(sy);if(sx==0||sy==0)throw new IllegalArgumentException("Нулевой масштаб");this.rotation=Плавность.finite(rotation);this.opacity=Плавность.unit(opacity);}
    private double x(){return x;} private double y(){return y;} private double масштаб_x(){return sx;} private double scaleX(){return масштаб_x();} private double масштаб_y(){return sy;} private double scaleY(){return масштаб_y();} public double поворот(){return rotation;}  public double непрозрачность(){return opacity;} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ПреобразованиеАнимации единичное(){return new ПреобразованиеАнимации(0,0,1,1,0,1);} 
    public void применить(Холст canvas){canvas.перенос(x,y);canvas.поворот(rotation);canvas.масштаб(sx,sy);canvas.непрозрачность(opacity);} 
    public void рисовать(Холст canvas,Изображение image,double width,double height){canvas.сохранить();try{применить(canvas);canvas.рисовать_изображение(image,0,0,width,height);}finally{canvas.восстановить();}} 


    public double х(){return x();} public double у(){return y();} public double масштаб_х(){return scaleX();} public double масштаб_у(){return scaleY();}
}
