package иркут.физика;

public final class Гидродинамика {
    private Гидродинамика(){}
    public static double давление(double плотность,double g,double глубина){return Физика.неотрицательное(плотность)*Физика.неотрицательное(g)*Физика.неотрицательное(глубина);}
    public static double сила_архимеда(double плотность,double g,double объём){return Физика.неотрицательное(плотность)*Физика.неотрицательное(g)*Физика.неотрицательное(объём);}
    public static double расход(double площадь,double скорость){return Физика.неотрицательное(площадь)*Физика.конечное(скорость);}
    public static double рейнольдс(double плотность,double скорость,double длина,double вязкость){return Физика.неотрицательное(плотность)*Math.abs(Физика.конечное(скорость))*Физика.положительное(длина)/Физика.положительное(вязкость);}
    public static double сопротивление(double плотность,double скорость,double площадь,double коэффициент){return 0.5*Физика.неотрицательное(плотность)*Math.pow(Физика.конечное(скорость),2)*Физика.неотрицательное(площадь)*Физика.неотрицательное(коэффициент);}


    public static double pressure(double плотность, double g, double глубина){return давление(плотность,g,глубина);}
    public static double buoyancy(double плотность, double g, double объём){return сила_архимеда(плотность,g,объём);}
    public static double flow(double площадь, double скорость){return расход(площадь,скорость);}
    public static double reynolds(double плотность, double скорость, double длина, double вязкость){return рейнольдс(плотность,скорость,длина,вязкость);}
    public static double drag(double плотность, double скорость, double площадь, double коэффициент){return сопротивление(плотность,скорость,площадь,коэффициент);}

    public static double число_маха(double скорость,double скорость_звука){return mach(скорость,скорость_звука);}
    public static double mach(double v,double c){return Math.abs(Физика.конечное(v))/Физика.положительное(c);}
    public static double динамическое_давление(double плотность,double скорость){return dynamicPressure(плотность,скорость);}
    public static double dynamicPressure(double rho,double v){return 0.5*Физика.неотрицательное(rho)*Math.pow(Физика.конечное(v),2);}
    public static double подъёмная_сила(double плотность,double скорость,double площадь,double коэффициент){return lift(плотность,скорость,площадь,коэффициент);}
    public static double lift(double rho,double v,double area,double cl){return dynamicPressure(rho,v)*Физика.неотрицательное(area)*Физика.конечное(cl);}
    public static double пуазёйль(double перепад,double радиус,double вязкость,double длина){return poiseuille(перепад,радиус,вязкость,длина);}
    public static double poiseuille(double dp,double radius,double mu,double l){return Math.PI*Физика.конечное(dp)*Math.pow(Физика.неотрицательное(radius),4)/(8*Физика.положительное(mu)*Физика.положительное(l));}
}
