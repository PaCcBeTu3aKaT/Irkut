package иркут.физика;

public final class ТвёрдоеТело {
    private ТвёрдоеТело(){}
    public static double брэгг(int порядок,double расстояние,double угол){return 2*Физика.положительное(расстояние)*Math.sin(Физика.конечное(угол))/Физика.положительное(порядок);}
    public static double друде(double концентрация,double время){return Физика.неотрицательное(концентрация)*Math.pow(Физика.ЭЛЕМЕНТАРНЫЙ_ЗАРЯД,2)*Физика.неотрицательное(время)/Физика.МАССА_ЭЛЕКТРОНА;}


    public static double bragg(int порядок, double расстояние, double угол){return брэгг(порядок,расстояние,угол);}
    public static double drude(double концентрация, double время){return друде(концентрация,время);}
}
