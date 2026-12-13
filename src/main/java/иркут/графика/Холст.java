package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Холст implements ГрафическийКонтекст {
    private final Изображение image;private Graphics2D graphics;private final java.util.ArrayDeque<Graphics2D> stack=new java.util.ArrayDeque<>();
    public Холст(Изображение image){this.image=java.util.Objects.requireNonNull(image);graphics=image.графический_контекст();сглаживание(true);graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Холст для_изображения(Изображение image){return new Холст(image);}
    
    private Graphics2D g(){if(graphics==null)throw new IllegalStateException("Холст закрыт");return graphics;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изображение(){return image;}
    
    public void закрыть(){close();}
    public void close(){if(graphics!=null){graphics.dispose();graphics=null;}while(!stack.isEmpty())stack.pop().dispose();}
    public void сохранить(){Graphics2D current=g();stack.push(current);graphics=(Graphics2D)current.create();}
    
    public void восстановить(){g();if(stack.isEmpty())throw new IllegalStateException("Нет сохранённого состояния");graphics.dispose();graphics=stack.pop();}
    
    public void сглаживание(boolean enabled){g().setRenderingHint(RenderingHints.KEY_ANTIALIASING,enabled?RenderingHints.VALUE_ANTIALIAS_ON:RenderingHints.VALUE_ANTIALIAS_OFF);g().setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,enabled?RenderingHints.VALUE_TEXT_ANTIALIAS_ON:RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);}
    
    public void непрозрачность(double alpha){if(!(alpha>=0&&alpha<=1))throw new IllegalArgumentException("Непрозрачность 0–1");g().setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,(float)alpha));}
    
    public void перенос(double x,double y){Фигуры.finite(x,y);g().translate(x,y);}
    
    public void масштаб(double x,double y){Фигуры.finite(x,y);if(x==0||y==0)throw new IllegalArgumentException();g().scale(x,y);}
    
    public void поворот(double degrees){Фигуры.finite(degrees);g().rotate(Math.toRadians(degrees%360));}
    
    public void отсечение(Путь path){g().clip(path.shape());}
    
    public void очистить(Цвет color){g();image.залить(color);}
    
    public void контур(Путь path,Перо pen){Graphics2D a=g();a.setPaint(Кисть.awt(pen.цвет()));a.setStroke(pen.stroke());a.draw(path.shape());}
    
    public void заливка(Путь path,Кисть brush){Graphics2D a=g();a.setPaint(brush.paint());a.fill(path.shape());}
    
    public void точка(int x,int y,Цвет c){заливка(Фигуры.прямоугольник(x,y,1,1),Кисть.сплошная(c));}
    
    public void линия(double x0,double y0,double x1,double y1,Цвет c,double width){контур(new Путь().начало(x0,y0).линия(x1,y1),new Перо(c,width));}
    
    public void прямоугольник(double x,double y,double w,double h,Цвет c,double width){контур(Фигуры.прямоугольник(x,y,w,h),new Перо(c,width));}
    
    public void заливка_прямоугольника(double x,double y,double w,double h,Цвет c){заливка(Фигуры.прямоугольник(x,y,w,h),Кисть.сплошная(c));}
    
    public void окружность(double x,double y,double r,Цвет c,double width){контур(Фигуры.окружность(x,y,r),new Перо(c,width));}
    
    public void заливка_окружности(double x,double y,double r,Цвет c){заливка(Фигуры.окружность(x,y,r),Кисть.сплошная(c));}
    
    public void эллипс(double x,double y,double w,double h,Цвет c,double width){контур(Фигуры.эллипс(x,y,w,h),new Перо(c,width));}
    
    public void заливка_эллипса(double x,double y,double w,double h,Цвет c){заливка(Фигуры.эллипс(x,y,w,h),Кисть.сплошная(c));}
    
    public void многоугольник(double[] xy,Цвет c,double width){контур(Фигуры.многоугольник(xy,true),new Перо(c,width));}
    
    public void заливка_многоугольника(double[] xy,Цвет c){заливка(Фигуры.многоугольник(xy,true),Кисть.сплошная(c));}
    
    public void рисовать_изображение(Изображение src,double x,double y,double w,double h){Фигуры.extent(x,y,w,h);Graphics2D a=g();var b=src.копия_awt();AffineTransform t=AffineTransform.getTranslateInstance(x,y);t.scale(w/b.getWidth(),h/b.getHeight());a.drawImage(b,t,null);}
    
    public void текст(String text,double x,double baseline,Шрифт font,Цвет c){Фигуры.finite(x,baseline);Graphics2D a=g();a.setFont(font.awt());a.setPaint(Кисть.awt(c));a.drawString(text,(float)x,(float)baseline);}
    
    public double ширина_текста(String text,Шрифт font){return font.awt().getStringBounds(text,g().getFontRenderContext()).getWidth();}
    
    public void преобразование(МатрицаПреобразования2D матрица){g().transform(матрица.копия());}
    public void рисовать_блок(ТекстовыйБлок блок,double x,double y){Фигуры.finite(x,y);блок.рисовать(g(),x,y);}
}
