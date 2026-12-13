package иркут.математика;

public final class Окружность {
    private final double x,y,радиус;
    public Окружность(double x,double y,double радиус){if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(радиус)||радиус<0)throw new IllegalArgumentException("Некорректная окружность");this.x=x;this.y=y;this.радиус=радиус;}
    public double getX(){return x;} public double getY(){return y;} public double getРадиус(){return радиус;}
    public double площадь(){return Геометрия.площадь_круга(радиус);}
    public boolean содержит(double px,double py){return Math.hypot(px-x,py-y)<=радиус;}
    public boolean пересекает(Окружность b){double distance=Math.hypot(b.x-x,b.y-y),sum=радиус+b.радиус;if(Double.isInfinite(distance)&&Double.isInfinite(sum)){java.math.BigDecimal dx=new java.math.BigDecimal(b.x).subtract(new java.math.BigDecimal(x)),dy=new java.math.BigDecimal(b.y).subtract(new java.math.BigDecimal(y)),r=new java.math.BigDecimal(радиус).add(new java.math.BigDecimal(b.радиус));return dx.multiply(dx).add(dy.multiply(dy)).compareTo(r.multiply(r))<=0;}return distance<=sum;}
    public boolean пересекает(Прямоугольник b){return содержит(Математика.ограничить(x,b.getX(),b.getX()+b.getШирина()),Математика.ограничить(y,b.getY(),b.getY()+b.getВысота()));}

    public double getRadius(){return getРадиус();}
    public double area(){return площадь();}
    public boolean contains(double px, double py){return содержит(px,py);}
    public boolean intersects(иркут.математика.Окружность b){return пересекает(b);}
    public boolean intersects(иркут.математика.Прямоугольник b){return пересекает(b);}
}
