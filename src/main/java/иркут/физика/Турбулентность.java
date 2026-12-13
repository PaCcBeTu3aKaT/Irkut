package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Турбулентность {
    private Турбулентность() {}

    public static double смагоринский(Матрица gradient, double coefficient, double filterWidth) { int n=gradient.rows();if(n!=gradient.cols())throw new IllegalArgumentException("Градиент");Физика.неотрицательное(coefficient);Физика.положительное(filterWidth);double s=0;for(int i=0;i<n;i++)for(int j=0;j<n;j++){double a=Физика.конечное(gradient.get(i,j)),b=Физика.конечное(gradient.get(j,i));s=Math.hypot(s,.5*a+.5*b);}double l=coefficient*filterWidth;return Физика.конечное(l*l*Math.sqrt(2)*s); }
    public static double smagorinsky(Матрица gradient, double coefficient, double filterWidth) { return смагоринский(gradient, coefficient, filterWidth); }
    public static double рейнольдс(double speed, double length, double kinematicViscosity) { return Физика.конечное(Физика.неотрицательное(speed)*Физика.положительное(length)/Физика.положительное(kinematicViscosity)); }
    public static double reynolds(double speed, double length, double kinematicViscosity) { return рейнольдс(speed, length, kinematicViscosity); }
}
