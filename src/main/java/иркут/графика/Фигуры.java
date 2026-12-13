package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Фигуры {
    private Фигуры(){}
    static void finite(double... a){for(double q:a)if(!Double.isFinite(q))throw new IllegalArgumentException("Неконечная координата");}
    static void extent(double x,double y,double w,double h){finite(x,y,w,h);if(w<0||h<0)throw new IllegalArgumentException("Размер фигуры");}
    private static Путь of(Shape s){Путь p=new Путь();p.append(s);return p;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь прямоугольник(double x,double y,double w,double h){extent(x,y,w,h);return of(new Rectangle2D.Double(x,y,w,h));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь эллипс(double x,double y,double w,double h){extent(x,y,w,h);return of(new Ellipse2D.Double(x,y,w,h));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь окружность(double x,double y,double r){finite(x,y,r);if(r<0)throw new IllegalArgumentException();return эллипс(x-r,y-r,2*r,2*r);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь скруглённый(double x,double y,double w,double h,double radius){extent(x,y,w,h);finite(radius);if(radius<0)throw new IllegalArgumentException();return of(new RoundRectangle2D.Double(x,y,w,h,Math.min(w,2*radius),Math.min(h,2*radius)));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь дуга(double x,double y,double w,double h,double start,double sweep,boolean sector){extent(x,y,w,h);finite(start,sweep);return of(new Arc2D.Double(x,y,w,h,-start,-sweep,sector?Arc2D.PIE:Arc2D.OPEN));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь многоугольник(double[] xy,boolean closed){if(xy.length<4||xy.length%2!=0||(closed&&xy.length<6))throw new IllegalArgumentException("Координаты x,y");Путь p=new Путь().начало(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.линия(xy[i],xy[i+1]);if(closed)p.замкнуть();return p;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Путь звезда(double x,double y,double outer,double inner,int points){finite(x,y,outer,inner);if(!(outer>0&&inner>0&&inner<=outer)||points<3||points>100000)throw new IllegalArgumentException();Путь p=new Путь();for(int i=0;i<2*points;i++){double a=Math.PI*i/points-Math.PI/2,r=i%2==0?outer:inner,px=x+r*Math.cos(a),py=y+r*Math.sin(a);if(i==0)p.начало(px,py);else p.линия(px,py);}return p.замкнуть();}
    
}
