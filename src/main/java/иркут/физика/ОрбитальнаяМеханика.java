package иркут.физика;

public final class ОрбитальнаяМеханика {
    private ОрбитальнаяМеханика(){}
    public static double период(double mu,double a){return 2*Math.PI*Физика.положительное(a)*Math.sqrt(a/Физика.положительное(mu));}
    public static double скорость(double mu,double r,double a){Физика.положительное(mu);Физика.положительное(r);Физика.положительное(a);double v=mu*(2/r-1/a);if(v<0)throw new IllegalArgumentException("Радиус за пределами эллиптической орбиты");return Math.sqrt(v);}
    public static double эксцентрическая_аномалия(double M,double e,double точность,int лимит){Физика.конечное(M);if(!(e>=0&&e<1)||!(точность>0&&Double.isFinite(точность))||лимит<1)throw new IllegalArgumentException("Эллиптическая орбита");double m=Math.IEEEremainder(M,2*Math.PI),a=m-e,b=m+e;if(e==0)return m;for(int i=0;i<лимит;i++){double x=a/2+b/2,f=x-e*Math.sin(x)-m;if(f==0||b-a<=2*точность)return x;if(f>0)b=x;else a=x;}throw new ArithmeticException("Не достигнута точность аномалии");}
    public static double радиус(double a,double e,double E){Физика.положительное(a);if(!(e>=0&&e<1))throw new IllegalArgumentException("Эксцентриситет");return a*(1-e*Math.cos(Физика.конечное(E)));}

    public static double period(double mu, double a){return период(mu,a);}
    public static double velocity(double mu, double r, double a){return скорость(mu,r,a);}
    public static double eccentricAnomaly(double M, double e, double точность, int лимит){return эксцентрическая_аномалия(M,e,точность,лимит);}
    public static double radius(double a, double e, double E){return радиус(a,e,E);}
}
