package иркут.физика;

public final class Относительность {
    private Относительность(){}
    public static double лоренц(double скорость){return gamma(скорость);}
    public static double собственное_время(double время,double скорость){return Физика.неотрицательное(время)/gamma(скорость);}
    public static double энергия_покоя(double масса){return Физика.неотрицательное(масса)*Физика.СКОРОСТЬ_СВЕТА*Физика.СКОРОСТЬ_СВЕТА;}
    public static double энергия(double масса,double скорость){return энергия_покоя(масса)*gamma(скорость);}
    public static double импульс(double масса,double скорость){return Физика.неотрицательное(масса)*скорость*gamma(скорость);}
    private static double gamma(double v){double b=Физика.конечное(v)/Физика.СКОРОСТЬ_СВЕТА;if(Math.abs(b)>=1)throw new IllegalArgumentException("Скорость должна быть меньше скорости света");return 1/Math.sqrt((1-b)*(1+b));}

    public static double lorentz(double скорость){return лоренц(скорость);}
    public static double properTime(double время, double скорость){return собственное_время(время,скорость);}
    public static double restEnergy(double масса){return энергия_покоя(масса);}
    public static double energy(double масса, double скорость){return энергия(масса,скорость);}
    public static double momentum(double масса, double скорость){return импульс(масса,скорость);}

    public static double радиус_шварцшильда(double масса){return Физика.неотрицательное(масса)*(2*Физика.G/Физика.c/Физика.c);}
    public static double schwarzschildRadius(double mass){return радиус_шварцшильда(mass);}
    public static double гравитационный_ход_времени(double масса,double радиус){
        double rs=радиус_шварцшильда(масса);Физика.положительное(радиус);
        if(радиус<=rs)throw new IllegalArgumentException("Требуется радиус вне горизонта");
        return Math.sqrt((радиус-rs)/радиус);
    }
    public static double gravitationalTimeFactor(double mass,double radius){return гравитационный_ход_времени(mass,radius);}
    public static double красное_смещение(double масса,double радиус){
        double k=гравитационный_ход_времени(масса,радиус);
        return (радиус_шварцшильда(масса)/радиус)/(k*(1+k));
    }
    public static double gravitationalRedshift(double mass,double radius){return красное_смещение(mass,radius);}
    public static double сложение_скоростей(double u,double v){gamma(u);gamma(v);double a=u/Физика.c,b=v/Физика.c;double r=Физика.c*((a+b)/(1+a*b));if(Math.abs(r)>=Физика.c)throw new ArithmeticException("Недостаточная точность для скорости около c");return r;}
    public static double addVelocities(double u,double v){return сложение_скоростей(u,v);}
    public static double быстрота(double velocity){gamma(velocity);double b=velocity/Физика.c;return .5*(Math.log1p(b)-Math.log1p(-b));}
    public static double rapidity(double velocity){return быстрота(velocity);}
}
