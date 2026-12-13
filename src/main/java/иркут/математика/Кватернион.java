package иркут.математика;

public final class Кватернион {
    public final double w,x,y,z;
    public Кватернион(double w,double x,double y,double z){this.w=w;this.x=x;this.y=y;this.z=z;}
    public static Кватернион вращение(double x,double y,double z,Угол угол){double scale=Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)));if(!(scale>0&&Double.isFinite(scale)))throw new IllegalArgumentException("Ось вращения");double n=Math.hypot(Math.hypot(x,y),z);if(!Double.isFinite(n)||n<Double.MIN_NORMAL){x/=scale;y/=scale;z/=scale;n=Math.hypot(Math.hypot(x,y),z);}double h=угол.радианы()/2,s=Math.sin(h);return new Кватернион(Math.cos(h),x/n*s,y/n*s,z/n*s);}
    public Кватернион умножить(Кватернион b){return new Кватернион(w*b.w-x*b.x-y*b.y-z*b.z,w*b.x+x*b.w+y*b.z-z*b.y,w*b.y-x*b.z+y*b.w+z*b.x,w*b.z+x*b.y-y*b.x+z*b.w);}
    public Кватернион сопряжённое(){return new Кватернион(w,-x,-y,-z);}
    public Кватернион нормализовать(){double scale=Math.max(Math.max(Math.abs(w),Math.abs(x)),Math.max(Math.abs(y),Math.abs(z)));if(!(scale>0&&Double.isFinite(scale)))throw new IllegalArgumentException("Норма кватерниона");double n=Math.hypot(Math.hypot(w,x),Math.hypot(y,z));if(Double.isFinite(n)&&n>=Double.MIN_NORMAL)return new Кватернион(w/n,x/n,y/n,z/n);double a=w/scale,b=x/scale,c=y/scale,d=z/scale;n=Math.hypot(Math.hypot(a,b),Math.hypot(c,d));return new Кватернион(a/n,b/n,c/n,d/n);}
    public double[] повернуть(double x,double y,double z){Кватернион q=нормализовать(),v=q.умножить(new Кватернион(0,x,y,z)).умножить(q.сопряжённое());return new double[]{v.x,v.y,v.z};}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Кватернион rotation(double x, double y, double z, иркут.математика.Угол угол){return вращение(x,y,z,угол);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Кватернион mul(иркут.математика.Кватернион b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Кватернион conj(){return сопряжённое();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Кватернион normalize(){return нормализовать();}
    public double[] rotate(double x, double y, double z){return повернуть(x,y,z);}
}
