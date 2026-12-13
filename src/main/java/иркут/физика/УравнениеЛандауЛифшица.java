package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеЛандауЛифшица {
    private УравнениеЛандауЛифшица() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор spin, Вектор field, double gyromagnetic, double damping, double time) { Ядро.finite(gyromagnetic,damping,time);Ядро.require(spin.size()==3&&field.size()==3&&gyromagnetic>=0&&damping>=0&&time>=0);Вектор m=spin.normalize();Ядро.finite(field.data());double h=field.norm();if(h==0||time==0)return m;Ядро.require(Double.isFinite(h));Вектор axis=field.normalize();double z=Math.max(-1,Math.min(1,m.dot(axis)));Вектор trans=m.sub(axis.mul(z));double r=trans.norm();if(r==0)return axis.mul(Math.copySign(1,z));double angle=gyromagnetic*h*time/(1+damping*damping);Ядро.finite(angle);double shift=Math.log1p(z)-Math.log1p(-z);if(!Double.isFinite(shift))shift=2*Math.log((1+Math.abs(z))/r)*Math.copySign(1,z);double s=.5*shift+damping*angle;double nz=Math.tanh(s),e=Math.exp(-Math.abs(s)),nr=2*e/(1+e*e);double[] a=axis.data(),u=trans.mul(1/r).data();double[] cross={a[1]*u[2]-a[2]*u[1],a[2]*u[0]-a[0]*u[2],a[0]*u[1]-a[1]*u[0]};double[] out=new double[3];for(int i=0;i<3;i++)out[i]=nz*a[i]+nr*(Math.cos(angle)*u[i]+Math.sin(angle)*cross[i]);return new Вектор(out).normalize(); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор spin, Вектор field, double gyromagnetic, double damping, double time) { return эволюция(spin, field, gyromagnetic, damping, time); }
}
