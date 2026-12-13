package иркут.игры.физика;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
/** Ограничение расстояния между центрами тел. Не моделирует угловую динамику. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.физика")
public final class ДистанционныйСустав2D {
    private final ТвёрдоеТело2D a,b; private final double length;
    public ДистанционныйСустав2D(ТвёрдоеТело2D а,ТвёрдоеТело2D б,double длина){a=Objects.requireNonNull(а);b=Objects.requireNonNull(б);if(a==b||!Double.isFinite(длина)||длина<=0)throw new IllegalArgumentException("Длина сустава");length=длина;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ТвёрдоеТело2D тело_а(){return a;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ТвёрдоеТело2D тело_б(){return b;} public double длина(){return length;}
    public void решить(){if(!a.активно()||!b.активно())return;double ia=a.обратная_масса(),ib=b.обратная_масса(),sum=ia+ib;if(sum==0)return;double x=b.координата_х()-a.координата_х(),y=b.координата_у()-a.координата_у(),l=Math.hypot(x,y);if(l<1e-12){x=1;y=0;}else{x/=l;y/=l;}double error=l-length;double ra=ia/sum,rb=ib/sum;a.сместить_позицию(x*error*ra,y*error*ra);b.сместить_позицию(-x*error*rb,-y*error*rb);double v=(b.скорость_х()-a.скорость_х())*x+(b.скорость_у()-a.скорость_у())*y;a.изменить_скорость(x*v*ra,y*v*ra);b.изменить_скорость(-x*v*rb,-y*v*rb);}
}
