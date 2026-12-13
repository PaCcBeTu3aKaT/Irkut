package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class КапиллярныеВолны {
    private КапиллярныеВолны() {}

    public static double omega(double k, double gravity, double tension, double density, double depth) { Физика.неотрицательное(k);Физика.неотрицательное(gravity);Физика.неотрицательное(tension);Физика.положительное(density);Физика.положительное(depth);return Math.sqrt((gravity*k+tension/density*k*k*k)*Math.tanh(k*depth)); }
    public static double частота(double k, double gravity, double tension, double density, double depth) { return omega(k, gravity, tension, density, depth); }
    public static double groupVelocity(double k, double gravity, double tension, double density, double depth) { double w=omega(k,gravity,tension,density,depth);if(k==0)return Math.sqrt(gravity*depth);if(w==0)return 0;double th=Math.tanh(k*depth),c=tension/density;return ((gravity+3*c*k*k)*th+(gravity*k+c*k*k*k)*depth*(1-th*th))/(2*w); }
    public static double групповая_скорость(double k, double gravity, double tension, double density, double depth) { return groupVelocity(k, gravity, tension, density, depth); }
}
