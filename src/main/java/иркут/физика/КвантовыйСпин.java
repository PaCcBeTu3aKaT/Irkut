package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class КвантовыйСпин {
    private КвантовыйСпин() {}
    private static void validate(Вектор psi){if(psi.size()!=4)throw new IllegalArgumentException("Спинор");for(double x:psi.data())Физика.конечное(x);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор psi, Вектор omega, double dt) {
        validate(psi);if(omega.size()!=3)throw new IllegalArgumentException("Размер угловой частоты");double w=Физика.конечное(omega.norm());Физика.конечное(dt);if(w==0||dt==0)return psi;double a=Физика.конечное(w*dt/2),c=Math.cos(a),s=Math.sin(a),x=omega.get(0)/w,y=omega.get(1)/w,z=omega.get(2)/w;double ar=psi.get(0),ai=psi.get(1),br=psi.get(2),bi=psi.get(3);double pr=z*ar+x*br+y*bi,pi=z*ai+x*bi-y*br,qr=x*ar-y*ai-z*br,qi=x*ai+y*ar-z*bi;double[] out={c*ar+s*pi,c*ai-s*pr,c*br+s*qi,c*bi-s*qr};for(double q:out)Физика.конечное(q);return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор psi, Вектор omega, double dt) { return эволюция(psi, omega, dt); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор блох(Вектор psi) {
        validate(psi);Вектор unit=psi.normalize();double a=unit.get(0),b=unit.get(1),c=unit.get(2),d=unit.get(3);return new Вектор(new double[]{2*(a*c+b*d),2*(a*d-b*c),a*a+b*b-c*c-d*d});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bloch(Вектор psi) { return блох(psi); }
}
