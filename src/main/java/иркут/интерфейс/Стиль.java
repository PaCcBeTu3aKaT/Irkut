package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Стиль {
    private final Цвет background,foreground,border; private final double padding,gap,radius,borderWidth,fontSize; private final boolean bold; private final Выравнивание alignment;
    public Стиль(){this(Цвета.ПРОЗРАЧНЫЙ,Цвета.ЧЁРНЫЙ,Цвета.ПРОЗРАЧНЫЙ,0,8,0,0,14,false,Выравнивание.СВЕРХУ_СЛЕВА);}
    private Стиль(Цвет b,Цвет f,Цвет c,double p,double g,double r,double w,double size,boolean bold,Выравнивание a){background=Objects.requireNonNull(b);foreground=Objects.requireNonNull(f);border=Objects.requireNonNull(c);padding=positive(p);gap=positive(g);radius=positive(r);borderWidth=positive(w);fontSize=positive(size);if(size==0)throw new IllegalArgumentException("Размер шрифта");this.bold=bold;alignment=Objects.requireNonNull(a);}
    static double positive(double x){if(!(x>=0&&Double.isFinite(x)))throw new IllegalArgumentException("Неотрицательное конечное число");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет фон(){return background;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет_текста(){return foreground;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет_границы(){return border;}
    public double отступ(){return padding;} public double интервал(){return gap;} public double скругление(){return radius;} public double толщина_границы(){return borderWidth;} public double размер_шрифта(){return fontSize;} public boolean жирный(){return bold;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Выравнивание выравнивание(){return alignment;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_фоном(Цвет x){return new Стиль(x,foreground,border,padding,gap,radius,borderWidth,fontSize,bold,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_цветом_текста(Цвет x){return new Стиль(background,x,border,padding,gap,radius,borderWidth,fontSize,bold,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_границей(Цвет x,double w,double r){return new Стиль(background,foreground,x,padding,gap,r,w,fontSize,bold,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_отступом(double x){return new Стиль(background,foreground,border,x,gap,radius,borderWidth,fontSize,bold,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_интервалом(double x){return new Стиль(background,foreground,border,padding,x,radius,borderWidth,fontSize,bold,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль со_шрифтом(double x,boolean b){return new Стиль(background,foreground,border,padding,gap,radius,borderWidth,x,b,alignment);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Стиль с_выравниванием(Выравнивание x){return new Стиль(background,foreground,border,padding,gap,radius,borderWidth,fontSize,bold,x);}
}
