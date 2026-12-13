package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class СвободныеФермионыРешётки {
    private СвободныеФермионыРешётки() {}

    public static double energy(Вектор momentum, double spacing, double mass, double wilson) { if(!(spacing>0&&Double.isFinite(spacing)&&Double.isFinite(mass)&&wilson>=0&&Double.isFinite(wilson)))throw new IllegalArgumentException();double m=mass,q=0;for(double p:momentum.data()){double t=p*spacing;if(!Double.isFinite(t))throw new IllegalArgumentException();m+=wilson*2*Math.pow(Math.sin(t/2),2)/spacing;q=Math.hypot(q,Math.sin(t)/spacing);}return Math.hypot(q,m); }
    public static double энергия(Вектор momentum, double spacing, double mass, double wilson) { return energy(momentum, spacing, mass, wilson); }
}
