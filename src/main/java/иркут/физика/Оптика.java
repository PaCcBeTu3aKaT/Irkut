package иркут.физика;

public final class Оптика {
    private Оптика(){}
    public static double отражение(double угол){return Физика.конечное(угол);}
    public static double преломление(double n1,double n2,double угол){return Math.asin(Физика.положительное(n1)/Физика.положительное(n2)*Math.sin(Физика.конечное(угол)));}
    public static double тонкая_линза(double фокус,double объект){return 1/(1/Math.copySign(Физика.положительное(Math.abs(фокус)),фокус)-1/Math.copySign(Физика.положительное(Math.abs(объект)),объект));}
    public static double энергия_фотона(double частота){return Физика.ПОСТОЯННАЯ_ПЛАНКА*Физика.неотрицательное(частота);}


    public static double reflect(double угол){return отражение(угол);}
    public static double refract(double n1, double n2, double угол){return преломление(n1,n2,угол);}
    public static double thinLens(double фокус, double объект){return тонкая_линза(фокус,объект);}
    public static double photonEnergy(double частота){return энергия_фотона(частота);}
    public static double френель(double n1,double n2,double угол){
        Физика.положительное(n1);Физика.положительное(n2);Физика.неотрицательное(угол);
        if(угол>Math.PI/2)throw new IllegalArgumentException("Угол падения 0–pi/2");
        if(n1==n2)return 0;
        if(угол==Math.PI/2)return 1;
        double st=n1/n2*Math.sin(угол);if(st>=1)return 1;
        if(!Double.isFinite(st))throw new ArithmeticException("Масштаб показателей преломления");
        double ci=Math.cos(угол),ct=Math.sqrt(1-st*st),scale=Math.max(n1,n2),a=n1/scale,b=n2/scale;
        double rs=(a*ci-b*ct)/(a*ci+b*ct),rp=(b*ci-a*ct)/(b*ci+a*ct);
        return (rs*rs+rp*rp)/2;
    }
    public static double fresnel(double n1,double n2,double angle){return френель(n1,n2,angle);}
    public static double числовая_апертура(double n,double угол){Физика.положительное(n);Физика.неотрицательное(угол);if(угол>Math.PI/2)throw new IllegalArgumentException("Полуугол 0–pi/2");return n*Math.sin(угол);}
    public static double numericalAperture(double n,double angle){return числовая_апертура(n,angle);}
}
