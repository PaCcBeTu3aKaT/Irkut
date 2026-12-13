package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="x:val:nonnull,y:val:nonnull",layout="dense:v1:8:4:x=0,y=4")
public final class Вектор2 {
    private final float $irk$prop$x;
    private final float $irk$prop$y;
    public Вектор2(float x, float y) { this.$irk$prop$x=x; this.$irk$prop$y=y; }
    public float getX() { return $irk$prop$x; }
    public float getY() { return $irk$prop$y; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор2 сложить(Вектор2 b) { return new Вектор2($irk$prop$x+b.$irk$prop$x, $irk$prop$y+b.$irk$prop$y); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор2 вычесть(Вектор2 b) { return new Вектор2($irk$prop$x-b.$irk$prop$x, $irk$prop$y-b.$irk$prop$y); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор2 умножить(float k) { return new Вектор2($irk$prop$x*k, $irk$prop$y*k); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public float скалярное(Вектор2 b) { return $irk$prop$x*b.$irk$prop$x+$irk$prop$y*b.$irk$prop$y; }
    public float длина() { return (float)Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор2 нормализовать() { double d=Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y); return d==0 ? this : new Вектор2((float)($irk$prop$x/d), (float)($irk$prop$y/d)); }
    @Override public boolean equals(Object other) { return other instanceof Вектор2 b && Float.compare($irk$prop$x,b.$irk$prop$x)==0 && Float.compare($irk$prop$y,b.$irk$prop$y)==0; }
    @Override public int hashCode() { int h=1; h=31*h+Float.hashCode($irk$prop$x); h=31*h+Float.hashCode($irk$prop$y); return h; }
    public double длина_в_квадрате() { return (double)getX()*getX()+(double)getY()*getY(); }
    public double расстояние(Вектор2 b) { return Math.sqrt(((double)getX()-b.getX())*((double)getX()-b.getX())+((double)getY()-b.getY())*((double)getY()-b.getY())); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull,nonnull")
    public Вектор2 интерполяция(Вектор2 b, float t) { return new Вектор2(Математика.интерполяция(getX(), b.getX(), t), Математика.интерполяция(getY(), b.getY(), t)); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 add(иркут.математика.Вектор2 b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 sub(иркут.математика.Вектор2 b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 mul(float k){return умножить(k);}
    public float dot(иркут.математика.Вектор2 b){return скалярное(b);}
    public float norm(){return длина();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 normalize(){return нормализовать();}
    public double norm2(){return длина_в_квадрате();}
    public double dist(иркут.математика.Вектор2 b){return расстояние(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор2 lerp(иркут.математика.Вектор2 b, float t){return интерполяция(b,t);}
}
