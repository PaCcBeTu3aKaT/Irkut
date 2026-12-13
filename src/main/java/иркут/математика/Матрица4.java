package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="c0:val:nonnull,c1:val:nonnull,c2:val:nonnull,c3:val:nonnull",layout="dense:v1:64:4:c0=0,c1=16,c2=32,c3=48")
public final class Матрица4 {
    private final Вектор4 $irk$prop$c0;
    private final Вектор4 $irk$prop$c1;
    private final Вектор4 $irk$prop$c2;
    private final Вектор4 $irk$prop$c3;
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="params=nonnull,nonnull,nonnull,nonnull")
    public Матрица4(Вектор4 c0, Вектор4 c1, Вектор4 c2, Вектор4 c3) { this.$irk$prop$c0=java.util.Objects.requireNonNull(c0); this.$irk$prop$c1=java.util.Objects.requireNonNull(c1); this.$irk$prop$c2=java.util.Objects.requireNonNull(c2); this.$irk$prop$c3=java.util.Objects.requireNonNull(c3); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 getC0() { return $irk$prop$c0; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 getC1() { return $irk$prop$c1; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 getC2() { return $irk$prop$c2; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 getC3() { return $irk$prop$c3; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица4 единичная() { return new Матрица4(new Вектор4(1f,0f,0f,0f), new Вектор4(0f,1f,0f,0f), new Вектор4(0f,0f,1f,0f), new Вектор4(0f,0f,0f,1f)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор4 преобразовать(Вектор4 b) { return new Вектор4($irk$prop$c0.getX()*b.getX()+$irk$prop$c1.getX()*b.getY()+$irk$prop$c2.getX()*b.getZ()+$irk$prop$c3.getX()*b.getW(), $irk$prop$c0.getY()*b.getX()+$irk$prop$c1.getY()*b.getY()+$irk$prop$c2.getY()*b.getZ()+$irk$prop$c3.getY()*b.getW(), $irk$prop$c0.getZ()*b.getX()+$irk$prop$c1.getZ()*b.getY()+$irk$prop$c2.getZ()*b.getZ()+$irk$prop$c3.getZ()*b.getW(), $irk$prop$c0.getW()*b.getX()+$irk$prop$c1.getW()*b.getY()+$irk$prop$c2.getW()*b.getZ()+$irk$prop$c3.getW()*b.getW()); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Матрица4 умножить(Матрица4 b) { return new Матрица4(преобразовать(b.$irk$prop$c0), преобразовать(b.$irk$prop$c1), преобразовать(b.$irk$prop$c2), преобразовать(b.$irk$prop$c3)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица4 транспонировать() { return new Матрица4(new Вектор4($irk$prop$c0.getX(),$irk$prop$c1.getX(),$irk$prop$c2.getX(),$irk$prop$c3.getX()), new Вектор4($irk$prop$c0.getY(),$irk$prop$c1.getY(),$irk$prop$c2.getY(),$irk$prop$c3.getY()), new Вектор4($irk$prop$c0.getZ(),$irk$prop$c1.getZ(),$irk$prop$c2.getZ(),$irk$prop$c3.getZ()), new Вектор4($irk$prop$c0.getW(),$irk$prop$c1.getW(),$irk$prop$c2.getW(),$irk$prop$c3.getW())); }
    @Override public boolean equals(Object other) { return other instanceof Матрица4 b && $irk$prop$c0.equals(b.$irk$prop$c0) && $irk$prop$c1.equals(b.$irk$prop$c1) && $irk$prop$c2.equals(b.$irk$prop$c2) && $irk$prop$c3.equals(b.$irk$prop$c3); }
    @Override public int hashCode() { int h=1; h=31*h+$irk$prop$c0.hashCode(); h=31*h+$irk$prop$c1.hashCode(); h=31*h+$irk$prop$c2.hashCode(); h=31*h+$irk$prop$c3.hashCode(); return h; }
    public double определитель() { return Геометрия.определитель(new double[][] {{getC0().getX(), getC1().getX(), getC2().getX(), getC3().getX()}, {getC0().getY(), getC1().getY(), getC2().getY(), getC3().getY()}, {getC0().getZ(), getC1().getZ(), getC2().getZ(), getC3().getZ()}, {getC0().getW(), getC1().getW(), getC2().getW(), getC3().getW()}}); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица4 identity(){return единичная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 transform(иркут.математика.Вектор4 b){return преобразовать(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица4 mul(иркут.математика.Матрица4 b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица4 T(){return транспонировать();}
    public double det(){return определитель();}
}
