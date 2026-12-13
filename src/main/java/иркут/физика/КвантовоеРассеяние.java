package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КвантовоеРассеяние {

    private КвантовоеРассеяние() {}

    public static double сечение(Вектор phaseShifts, double waveNumber) {
        Физика.положительное(waveNumber);double sum=0;for(int l=0;l<phaseShifts.size();l++){double s=Math.sin(Физика.конечное(phaseShifts.get(l)));sum+=(2.0*l+1)*s*s;}return Физика.конечное(4*Math.PI*sum/waveNumber/waveNumber);
    }
    public static double crossSection(Вектор phaseShifts, double waveNumber) { return сечение(phaseShifts, waveNumber); }
    public static double дифференциальное_сечение(Вектор phaseShifts, double waveNumber, double angle) {
        Физика.положительное(waveNumber);if(!(angle>=0&&angle<=Math.PI))throw new IllegalArgumentException("Угол");double x=Math.cos(angle),prev=1,p=x,re=0,im=0;for(int l=0;l<phaseShifts.size();l++){double pl=l==0?1:p,s=Math.sin(Физика.конечное(phaseShifts.get(l))),c=Math.cos(phaseShifts.get(l));double a=(2.0*l+1)*pl*s;re+=a*c;im+=a*s;if(l>=1){double next=((2.0*l+1)*x*p-l*prev)/(l+1);prev=p;p=next;}}double norm=Math.hypot(re,im)/waveNumber;return Физика.конечное(norm*norm);
    }
    public static double differential(Вектор phaseShifts, double waveNumber, double angle) { return дифференциальное_сечение(phaseShifts, waveNumber, angle); }
}
