package иркут.математика;

import иркут.рантайм.IrkutMetadata;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="x:val:nonnull,y:val:nonnull,ширина:val:nonnull,высота:val:nonnull")
public final class Прямоугольник {
    private final double x,y,ширина,высота;
    public Прямоугольник(double x,double y,double ширина,double высота) { if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(ширина)||!Double.isFinite(высота)||ширина<0||высота<0||!Double.isFinite(x+ширина)||!Double.isFinite(y+высота))throw new IllegalArgumentException("Некорректный прямоугольник");this.x=x;this.y=y;this.ширина=ширина;this.высота=высота; }
    public double getX(){return x;} public double getY(){return y;}
    public double getШирина(){return ширина;} public double getВысота(){return высота;}
    public double площадь(){return ширина*высота;}
    public boolean содержит(double px,double py){return px>=x&&px<=x+ширина&&py>=y&&py<=y+высота;}
    public boolean пересекает(Прямоугольник b){return x<=b.x+b.ширина&&b.x<=x+ширина&&y<=b.y+b.высота&&b.y<=y+высота;}

    public double getWidth(){return getШирина();}
    public double getHeight(){return getВысота();}
    public double area(){return площадь();}
    public boolean contains(double px, double py){return содержит(px,py);}
    public boolean intersects(иркут.математика.Прямоугольник b){return пересекает(b);}
}
