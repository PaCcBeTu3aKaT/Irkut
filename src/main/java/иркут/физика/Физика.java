package иркут.физика;

public final class Физика {
    private Физика(){}
    public static final double СКОРОСТЬ_СВЕТА=299792458.0, ПОСТОЯННАЯ_ПЛАНКА=6.62607015e-34, ПРИВЕДЁННАЯ_ПОСТОЯННАЯ_ПЛАНКА=ПОСТОЯННАЯ_ПЛАНКА/(2*Math.PI), ЭЛЕМЕНТАРНЫЙ_ЗАРЯД=1.602176634e-19, ПОСТОЯННАЯ_БОЛЬЦМАНА=1.380649e-23, ЧИСЛО_АВОГАДРО=6.02214076e23, ГАЗОВАЯ_ПОСТОЯННАЯ=ПОСТОЯННАЯ_БОЛЬЦМАНА*ЧИСЛО_АВОГАДРО, СТАНДАРТНОЕ_УСКОРЕНИЕ=9.80665, ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ=6.67430e-11, ЭЛЕКТРИЧЕСКАЯ_ПОСТОЯННАЯ=8.8541878188e-12, МАГНИТНАЯ_ПОСТОЯННАЯ=1/(ЭЛЕКТРИЧЕСКАЯ_ПОСТОЯННАЯ*СКОРОСТЬ_СВЕТА*СКОРОСТЬ_СВЕТА), ПОСТОЯННАЯ_СТЕФАНА_БОЛЬЦМАНА=2*Math.pow(Math.PI,5)*Math.pow(ПОСТОЯННАЯ_БОЛЬЦМАНА,4)/(15*Math.pow(ПОСТОЯННАЯ_ПЛАНКА,3)*Math.pow(СКОРОСТЬ_СВЕТА,2)), МАССА_ЭЛЕКТРОНА=9.1093837139e-31;
    static double положительное(double x){if(!(x>0&&Double.isFinite(x)))throw new IllegalArgumentException("Требуется положительное конечное значение");return x;}
    static double неотрицательное(double x){if(!(x>=0&&Double.isFinite(x)))throw new IllegalArgumentException("Требуется неотрицательное конечное значение");return x;}
    static double конечное(double x){if(!Double.isFinite(x))throw new IllegalArgumentException("Неконечное значение");return x;}

    public static final double c=СКОРОСТЬ_СВЕТА;
    public static final double h=ПОСТОЯННАЯ_ПЛАНКА;
    public static final double hbar=ПРИВЕДЁННАЯ_ПОСТОЯННАЯ_ПЛАНКА;
    public static final double e=ЭЛЕМЕНТАРНЫЙ_ЗАРЯД;
    public static final double kB=ПОСТОЯННАЯ_БОЛЬЦМАНА;
    public static final double NA=ЧИСЛО_АВОГАДРО;
    public static final double R=ГАЗОВАЯ_ПОСТОЯННАЯ;
    public static final double g0=СТАНДАРТНОЕ_УСКОРЕНИЕ;
    public static final double G=ГРАВИТАЦИОННАЯ_ПОСТОЯННАЯ;
    public static final double eps0=ЭЛЕКТРИЧЕСКАЯ_ПОСТОЯННАЯ;
    public static final double mu0=МАГНИТНАЯ_ПОСТОЯННАЯ;
    public static final double sigma=ПОСТОЯННАЯ_СТЕФАНА_БОЛЬЦМАНА;
    public static final double me=МАССА_ЭЛЕКТРОНА;
}
