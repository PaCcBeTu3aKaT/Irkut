package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class Ферроэлектричество {
    private Ферроэлектричество() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double энергия(double p, double alpha, double beta, double gamma, double field) {
        finite(p,alpha,beta,gamma,field);require(gamma>0);double z=p*p;return .5*alpha*z+.25*beta*z*z+gamma*z*z*z/6-field*p;
    }
    public static double energy(double p, double alpha, double beta, double gamma, double field) { return энергия(p, alpha, beta, gamma, field); }

    public static double релаксация(double p, double alpha, double beta, double gamma, double field, double mobility, double dt, int steps) {
        finite(mobility,dt);require(mobility>=0&&dt>=0&&steps>=0);double e=энергия(p,alpha,beta,gamma,field);for(int i=0;i<steps;i++){double force=field-p*(alpha+p*p*(beta+gamma*p*p)),h=dt;boolean accepted=false;for(int j=0;j<60;j++){double q=p+h*mobility*force;if(Double.isFinite(q)){double f=энергия(q,alpha,beta,gamma,field);if(Double.isFinite(f)&&f<=e){p=q;e=f;accepted=true;break;}}h*=.5;}if(!accepted)throw new ArithmeticException("Релаксация");}return p;
    }
    public static double relax(double p, double alpha, double beta, double gamma, double field, double mobility, double dt, int steps) { return релаксация(p, alpha, beta, gamma, field, mobility, dt, steps); }

}
