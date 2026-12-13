package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class НеустойчивостьРэлеяТейлора {
    private НеустойчивостьРэлеяТейлора() {}

    public static double growthRate(double upper, double lower, double gravity, double tension, double k) { Физика.положительное(upper);Физика.положительное(lower);Физика.неотрицательное(gravity);Физика.неотрицательное(tension);Физика.неотрицательное(k);return Math.sqrt(Math.max(0,((upper-lower)*gravity*k-tension*k*k*k)/(upper+lower))); }
    public static double скорость_роста(double upper, double lower, double gravity, double tension, double k) { return growthRate(upper, lower, gravity, tension, k); }
}
