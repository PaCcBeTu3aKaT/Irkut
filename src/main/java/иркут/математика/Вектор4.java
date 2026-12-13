package иркут.математика;

import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика",properties="x:val:nonnull,y:val:nonnull,z:val:nonnull,w:val:nonnull",layout="dense:v1:16:4:x=0,y=4,z=8,w=12")
public final class Вектор4 {
    private final float $irk$prop$x;
    private final float $irk$prop$y;
    private final float $irk$prop$z;
    private final float $irk$prop$w;
    public Вектор4(float x, float y, float z, float w) { this.$irk$prop$x=x; this.$irk$prop$y=y; this.$irk$prop$z=z; this.$irk$prop$w=w; }
    public float getX() { return $irk$prop$x; }
    public float getY() { return $irk$prop$y; }
    public float getZ() { return $irk$prop$z; }
    public float getW() { return $irk$prop$w; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор4 сложить(Вектор4 b) { return new Вектор4($irk$prop$x+b.$irk$prop$x, $irk$prop$y+b.$irk$prop$y, $irk$prop$z+b.$irk$prop$z, $irk$prop$w+b.$irk$prop$w); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public Вектор4 вычесть(Вектор4 b) { return new Вектор4($irk$prop$x-b.$irk$prop$x, $irk$prop$y-b.$irk$prop$y, $irk$prop$z-b.$irk$prop$z, $irk$prop$w-b.$irk$prop$w); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 умножить(float k) { return new Вектор4($irk$prop$x*k, $irk$prop$y*k, $irk$prop$z*k, $irk$prop$w*k); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public float скалярное(Вектор4 b) { return $irk$prop$x*b.$irk$prop$x+$irk$prop$y*b.$irk$prop$y+$irk$prop$z*b.$irk$prop$z+$irk$prop$w*b.$irk$prop$w; }
    public float длина() { return (float)Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y+(double)$irk$prop$z*$irk$prop$z+(double)$irk$prop$w*$irk$prop$w); }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор4 нормализовать() { double d=Math.sqrt((double)$irk$prop$x*$irk$prop$x+(double)$irk$prop$y*$irk$prop$y+(double)$irk$prop$z*$irk$prop$z+(double)$irk$prop$w*$irk$prop$w); return d==0 ? this : new Вектор4((float)($irk$prop$x/d), (float)($irk$prop$y/d), (float)($irk$prop$z/d), (float)($irk$prop$w/d)); }
    @Override public boolean equals(Object other) { return other instanceof Вектор4 b && Float.compare($irk$prop$x,b.$irk$prop$x)==0 && Float.compare($irk$prop$y,b.$irk$prop$y)==0 && Float.compare($irk$prop$z,b.$irk$prop$z)==0 && Float.compare($irk$prop$w,b.$irk$prop$w)==0; }
    @Override public int hashCode() { int h=1; h=31*h+Float.hashCode($irk$prop$x); h=31*h+Float.hashCode($irk$prop$y); h=31*h+Float.hashCode($irk$prop$z); h=31*h+Float.hashCode($irk$prop$w); return h; }
    public double длина_в_квадрате() { return (double)getX()*getX()+(double)getY()*getY()+(double)getZ()*getZ()+(double)getW()*getW(); }
    public double расстояние(Вектор4 b) { return Math.sqrt(((double)getX()-b.getX())*((double)getX()-b.getX())+((double)getY()-b.getY())*((double)getY()-b.getY())+((double)getZ()-b.getZ())*((double)getZ()-b.getZ())+((double)getW()-b.getW())*((double)getW()-b.getW())); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull,nonnull")
    public Вектор4 интерполяция(Вектор4 b, float t) { return new Вектор4(Математика.интерполяция(getX(), b.getX(), t), Математика.интерполяция(getY(), b.getY(), t), Математика.интерполяция(getZ(), b.getZ(), t), Математика.интерполяция(getW(), b.getW(), t)); }

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 add(иркут.математика.Вектор4 b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 sub(иркут.математика.Вектор4 b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 mul(float k){return умножить(k);}
    public float dot(иркут.математика.Вектор4 b){return скалярное(b);}
    public float norm(){return длина();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 normalize(){return нормализовать();}
    public double norm2(){return длина_в_квадрате();}
    public double dist(иркут.математика.Вектор4 b){return расстояние(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор4 lerp(иркут.математика.Вектор4 b, float t){return интерполяция(b,t);}
}
