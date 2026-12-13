package иркут.математика;

import иркут.рантайм.IrkutMetadata;

public final class БулеваАлгебра {
    private БулеваАлгебра() {}
    private static double[] bits(Вектор values) {
        double[] a=values.data();
        if ((a.length & (a.length-1))!=0) throw new IllegalArgumentException("Длина должна быть степенью двух");
        for (double v:a) if (v!=0 && v!=1) throw new IllegalArgumentException("Ожидаются нули и единицы");
        return a;
    }
    public static boolean импликация(boolean a, boolean b) {
        return !a || b;
    }
    public static boolean implies(boolean a, boolean b) { return импликация(a, b); }
    public static boolean эквивалентность(boolean a, boolean b) {
        return a==b;
    }
    public static boolean equiv(boolean a, boolean b) { return эквивалентность(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор полином_жегалкина(Вектор truth) {
        double[] a=bits(truth);
        for(int bit=1;bit<a.length;bit<<=1) for(int i=0;i<a.length;i++) if((i&bit)!=0) a[i]=(int)a[i]^(int)a[i^bit];
        return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор anf(Вектор truth) { return полином_жегалкина(truth); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор таблица_истинности(Вектор anf) {
        return полином_жегалкина(anf);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор truthTable(Вектор anf) { return таблица_истинности(anf); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор спектр_уолша(Вектор truth) {
        double[] a=bits(truth); for(int i=0;i<a.length;i++) a[i]=1-2*a[i];
        for(int h=1;h<a.length;h<<=1) for(int i=0;i<a.length;i+=2*h) for(int j=i;j<i+h;j++) {double x=a[j],y=a[j+h];a[j]=x+y;a[j+h]=x-y;}
        return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор walsh(Вектор truth) { return спектр_уолша(truth); }
    public static int нелинейность(Вектор truth) {
        double[] w=спектр_уолша(truth).data(); double max=0; for(double x:w)max=Math.max(max,Math.abs(x));
        return (int)((w.length-max)/2);
    }
    public static int nonlinearity(Вектор truth) { return нелинейность(truth); }
}
