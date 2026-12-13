package иркут.физика;

public final class Волны {
    private Волны(){}
    public static double длина(double скорость,double частота){return Физика.неотрицательное(скорость)/Физика.положительное(частота);}
    public static double частота(double период){return 1/Физика.положительное(период);}
    public static double частота_пружины(double k,double масса){return Math.sqrt(Физика.неотрицательное(k)/Физика.положительное(масса))/(2*Math.PI);}
    public static double период_маятника(double длина,double g){return 2*Math.PI*Math.sqrt(Физика.положительное(длина)/Физика.положительное(g));}
    public static double уровень_звука(double давление,double опорное){return 20*Math.log10(Физика.неотрицательное(давление)/Физика.положительное(опорное));}


    public static double wavelength(double скорость, double частота){return длина(скорость,частота);}
    public static double freq(double период){return частота(период);}
    public static double springFreq(double k, double масса){return частота_пружины(k,масса);}
    public static double pendulumPeriod(double длина, double g){return период_маятника(длина,g);}
    public static double soundLevel(double давление, double опорное){return уровень_звука(давление,опорное);}
}
