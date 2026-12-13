package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Неизменяемое аффинное преобразование. Умножение A на B означает сначала B, затем A. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class МатрицаПреобразования2D {
    private final AffineTransform t;
    public МатрицаПреобразования2D(double a,double b,double c,double d,double x,double y){Фигуры.finite(a,b,c,d,x,y);t=new AffineTransform(a,b,c,d,x,y);}
    private МатрицаПреобразования2D(AffineTransform t){double[] m=new double[6];t.getMatrix(m);Фигуры.finite(m);this.t=t;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МатрицаПреобразования2D единичная(){return new МатрицаПреобразования2D(new AffineTransform());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МатрицаПреобразования2D перенос(double x,double y){return new МатрицаПреобразования2D(1,0,0,1,x,y);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МатрицаПреобразования2D масштаб(double x,double y){return new МатрицаПреобразования2D(x,0,0,y,0,0);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МатрицаПреобразования2D поворот(double градусы){Фигуры.finite(градусы);return new МатрицаПреобразования2D(AffineTransform.getRotateInstance(Math.toRadians(градусы%360)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public МатрицаПреобразования2D умножить(МатрицаПреобразования2D правая){var a=копия();a.concatenate(правая.t);return new МатрицаПреобразования2D(a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public МатрицаПреобразования2D обратная(){try{return new МатрицаПреобразования2D(t.createInverse());}catch(NoninvertibleTransformException e){throw new IllegalArgumentException("Вырожденная матрица",e);}}
    public double определитель(){return t.getDeterminant();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] точка(double x,double y){Фигуры.finite(x,y);double[] p={x,y};t.transform(p,0,p,0,1);Фигуры.finite(p);return p;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] коэффициенты(){double[] a=new double[6];t.getMatrix(a);return a;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Путь применить(Путь путь){var p=new Путь();Shape shape=путь.shape();p.чётность(shape.getPathIterator(null).getWindingRule()==PathIterator.WIND_EVEN_ODD);p.append(t.createTransformedShape(shape));return p;}
    AffineTransform копия(){return new AffineTransform(t);}
}
