package иркут.математика;

public final class Геометрия {
    private Геометрия() {}
    public static double расстояние(double x1,double y1,double x2,double y2) { return Math.hypot(x2-x1,y2-y1); }
    public static double расстояние(double x1,double y1,double z1,double x2,double y2,double z2) { return Math.hypot(Math.hypot(x2-x1,y2-y1),z2-z1); }
    public static double площадь_круга(double радиус) { if(!(радиус>=0)||!Double.isFinite(радиус)) throw new IllegalArgumentException("Некорректный радиус"); return Math.PI*радиус*радиус; }
    public static double длина_окружности(double радиус) { if(!(радиус>=0)||!Double.isFinite(радиус)) throw new IllegalArgumentException("Некорректный радиус"); return 2*Math.PI*радиус; }
    public static double площадь_треугольника(double ax,double ay,double bx,double by,double cx,double cy) { return Math.abs((bx-ax)*(cy-ay)-(by-ay)*(cx-ax))/2; }
    static double определитель(double[][] a) { double det=1; for(int i=0;i<a.length;i++){int p=i;for(int j=i+1;j<a.length;j++)if(Math.abs(a[j][i])>Math.abs(a[p][i]))p=j;if(a[p][i]==0)return 0;if(p!=i){double[] t=a[i];a[i]=a[p];a[p]=t;det=-det;}double d=a[i][i];det*=d;for(int j=i+1;j<a.length;j++){double k=a[j][i]/d;for(int c=i+1;c<a.length;c++)a[j][c]-=k*a[i][c];}}return det; }
    private static double длина(double x){if(!(x>=0&&Double.isFinite(x)))throw new IllegalArgumentException("Некорректная длина");return x;}
    public static double объём_шара(double r){return (4.0/3)*Math.PI*Math.pow(длина(r),3);}
    public static double площадь_сферы(double r){return 4*Math.PI*Math.pow(длина(r),2);}
    public static double объём_цилиндра(double r,double h){return площадь_круга(r)*длина(h);}
    public static double объём_конуса(double r,double h){return объём_цилиндра(r,h)/3;}
    public static double объём_параллелепипеда(double a,double b,double c){return длина(a)*длина(b)*длина(c);}

    public static double dist(double x1, double y1, double x2, double y2){return расстояние(x1,y1,x2,y2);}
    public static double dist(double x1, double y1, double z1, double x2, double y2, double z2){return расстояние(x1,y1,z1,x2,y2,z2);}
    public static double circleArea(double радиус){return площадь_круга(радиус);}
    public static double circumference(double радиус){return длина_окружности(радиус);}
    public static double triangleArea(double ax, double ay, double bx, double by, double cx, double cy){return площадь_треугольника(ax,ay,bx,by,cx,cy);}
    public static double sphereVol(double r){return объём_шара(r);}
    public static double sphereArea(double r){return площадь_сферы(r);}
    public static double cylinderVol(double r, double h){return объём_цилиндра(r,h);}
    public static double coneVol(double r, double h){return объём_конуса(r,h);}
    public static double boxVol(double a, double b, double c){return объём_параллелепипеда(a,b,c);}
}
