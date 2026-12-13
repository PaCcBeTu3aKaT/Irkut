package иркут.физика;

public final class Гравитация {
    private Гравитация(){}
    public static double сила(double m1,double m2,double r){return Физика.ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ*Физика.неотрицательное(m1)*Физика.неотрицательное(m2)/Math.pow(Физика.положительное(r),2);}
    public static double круговая_скорость(double масса,double r){return Math.sqrt(Физика.ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ*Физика.неотрицательное(масса)/Физика.положительное(r));}
    public static double скорость_убегания(double масса,double r){return Math.sqrt(2)*круговая_скорость(масса,r);}
    public static double период_орбиты(double масса,double полуось){return 2*Math.PI*Math.sqrt(Math.pow(Физика.положительное(полуось),3)/(Физика.ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ*Физика.положительное(масса)));}


    public static double force(double m1, double m2, double r){return сила(m1,m2,r);}
    public static double circularSpeed(double масса, double r){return круговая_скорость(масса,r);}
    public static double escapeSpeed(double масса, double r){return скорость_убегания(масса,r);}
    public static double orbitPeriod(double масса, double полуось){return период_орбиты(масса,полуось);}
}
