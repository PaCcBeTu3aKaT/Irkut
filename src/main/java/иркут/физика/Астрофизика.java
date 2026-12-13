package иркут.физика;

public final class Астрофизика {
    private Астрофизика(){}
    public static double поток(double светимость,double расстояние){return Физика.неотрицательное(светимость)/(4*Math.PI*Math.pow(Физика.положительное(расстояние),2));}
    public static double светимость(double радиус,double температура){return Термодинамика.излучение(4*Math.PI*Math.pow(Физика.неотрицательное(радиус),2),температура,1);}
    public static double красное_смещение(double наблюдаемая,double исходная){return Физика.положительное(наблюдаемая)/Физика.положительное(исходная)-1;}


    public static double flux(double светимость, double расстояние){return поток(светимость,расстояние);}
    public static double luminosity(double радиус, double температура){return светимость(радиус,температура);}
    public static double redshift(double наблюдаемая, double исходная){return красное_смещение(наблюдаемая,исходная);}
}
