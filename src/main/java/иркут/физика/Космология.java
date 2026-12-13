package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class Космология {
    private Космология() {}
    private static double e2(double z,double radiation,double matter,double curvature,double lambda){if(!(z>-1&&Double.isFinite(z)))throw new IllegalArgumentException("Красное смещение");Физика.неотрицательное(radiation);Физика.неотрицательное(matter);Физика.конечное(curvature);Физика.конечное(lambda);double a=1+z;return Физика.положительное((((radiation*a+matter)*a+curvature)*a)*a+lambda);}
    private static double integrate(double z,double h,double r,double m,double k,double l,int n,boolean time){Физика.положительное(h);if(n<2||n%2!=0)throw new IllegalArgumentException("Чётное число интервалов");double dz=z/n,sum=0,c=0;for(int i=0;i<=n;i++){double x=i==n?z:i*dz;double f=1/Math.sqrt(e2(x,r,m,k,l));if(time)f/=1+x;double term=(i==0||i==n?1:i%2==0?2:4)*f;double y=term-c,t=sum+y;c=(t-sum)-y;sum=t;}return Физика.конечное(sum*dz/3/h);}
    public static double хаббл(double z, double h0, double radiation, double matter, double curvature, double lambda) {
        return Физика.конечное(Физика.положительное(h0)*Math.sqrt(e2(z,radiation,matter,curvature,lambda)));
    }
    public static double hubble(double z, double h0, double radiation, double matter, double curvature, double lambda) { return хаббл(z, h0, radiation, matter, curvature, lambda); }
    public static double сопутствующее_расстояние(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) {
        return Физика.конечное(Физика.c*integrate(z,h0,radiation,matter,curvature,lambda,intervals,false));
    }
    public static double comovingDistance(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) { return сопутствующее_расстояние(z, h0, radiation, matter, curvature, lambda, intervals); }
    public static double время_взгляда_назад(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) {
        return integrate(z,h0,radiation,matter,curvature,lambda,intervals,true);
    }
    public static double lookbackTime(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) { return время_взгляда_назад(z, h0, radiation, matter, curvature, lambda, intervals); }
    public static double расстояние_светимости(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) {
        double d=integrate(z,h0,radiation,matter,curvature,lambda,intervals,false)*h0;double u=Math.sqrt(Math.abs(curvature));double q=curvature==0||u*Math.abs(d)<1e-8?d:curvature>0?Math.sinh(u*d)/u:Math.sin(u*d)/u;return Физика.конечное((1+z)*Физика.c/h0*q);
    }
    public static double luminosityDistance(double z, double h0, double radiation, double matter, double curvature, double lambda, int intervals) { return расстояние_светимости(z, h0, radiation, matter, curvature, lambda, intervals); }

}
