package иркут.игры.физика;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
/** Центральная пружина Гука с вязким демпфированием вдоль оси соединения. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.физика")
public final class Пружина2D {
    private final ТвёрдоеТело2D a,b; private final double length,k,damping;
    public Пружина2D(ТвёрдоеТело2D а,ТвёрдоеТело2D б,double длина,double жёсткость,double затухание){a=Objects.requireNonNull(а);b=Objects.requireNonNull(б);if(a==b||!Double.isFinite(длина)||!Double.isFinite(жёсткость)||!Double.isFinite(затухание)||длина<0||жёсткость<0||затухание<0)throw new IllegalArgumentException("Пружина");length=длина;k=жёсткость;damping=затухание;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ТвёрдоеТело2D тело_а(){return a;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ТвёрдоеТело2D тело_б(){return b;}
    public double длина(){return length;}
    public void приложить(){if(!a.активно()||!b.активно())return;double x=b.координата_х()-a.координата_х(),y=b.координата_у()-a.координата_у(),l=Math.hypot(x,y);if(l<1e-12)return;x/=l;y/=l;double f=k*(l-length)+damping*((b.скорость_х()-a.скорость_х())*x+(b.скорость_у()-a.скорость_у())*y);a.приложить_силу(x*f,y*f);b.приложить_силу(-x*f,-y*f);}
}
