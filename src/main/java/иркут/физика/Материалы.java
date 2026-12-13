package иркут.физика;

public final class Материалы {
    private Материалы(){}
    public static double напряжение(double сила,double площадь){return Физика.конечное(сила)/Физика.положительное(площадь);}
    public static double деформация(double изменение,double длина){return Физика.конечное(изменение)/Физика.положительное(длина);}
    public static double модуль_юнга(double напряжение,double деформация){return Физика.конечное(напряжение)/Физика.положительное(Math.abs(деформация))*Math.signum(деформация);}
    public static double сила_пружины(double k,double x){return -Физика.неотрицательное(k)*Физика.конечное(x);}


    public static double stress(double сила, double площадь){return напряжение(сила,площадь);}
    public static double strain(double изменение, double длина){return деформация(изменение,длина);}
    public static double youngModulus(double напряжение, double деформация){return модуль_юнга(напряжение,деформация);}
    public static double springForce(double k, double x){return сила_пружины(k,x);}
}
