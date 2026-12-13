package иркут.математика;

public final class Многоугольник {
    private final double[] x,y;
    public Многоугольник(double[] x,double[] y){if(x.length!=y.length||x.length<3)throw new IllegalArgumentException("Не менее трёх вершин");for(int i=0;i<x.length;i++)if(!Double.isFinite(x[i])||!Double.isFinite(y[i]))throw new IllegalArgumentException("Неконечная вершина");this.x=x.clone();this.y=y.clone();}
    public double площадь(){double s=0;for(int i=1;i<x.length-1;i++)s+=(x[i]-x[0])*(y[i+1]-y[0])-(y[i]-y[0])*(x[i+1]-x[0]);return Math.abs(s)/2;}
    public double периметр(){double s=0;for(int i=0;i<x.length;i++){int j=(i+1)%x.length;s+=Math.hypot(x[i]-x[j],y[i]-y[j]);}return s;}

    public double area(){return площадь();}
    public double perimeter(){return периметр();}
}
