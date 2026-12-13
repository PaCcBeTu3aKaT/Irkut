package иркут.математика;
import иркут.рантайм.IrkutMetadata;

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
    public static final double ПИ = Math.PI;
    public static final double Е = Math.E;
    public static double синус(double радианы) { return Math.sin(радианы); }
    public static double косинус(double радианы) { return Math.cos(радианы); }
    public static double тангенс(double радианы) { return Math.tan(радианы); }
    public static double арксинус(double x) { return Math.asin(x); }
    public static double арккосинус(double x) { return Math.acos(x); }
    public static double арктангенс(double x) { return Math.atan(x); }
    public static double арктангенс2(double y, double x) { return Math.atan2(y,x); }
    public static double в_радианы(double градусы) { return Math.toRadians(градусы); }
    public static double в_градусы(double радианы) { return Math.toDegrees(радианы); }
    public static double степень(double x, double n) { return Math.pow(x,n); }
    public static double кубический_корень(double x) { return Math.cbrt(x); }
    public static double экспонента(double x) { return Math.exp(x); }
    public static double логарифм(double x) { return Math.log(x); }
    public static double логарифм10(double x) { return Math.log10(x); }
    public static double логарифм(double x, double основание) { if (!(основание > 0) || основание == 1 || !Double.isFinite(основание)) throw new IllegalArgumentException("Некорректное основание"); return Math.log(x)/Math.log(основание); }
    public static long округлить(double x) { return Math.round(x); }
    public static int округлить(float x) { return Math.round(x); }
    public static double вниз(double x) { return Math.floor(x); }
    public static double вверх(double x) { return Math.ceil(x); }
    public static long модуль(long x) { return Math.abs(x); }
    public static float модуль(float x) { return Math.abs(x); }
    public static long минимум(long a,long b) { return Math.min(a,b); }
    public static float минимум(float a,float b) { return Math.min(a,b); }
    public static double минимум(double a,double b) { return Math.min(a,b); }
    public static long максимум(long a,long b) { return Math.max(a,b); }
    public static float максимум(float a,float b) { return Math.max(a,b); }
    public static double максимум(double a,double b) { return Math.max(a,b); }
    public static int ограничить(int x,int a,int b) { if(a>b) throw new IllegalArgumentException("Некорректные границы"); return Math.max(a,Math.min(x,b)); }
    public static float ограничить(float x,float a,float b) { if(!(a<=b)) throw new IllegalArgumentException("Некорректные границы"); return Math.max(a,Math.min(x,b)); }
    public static double ограничить(double x,double a,double b) { if(!(a<=b)) throw new IllegalArgumentException("Некорректные границы"); return Math.max(a,Math.min(x,b)); }
    public static float интерполяция(float a,float b,float t) { return t==0?a:t==1?b:(float)((1.0-t)*a+(double)t*b); }
    public static double интерполяция(double a,double b,double t) { return t==0?a:t==1?b:(1-t)*a+t*b; }
    public static double гипотенуза(double x,double y) { return Math.hypot(x,y); }
    public static double знак(double x) { return Math.signum(x); }
    public static boolean конечное(double x) { return Double.isFinite(x); }
    public static boolean не_число(double x) { return Double.isNaN(x); }
    public static final double π = Math.PI, e = Math.E, φ = (1+Math.sqrt(5))/2, τ = 2*Math.PI;
    public static double sin(double x) { return Math.sin(x); }
    public static double cos(double x) { return Math.cos(x); }
    public static double tan(double x) { return Math.tan(x); }
    public static double asin(double x) { return Math.asin(x); }
    public static double acos(double x) { return Math.acos(x); }
    public static double atan(double x) { return Math.atan(x); }
    public static double sinh(double x) { return Math.sinh(x); }
    public static double cosh(double x) { return Math.cosh(x); }
    public static double tanh(double x) { return Math.tanh(x); }
    public static double ln(double x) { return Math.log(x); }
    public static double log(double x) { return Math.log(x); }
    public static double log10(double x) { return Math.log10(x); }
    public static double log1p(double x) { return Math.log1p(x); }
    public static double sqrt(double x) { return Math.sqrt(x); }
    public static double cbrt(double x) { return Math.cbrt(x); }
    public static double exp(double x) { return Math.exp(x); }
    public static double expm1(double x) { return Math.expm1(x); }
    public static double abs(double x) { return Math.abs(x); }
    public static double floor(double x) { return Math.floor(x); }
    public static double ceil(double x) { return Math.ceil(x); }
    public static double rint(double x) { return Math.rint(x); }
    public static double ulp(double x) { return Math.ulp(x); }
    public static double гиперболический_синус(double x) { return Math.sinh(x); }
    public static double гиперболический_косинус(double x) { return Math.cosh(x); }
    public static double гиперболический_тангенс(double x) { return Math.tanh(x); }
    public static double pow(double x,double y){return Math.pow(x,y);}
    public static double atan2(double y,double x){return Math.atan2(y,x);}
    public static double fma(double x,double y,double z){return Math.fma(x,y,z);}
    public static double sin(Угол x){return Math.sin(x.радианы());}
    public static double cos(Угол x){return Math.cos(x.радианы());}
    public static double tan(Угол x){return Math.tan(x.радианы());}
    public static double синус(Угол x){return sin(x);}
    public static double косинус(Угол x){return cos(x);}
    public static double тангенс(Угол x){return tan(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Угол градусы(double x){return Угол.из_градусов(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Угол радианы(double x){return Угол.из_радиан(x);}

    public static int abs(int число){return модуль(число);}
    public static int min(int левое, int правое){return минимум(левое,правое);}
    public static int max(int левое, int правое){return максимум(левое,правое);}
    public static int addExact(int левое, int правое){return сложить_точно(левое,правое);}
    public static double toRad(double градусы){return в_радианы(градусы);}
    public static double toDeg(double радианы){return в_градусы(радианы);}
    public static double log(double x, double основание){return логарифм(x,основание);}
    public static long round(double x){return округлить(x);}
    public static int round(float x){return округлить(x);}
    public static long abs(long x){return модуль(x);}
    public static float abs(float x){return модуль(x);}
    public static long min(long a, long b){return минимум(a,b);}
    public static float min(float a, float b){return минимум(a,b);}
    public static double min(double a, double b){return минимум(a,b);}
    public static long max(long a, long b){return максимум(a,b);}
    public static float max(float a, float b){return максимум(a,b);}
    public static double max(double a, double b){return максимум(a,b);}
    public static int clamp(int x, int a, int b){return ограничить(x,a,b);}
    public static float clamp(float x, float a, float b){return ограничить(x,a,b);}
    public static double clamp(double x, double a, double b){return ограничить(x,a,b);}
    public static float lerp(float a, float b, float t){return интерполяция(a,b,t);}
    public static double lerp(double a, double b, double t){return интерполяция(a,b,t);}
    public static double hypot(double x, double y){return гипотенуза(x,y);}
    public static double sign(double x){return знак(x);}
    public static boolean isFinite(double x){return конечное(x);}
    public static boolean isNaN(double x){return не_число(x);}
    public static double натуральный_логарифм(double x){return ln(x);}
    public static double логарифм_единица_плюс(double x){return log1p(x);}
    public static double экспонента_минус_единица(double x){return expm1(x);}
    public static double округлить_к_чётному(double x){return rint(x);}
    public static double единица_последнего_разряда(double x){return ulp(x);}
    public static double умножить_сложить(double x, double y, double z){return fma(x,y,z);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Угол deg(double x){return градусы(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Угол rad(double x){return радианы(x);}

    public static final double pi=ПИ;
    public static final double phi=φ;
    public static final double tau=τ;
    public static final double posInf=положительная_бесконечность;
    public static final double negInf=отрицательная_бесконечность;

    public static final double ЗОЛОТОЕ_СЕЧЕНИЕ=phi, ТАУ=tau;
    public static final double PI=pi;
    public static double натуральныйЛогарифм(double x){return ln(x);}
}
