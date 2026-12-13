package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Кисть {
    private final Paint paint;
    private Кисть(Paint paint){this.paint=paint;}
    static Color awt(Цвет c){return new Color(c.argb8888(),true);}
    Paint paint(){return paint;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Кисть сплошная(Цвет c){return new Кисть(awt(c));}
    
    private static float[] positions(){float[] p=new float[257];for(int i=0;i<p.length;i++)p[i]=i/256f;return p;}
    private static Color[] colors(Градиент gradient){Color[] c=new Color[257];for(int i=0;i<c.length;i++)c[i]=awt(gradient.цвет(i/256.0));return c;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Кисть линейная(double x0,double y0,double x1,double y1,Градиент gradient){Фигуры.finite(x0,y0,x1,y1);return new Кисть(new LinearGradientPaint(new Point2D.Double(x0,y0),new Point2D.Double(x1,y1),positions(),colors(gradient)));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Кисть радиальная(double x,double y,double radius,Градиент gradient){Фигуры.finite(x,y,radius);if(!(radius>0&&radius<=Float.MAX_VALUE&&(float)radius>0))throw new IllegalArgumentException("Радиус");return new Кисть(new RadialGradientPaint(new Point2D.Double(x,y),(float)radius,positions(),colors(gradient)));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Кисть текстурная(Изображение image,double x,double y,double w,double h){Фигуры.extent(x,y,w,h);if(w==0||h==0)throw new IllegalArgumentException();return new Кисть(new TexturePaint(image.копия_awt(),new Rectangle2D.Double(x,y,w,h)));}
    
}
