package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Путь {
    private final Path2D.Double path=new Path2D.Double();
    public Путь(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь начало(double x,double y){Фигуры.finite(x,y);path.moveTo(x,y);return this;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь линия(double x,double y){Фигуры.finite(x,y);path.lineTo(x,y);return this;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь квадратичная(double x1,double y1,double x,double y){Фигуры.finite(x1,y1,x,y);path.quadTo(x1,y1,x,y);return this;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь кубическая(double x1,double y1,double x2,double y2,double x,double y){Фигуры.finite(x1,y1,x2,y2,x,y);path.curveTo(x1,y1,x2,y2,x,y);return this;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь замкнуть(){path.closePath();return this;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь чётность(boolean evenOdd){path.setWindingRule(evenOdd?Path2D.WIND_EVEN_ODD:Path2D.WIND_NON_ZERO);return this;}
    
    public boolean содержит(double x,double y){Фигуры.finite(x,y);return path.contains(x,y);}
    
    Shape shape(){return (Shape)path.clone();}
    void append(Shape shape){path.append(shape,false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь копия(){var p=new Путь();p.path.setWindingRule(path.getWindingRule());p.append(path);return p;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public double[] границы(){var b=path.getBounds2D();return new double[]{b.getX(),b.getY(),b.getWidth(),b.getHeight()};}
    private Путь операция(Путь второй,int op){var a=new Area(path);var b=new Area(второй.path);switch(op){case 0->a.add(b);case 1->a.intersect(b);case 2->a.subtract(b);case 3->a.exclusiveOr(b);default->throw new AssertionError();}var p=new Путь();p.append(a);return p;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь объединение(Путь второй){return операция(второй,0);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь пересечение(Путь второй){return операция(второй,1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь вычитание(Путь второй){return операция(второй,2);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Путь симметрическая_разность(Путь второй){return операция(второй,3);}
}
