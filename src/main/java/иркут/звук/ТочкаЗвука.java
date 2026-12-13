package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ТочкаЗвука {
    final double x,y,z;
    public ТочкаЗвука(double x,double y,double z){if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))>1e9)throw new IllegalArgumentException("Координата");this.x=x;this.y=y;this.z=z;}
    public double х(){return x;}public double у(){return y;}public double з(){return z;}public double длина(){return Math.hypot(Math.hypot(x,y),z);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука разность(ТочкаЗвука b){return new ТочкаЗвука(x-b.x,y-b.y,z-b.z);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука нормировать(){double d=длина();if(d==0)throw new IllegalArgumentException("Нулевой вектор");return new ТочкаЗвука(x/d,y/d,z/d);}
    public double скалярное(ТочкаЗвука b){return x*b.x+y*b.y+z*b.z;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТочкаЗвука векторное(ТочкаЗвука b){return new ТочкаЗвука(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
}
