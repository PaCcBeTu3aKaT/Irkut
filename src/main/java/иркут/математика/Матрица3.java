package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="c0:val:nonnull,c1:val:nonnull,c2:val:nonnull",layout="dense:v1:36:4:c0=0,c1=12,c2=24")
public final class Матрица3 {
    private final Вектор3 $irk$prop$c0;
    private final Вектор3 $irk$prop$c1;
    private final Вектор3 $irk$prop$c2;
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="params=nonnull,nonnull,nonnull")
    public Матрица3(Вектор3 c0, Вектор3 c1, Вектор3 c2) { this.$irk$prop$c0=java.util.Objects.requireNonNull(c0); this.$irk$prop$c1=java.util.Objects.requireNonNull(c1); this.$irk$prop$c2=java.util.Objects.requireNonNull(c2); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор3 getC0() { return $irk$prop$c0; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор3 getC1() { return $irk$prop$c1; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор3 getC2() { return $irk$prop$c2; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица3 единичная() { return new Матрица3(new Вектор3(1f,0f,0f), new Вектор3(0f,1f,0f), new Вектор3(0f,0f,1f)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор3 преобразовать(Вектор3 b) { return new Вектор3($irk$prop$c0.getX()*b.getX()+$irk$prop$c1.getX()*b.getY()+$irk$prop$c2.getX()*b.getZ(), $irk$prop$c0.getY()*b.getX()+$irk$prop$c1.getY()*b.getY()+$irk$prop$c2.getY()*b.getZ(), $irk$prop$c0.getZ()*b.getX()+$irk$prop$c1.getZ()*b.getY()+$irk$prop$c2.getZ()*b.getZ()); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Матрица3 умножить(Матрица3 b) { return new Матрица3(преобразовать(b.$irk$prop$c0), преобразовать(b.$irk$prop$c1), преобразовать(b.$irk$prop$c2)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица3 транспонировать() { return new Матрица3(new Вектор3($irk$prop$c0.getX(),$irk$prop$c1.getX(),$irk$prop$c2.getX()), new Вектор3($irk$prop$c0.getY(),$irk$prop$c1.getY(),$irk$prop$c2.getY()), new Вектор3($irk$prop$c0.getZ(),$irk$prop$c1.getZ(),$irk$prop$c2.getZ())); }
    @Override public boolean equals(Object other) { return other instanceof Матрица3 b && $irk$prop$c0.equals(b.$irk$prop$c0) && $irk$prop$c1.equals(b.$irk$prop$c1) && $irk$prop$c2.equals(b.$irk$prop$c2); }
    @Override public int hashCode() { int h=1; h=31*h+$irk$prop$c0.hashCode(); h=31*h+$irk$prop$c1.hashCode(); h=31*h+$irk$prop$c2.hashCode(); return h; }
    public double определитель() { return Геометрия.определитель(new double[][] {{getC0().getX(), getC1().getX(), getC2().getX()}, {getC0().getY(), getC1().getY(), getC2().getY()}, {getC0().getZ(), getC1().getZ(), getC2().getZ()}}); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица3 identity(){return единичная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 transform(иркут.математика.Вектор3 b){return преобразовать(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица3 mul(иркут.математика.Матрица3 b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица3 T(){return транспонировать();}
    public double det(){return определитель();}
}
