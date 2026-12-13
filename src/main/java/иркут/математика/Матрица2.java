package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="c0:val:nonnull,c1:val:nonnull",layout="dense:v1:16:4:c0=0,c1=8")
public final class Матрица2 {
    private final Вектор2 $irk$prop$c0;
    private final Вектор2 $irk$prop$c1;
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="params=nonnull,nonnull")
    public Матрица2(Вектор2 c0, Вектор2 c1) { this.$irk$prop$c0=java.util.Objects.requireNonNull(c0); this.$irk$prop$c1=java.util.Objects.requireNonNull(c1); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор2 getC0() { return $irk$prop$c0; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор2 getC1() { return $irk$prop$c1; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица2 единичная() { return new Матрица2(new Вектор2(1f,0f), new Вектор2(0f,1f)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор2 преобразовать(Вектор2 b) { return new Вектор2($irk$prop$c0.getX()*b.getX()+$irk$prop$c1.getX()*b.getY(), $irk$prop$c0.getY()*b.getX()+$irk$prop$c1.getY()*b.getY()); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Матрица2 умножить(Матрица2 b) { return new Матрица2(преобразовать(b.$irk$prop$c0), преобразовать(b.$irk$prop$c1)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица2 транспонировать() { return new Матрица2(new Вектор2($irk$prop$c0.getX(),$irk$prop$c1.getX()), new Вектор2($irk$prop$c0.getY(),$irk$prop$c1.getY())); }
    @Override public boolean equals(Object other) { return other instanceof Матрица2 b && $irk$prop$c0.equals(b.$irk$prop$c0) && $irk$prop$c1.equals(b.$irk$prop$c1); }
    @Override public int hashCode() { int h=1; h=31*h+$irk$prop$c0.hashCode(); h=31*h+$irk$prop$c1.hashCode(); return h; }
    public double определитель() { return Геометрия.определитель(new double[][] {{getC0().getX(), getC1().getX()}, {getC0().getY(), getC1().getY()}}); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица2 identity(){return единичная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 transform(иркут.математика.Вектор2 b){return преобразовать(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица2 mul(иркут.математика.Матрица2 b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица2 T(){return транспонировать();}
    public double det(){return определитель();}
}
