package иркут.физика;

public final class КвантоваяФизика {
    private КвантоваяФизика(){}
    public static double длина_де_бройля(double импульс){return Физика.ПОСТОЯННАЯ_ПЛАНКА/Физика.положительное(импульс);}
    public static double осциллятор(int n,double омега){return (Физика.неотрицательное(n)+0.5)*Физика.ПРИВЕДЁННАЯ_ПОСТОЯННАЯ_ПЛАНКА*Физика.положительное(омега);}
    public static double энергия_фотона(double частота){return Оптика.энергия_фотона(частота);}


    public static double deBroglie(double импульс){return длина_де_бройля(импульс);}
    public static double oscillator(int n, double омега){return осциллятор(n,омега);}
    public static double photonEnergy(double частота){return энергия_фотона(частота);}
}
