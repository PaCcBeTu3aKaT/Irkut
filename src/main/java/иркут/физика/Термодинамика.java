package иркут.физика;

public final class Термодинамика {
    private Термодинамика(){}
    public static double теплота(double масса,double теплоёмкость,double изменение_температуры){return Физика.неотрицательное(масса)*Физика.неотрицательное(теплоёмкость)*Физика.конечное(изменение_температуры);}
    public static double давление_газа(double моли,double температура,double объём){return Физика.неотрицательное(моли)*Физика.ГАЗОВАЯ_ПОСТОЯННАЯ*Физика.неотрицательное(температура)/Физика.положительное(объём);}
    public static double изменение_энергии(double теплота,double работа_газа){return Физика.конечное(теплота)-Физика.конечное(работа_газа);}
    public static double излучение(double площадь,double температура,double эмиссия){return Физика.неотрицательное(площадь)*Физика.ПОСТОЯННАЯ_СТЕФАНА_БОЛЬЦМАНА*Math.pow(Физика.неотрицательное(температура),4)*эмиссия(эмиссия);}
    public static double кпд_карно(double горячая,double холодная){return карно(горячая,холодная);}
    public static double теплопроводность(double k,double площадь,double перепад,double толщина){return Физика.неотрицательное(k)*Физика.неотрицательное(площадь)*Физика.конечное(перепад)/Физика.положительное(толщина);}
    private static double эмиссия(double x){if(!(x>=0&&x<=1))throw new IllegalArgumentException();return x;}
    private static double карно(double h,double c){Физика.положительное(h);Физика.неотрицательное(c);if(c>h)throw new IllegalArgumentException();return 1-c/h;}

    public static double heat(double масса, double теплоёмкость, double изменение_температуры){return теплота(масса,теплоёмкость,изменение_температуры);}
    public static double gasPressure(double моли, double температура, double объём){return давление_газа(моли,температура,объём);}
    public static double deltaEnergy(double теплота, double работа_газа){return изменение_энергии(теплота,работа_газа);}
    public static double radiation(double площадь, double температура, double эмиссия){return излучение(площадь,температура,эмиссия);}
    public static double carnotEfficiency(double горячая, double холодная){return кпд_карно(горячая,холодная);}
    public static double conduction(double k, double площадь, double перепад, double толщина){return теплопроводность(k,площадь,перепад,толщина);}
}
