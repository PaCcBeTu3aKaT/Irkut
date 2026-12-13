package иркут.игры.физика;

import иркут.игры.Прямоугольник;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;

/**
 * Неизменяемое описание формы коллизии двумерного тела (круг, осевой прямоугольник или выпуклый многоугольник).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class ФормаКоллизии {
    private final boolean круг;
    private final double радиус;
    private final double ширина;
    private final double высота;
    private final double смещение_х;
    private final double смещение_у;
    private final double[] polygon;

    private ФормаКоллизии(boolean круг, double радиус, double ширина, double высота, double смещение_х, double смещение_у) {
        this(круг,радиус,ширина,высота,смещение_х,смещение_у,null);
    }

    private ФормаКоллизии(boolean круг,double радиус,double ширина,double высота,double смещение_х,double смещение_у,double[] polygon) {
        this.polygon=polygon;
        if (!Double.isFinite(смещение_х) || !Double.isFinite(смещение_у)) {
            throw new IllegalArgumentException("Неконечное смещение формы");
        }
        this.круг = круг;
        this.радиус = радиус;
        this.ширина = ширина;
        this.высота = высота;
        this.смещение_х = смещение_х;
        this.смещение_у = смещение_у;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФормаКоллизии круг(double радиус) {
        return круг(радиус, 0.0, 0.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФормаКоллизии круг(double радиус, double смещение_х, double смещение_у) {
        if (!Double.isFinite(радиус) || радиус <= 0.0) {
            throw new IllegalArgumentException("Радиус круга должен быть > 0: " + радиус);
        }
        return new ФормаКоллизии(true, радиус, радиус * 2.0, радиус * 2.0, смещение_х, смещение_у);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФормаКоллизии коробка(double ширина, double высота) {
        return коробка(ширина, высота, 0.0, 0.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФормаКоллизии коробка(double ширина, double высота, double смещение_х, double смещение_у) {
        if (!Double.isFinite(ширина) || ширина <= 0.0 || !Double.isFinite(высота) || высота <= 0.0) {
            throw new IllegalArgumentException("Размеры коробки должны быть > 0: " + ширина + "x" + высота);
        }
        return new ФормаКоллизии(false, 0.0, ширина, высота, смещение_х, смещение_у);
    }

    public boolean это_круг() {
        return круг;
    }

    public boolean это_коробка() {
        return !круг && polygon==null;
    }

    /** Строго выпуклый многоугольник, вершины в порядке обхода. Координаты относительно тела. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static ФормаКоллизии многоугольник(double... координаты) {
        if(координаты.length<6||координаты.length>128||координаты.length%2!=0)throw new IllegalArgumentException("От 3 до 64 вершин");
        double[] p=координаты.clone();double minX=p[0],maxX=p[0],minY=p[1],maxY=p[1];
        for(int i=0;i<p.length;i+=2){if(!Double.isFinite(p[i])||!Double.isFinite(p[i+1])||Math.abs(p[i])>1e12||Math.abs(p[i+1])>1e12)throw new IllegalArgumentException("Координаты");minX=Math.min(minX,p[i]);maxX=Math.max(maxX,p[i]);minY=Math.min(minY,p[i+1]);maxY=Math.max(maxY,p[i+1]);}
        double w=maxX-minX,h=maxY-minY;if(w<=0||h<=0)throw new IllegalArgumentException("Вырожденный многоугольник");double cx=minX+w/2,cy=minY+h/2;
        for(int i=0;i<p.length;i+=2){p[i]-=cx;p[i+1]-=cy;}
        double orientation=0;
        for(int i=0;i<p.length;i+=2){int j=(i+2)%p.length;double dx=p[j]-p[i],dy=p[j+1]-p[i+1];for(int k=0;k<p.length;k+=2){if(k==i||k==j)continue;double cross=dx*(p[k+1]-p[i+1])-dy*(p[k]-p[i]);if(cross==0||!Double.isFinite(cross)||orientation!=0&&Math.signum(cross)!=orientation)throw new IllegalArgumentException("Невыпуклый или вырожденный многоугольник");orientation=Math.signum(cross);}}
        if(orientation<0)for(int i=0,j=p.length-2;i<j;i+=2,j-=2){double x=p[i],y=p[i+1];p[i]=p[j];p[i+1]=p[j+1];p[j]=x;p[j+1]=y;}
        return new ФормаКоллизии(false,0,w,h,cx,cy,p);
    }
    public boolean многоугольник_ли(){return polygon!=null;}
    /** Вершины относительно центра ограничивающего прямоугольника. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] вершины(){return polygon==null?new double[0]:polygon.clone();}
    double[] polygon(){return polygon;}
    public double радиус() {
        return радиус;
    }

    public double ширина() {
        return ширина;
    }

    public double высота() {
        return высота;
    }

    public double смещение_х() {
        return смещение_х;
    }

    public double смещение_у() {
        return смещение_у;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 смещение() {
        return new Вектор2((float) смещение_х, (float) смещение_у);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник границы(double позиция_х, double позиция_у) {
        double сх = позиция_х + смещение_х;
        double су = позиция_у + смещение_у;
        return Прямоугольник.из_центра(сх, су, ширина, высота);
    }

    public double площадь() {
        if(polygon!=null){double area=0;for(int i=0;i<polygon.length;i+=2){int j=(i+2)%polygon.length;area+=polygon[i]*polygon[j+1]-polygon[i+1]*polygon[j];}return area/2;}
        return круг ? Math.PI * радиус * радиус : ширина * высота;
    }

    public boolean содержит_точку(double позиция_х, double позиция_у, double точка_х, double точка_у) {
        double сх = позиция_х + смещение_х;
        double су = позиция_у + смещение_у;
        if (круг) {
            double dx = точка_х - сх;
            double dy = точка_у - су;
            return dx * dx + dy * dy <= радиус * радиус + 1e-9;
        }
        if(polygon!=null){double x=точка_х-сх,y=точка_у-су;for(int i=0;i<polygon.length;i+=2){int j=(i+2)%polygon.length;if((polygon[j]-polygon[i])*(y-polygon[i+1])-(polygon[j+1]-polygon[i+1])*(x-polygon[i])<0)return false;}return true;}
        double hw = ширина * 0.5;
        double hh = высота * 0.5;
        return точка_х >= сх - hw && точка_х <= сх + hw && точка_у >= су - hh && точка_у <= су + hh;
    }
}
