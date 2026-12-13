package иркут.физика;
import иркут.рантайм.IrkutMetadata;

public final class Механика {
    private Механика(){}
    public static double скорость(double путь,double время){return Физика.конечное(путь)/Физика.положительное(время);}
    public static double ускорение(double изменение_скорости,double время){return Физика.конечное(изменение_скорости)/Физика.положительное(время);}
    public static double сила(double масса,double ускорение){return Физика.неотрицательное(масса)*Физика.конечное(ускорение);}
    public static double импульс(double масса,double скорость){return Физика.неотрицательное(масса)*Физика.конечное(скорость);}
    public static double кинетическая_энергия(double масса,double скорость){return 0.5*Физика.неотрицательное(масса)*Физика.конечное(скорость)*скорость;}
    public static double потенциальная_энергия(double масса,double g,double высота){return Физика.неотрицательное(масса)*Физика.неотрицательное(g)*Физика.конечное(высота);}
    public static double перемещение(double v0,double a,double t){return Физика.конечное(v0)*Физика.неотрицательное(t)+0.5*Физика.конечное(a)*t*t;}
    public static double работа(double сила,double путь,double угол){return Физика.конечное(сила)*Физика.конечное(путь)*Math.cos(Физика.конечное(угол));}
    public static double мощность(double работа,double время){return Физика.конечное(работа)/Физика.положительное(время);}
    public static double момент_силы(double плечо,double сила,double угол){return Физика.неотрицательное(плечо)*Физика.конечное(сила)*Math.sin(Физика.конечное(угол));}
    public static double инерция_точки(double масса,double радиус){return Физика.неотрицательное(масса)*Math.pow(Физика.неотрицательное(радиус),2);}
    public static double вращательная_энергия(double инерция,double омега){return 0.5*Физика.неотрицательное(инерция)*Math.pow(Физика.конечное(омега),2);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина кинетическая_энергия(Величина масса,Величина скорость){return Единицы.ДЖОУЛЬ.значение(кинетическая_энергия(масса.требовать(Размерность.МАССА),скорость.требовать(Размерность.СКОРОСТЬ)));}
    public static double кинетическаяЭнергия(double масса,double скорость){return кинетическая_энергия(масса,скорость);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина кинетическаяЭнергия(Величина масса,Величина скорость){return кинетическая_энергия(масса,скорость);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина сила(Величина масса,Величина ускорение){return Единицы.НЬЮТОН.значение(сила(масса.требовать(Размерность.МАССА),ускорение.требовать(Размерность.УСКОРЕНИЕ)));}

    public static double velocity(double путь, double время){return скорость(путь,время);}
    public static double accel(double изменение_скорости, double время){return ускорение(изменение_скорости,время);}
    public static double force(double масса, double ускорение){return сила(масса,ускорение);}
    public static double momentum(double масса, double скорость){return импульс(масса,скорость);}
    public static double kineticEnergy(double масса, double скорость){return кинетическая_энергия(масса,скорость);}
    public static double potentialEnergy(double масса, double g, double высота){return потенциальная_энергия(масса,g,высота);}
    public static double displacement(double v0, double a, double t){return перемещение(v0,a,t);}
    public static double work(double сила, double путь, double угол){return работа(сила,путь,угол);}
    public static double power(double работа, double время){return мощность(работа,время);}
    public static double torque(double плечо, double сила, double угол){return момент_силы(плечо,сила,угол);}
    public static double pointInertia(double масса, double радиус){return инерция_точки(масса,радиус);}
    public static double rotEnergy(double инерция, double омега){return вращательная_энергия(инерция,омега);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина kineticEnergy(иркут.физика.Величина масса, иркут.физика.Величина скорость){return кинетическая_энергия(масса,скорость);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина force(иркут.физика.Величина масса, иркут.физика.Величина ускорение){return сила(масса,ускорение);}
}
