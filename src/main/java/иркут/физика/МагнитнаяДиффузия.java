package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МагнитнаяДиффузия {
    private МагнитнаяДиффузия() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, double eta, double dx, double time) { if(!(eta>=0&&dx>0&&time>=0&&Double.isFinite(eta+dx+time)))throw new IllegalArgumentException();for(double q:initial.data())Физика.конечное(q);if(time==0||eta==0)return new Вектор(initial.data());int n=initial.size();double[] out=new double[n];for(int k=0;k<n;k++){double a=0,b=0;for(int j=0;j<n;j++){double t=2*Math.PI*k*j/n;a+=initial.get(j)*Math.cos(t);b-=initial.get(j)*Math.sin(t);}double s=Math.sin(Math.PI*k/n),f=k==0?1:Math.exp(-4*eta*time*s*s/dx/dx);for(int j=0;j<n;j++){double t=2*Math.PI*k*j/n;out[j]+=f*(a*Math.cos(t)-b*Math.sin(t))/n;}}return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, double eta, double dx, double time) { return evolve(initial, eta, dx, time); }
}
