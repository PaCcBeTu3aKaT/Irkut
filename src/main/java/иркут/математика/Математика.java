package иркут.математика;

public final class Математика {
    private Математика() {}
    public static final double NaN=Double.NaN;
    public static final double положительная_бесконечность=Double.POSITIVE_INFINITY;
    public static final double отрицательная_бесконечность=Double.NEGATIVE_INFINITY;
    public static double корень(double число) { return Math.sqrt(число); }
    public static int модуль(int число) { return Math.abs(число); }
    public static double модуль(double число) { return Math.abs(число); }
    public static int минимум(int левое,int правое) {return Math.min(левое,правое);}
    public static int максимум(int левое,int правое) {return Math.max(левое,правое);}
    public static int сложить_точно(int левое,int правое) {
        try {return Math.addExact(левое,правое);}
        catch(ArithmeticException exc){throw new иркут.ошибки.АрифметическаяОшибка(exc.getMessage());}
    }
}
