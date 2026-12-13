package иркут.физика;

public final class Электромагнетизм {
    private Электромагнетизм(){}
    public static double кулоновская_сила(double q1,double q2,double r){return Физика.конечное(q1)*Физика.конечное(q2)/(4*Math.PI*Физика.ЭЛЕКТРИЧЕСКАЯ_ПОСТОЯННАЯ*Math.pow(Физика.положительное(r),2));}
    public static double поле_провода(double I,double r){return Физика.МАГНИТНАЯ_ПОСТОЯННАЯ*Физика.конечное(I)/(2*Math.PI*Физика.положительное(r));}
    public static double лоренц_магнитная(double q,double v,double B,double угол){return Физика.конечное(q)*Физика.неотрицательное(v)*Физика.неотрицательное(B)*Math.sin(Физика.конечное(угол));}


    public static double coulombForce(double q1, double q2, double r){return кулоновская_сила(q1,q2,r);}
    public static double wireField(double I, double r){return поле_провода(I,r);}
    public static double magneticLorentz(double q, double v, double B, double угол){return лоренц_магнитная(q,v,B,угол);}
    public static double поле_кольца(double ток,double радиус,double ось){Физика.конечное(ток);Физика.положительное(радиус);Физика.конечное(ось);double d=Math.hypot(радиус,ось),q=радиус/d;return Физика.mu0/2*(ток/d)*q*q;}
    public static double loopField(double current,double radius,double z){return поле_кольца(current,radius,z);}
    public static double плотность_электрической_энергии(double E){return Физика.eps0/2*Физика.неотрицательное(E)*E;}
    public static double electricEnergyDensity(double E){return плотность_электрической_энергии(E);}
    public static double плотность_магнитной_энергии(double B){return Физика.неотрицательное(B)/Физика.mu0*B/2;}
    public static double magneticEnergyDensity(double B){return плотность_магнитной_энергии(B);}
}
