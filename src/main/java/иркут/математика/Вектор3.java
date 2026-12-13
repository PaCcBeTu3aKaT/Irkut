package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="x:val:nonnull,y:val:nonnull,z:val:nonnull",layout="dense:v1:12:4:x=0,y=4,z=8")
public final class Вектор3 {
    private final float $irk$prop$x;
    private final float $irk$prop$y;
    private final float $irk$prop$z;
    public Вектор3(float x, float y, float z) { this.$irk$prop$x=x; this.$irk$prop$y=y; this.$irk$prop$z=z; }
    public float getX() { return $irk$prop$x; }
    public float getY() { return $irk$prop$y; }
    public float getZ() { return $irk$prop$z; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор3 сложить(Вектор3 b) { return new Вектор3($irk$prop$x+b.$irk$prop$x, $irk$prop$y+b.$irk$prop$y, $irk$prop$z+b.$irk$prop$z); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор3 вычесть(Вектор3 b) { return new Вектор3($irk$prop$x-b.$irk$prop$x, $irk$prop$y-b.$irk$prop$y, $irk$prop$z-b.$irk$prop$z); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор3 умножить(float k) { return new Вектор3($irk$prop$x*k, $irk$prop$y*k, $irk$prop$z*k); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public float скалярное(Вектор3 b) { return $irk$prop$x*b.$irk$prop$x+$irk$prop$y*b.$irk$prop$y+$irk$prop$z*b.$irk$prop$z; }
    public float длина() { return (float)Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y+(double)$irk$prop$z*$irk$prop$z); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор3 нормализовать() { double d=Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y+(double)$irk$prop$z*$irk$prop$z); return d==0 ? this : new Вектор3((float)($irk$prop$x/d), (float)($irk$prop$y/d), (float)($irk$prop$z/d)); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор3 векторное(Вектор3 b) { return new Вектор3($irk$prop$y*b.$irk$prop$z-$irk$prop$z*b.$irk$prop$y,$irk$prop$z*b.$irk$prop$x-$irk$prop$x*b.$irk$prop$z,$irk$prop$x*b.$irk$prop$y-$irk$prop$y*b.$irk$prop$x); }
    @Override public boolean equals(Object other) { return other instanceof Вектор3 b && Float.compare($irk$prop$x,b.$irk$prop$x)==0 && Float.compare($irk$prop$y,b.$irk$prop$y)==0 && Float.compare($irk$prop$z,b.$irk$prop$z)==0; }
    @Override public int hashCode() { int h=1; h=31*h+Float.hashCode($irk$prop$x); h=31*h+Float.hashCode($irk$prop$y); h=31*h+Float.hashCode($irk$prop$z); return h; }
    public double длина_в_квадрате() { return (double)getX()*getX()+(double)getY()*getY()+(double)getZ()*getZ(); }
    public double расстояние(Вектор3 b) { return Math.sqrt(((double)getX()-b.getX())*((double)getX()-b.getX())+((double)getY()-b.getY())*((double)getY()-b.getY())+((double)getZ()-b.getZ())*((double)getZ()-b.getZ())); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull,nonnull")
    public Вектор3 интерполяция(Вектор3 b, float t) { return new Вектор3(Математика.интерполяция(getX(), b.getX(), t), Математика.интерполяция(getY(), b.getY(), t), Математика.интерполяция(getZ(), b.getZ(), t)); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 add(иркут.математика.Вектор3 b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 sub(иркут.математика.Вектор3 b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 mul(float k){return умножить(k);}
    public float dot(иркут.математика.Вектор3 b){return скалярное(b);}
    public float norm(){return длина();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 normalize(){return нормализовать();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 cross(иркут.математика.Вектор3 b){return векторное(b);}
    public double norm2(){return длина_в_квадрате();}
    public double dist(иркут.математика.Вектор3 b){return расстояние(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор3 lerp(иркут.математика.Вектор3 b, float t){return интерполяция(b,t);}
}
