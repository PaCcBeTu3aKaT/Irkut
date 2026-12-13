package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Перо {
    private final Цвет color;private final float width;private final BasicStroke stroke;
    public Перо(Цвет color,double width){this(color,width,"круглый","круглый",null);}
    public Перо(Цвет color,double width,String cap,String join,float[] dash){this.color=java.util.Objects.requireNonNull(color);if(!(width>0&&width<=Float.MAX_VALUE&&(float)width>0))throw new IllegalArgumentException("Толщина");this.width=(float)width;int c=switch(cap){case "круглый","скруглённый","скругленный"->BasicStroke.CAP_ROUND;case "плоский"->BasicStroke.CAP_BUTT;case "квадратный"->BasicStroke.CAP_SQUARE;default->throw new IllegalArgumentException("Окончание линии");};int j=switch(join){case "круглый","скруглённый","скругленный"->BasicStroke.JOIN_ROUND;case "срезанный"->BasicStroke.JOIN_BEVEL;case "острый"->BasicStroke.JOIN_MITER;default->throw new IllegalArgumentException("Соединение линий");};stroke=new BasicStroke(this.width,c,j,10,dash==null?null:dash.clone(),0);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Перо создать(Цвет c,double width){return new Перо(c,width);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Перо штриховое(Цвет c,double width,double dash,double gap){if(!(dash>0&&gap>0&&dash<=Float.MAX_VALUE&&gap<=Float.MAX_VALUE&&(float)dash>0&&(float)gap>0))throw new IllegalArgumentException();return new Перо(c,width,"плоский","круглый",new float[]{(float)dash,(float)gap});}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет(){return color;}
    
    public double толщина(){return width;}
    BasicStroke stroke(){return stroke;}

    public Перо(Цвет color,double width,ОкончаниеЛинии cap,СоединениеЛиний join){this(color,width,cap.имя(),join.имя(),null);}
    public Перо(Цвет color,double width,ОкончаниеЛинии cap,СоединениеЛиний join,float[] dash){this(color,width,cap.имя(),join.имя(),dash);}
}
