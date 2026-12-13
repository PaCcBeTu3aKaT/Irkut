package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class НеустойчивостьКельвинаГельмгольца {
    private НеустойчивостьКельвинаГельмгольца() {}

    public static double growthRate(double upper, double lower, double du, double gravity, double tension, double k) { Физика.положительное(upper);Физика.положительное(lower);Физика.конечное(du);Физика.неотрицательное(gravity);Физика.неотрицательное(tension);Физика.неотрицательное(k);double s=upper+lower;return Math.sqrt(Math.max(0,(upper/s)*(lower/s)*du*du*k*k-((lower-upper)*gravity*k+tension*k*k*k)/s)); }
    public static double скорость_роста(double upper, double lower, double du, double gravity, double tension, double k) { return growthRate(upper, lower, du, gravity, tension, k); }
}
