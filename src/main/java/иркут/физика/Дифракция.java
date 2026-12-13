package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class Дифракция {
    private Дифракция() {}
    private static double sinc(double x){return x==0?1:Math.sin(x)/x;}

    public static double щель(double width, double wavelength, double angle) {
        Физика.положительное(width);Физика.положительное(wavelength);double x=Физика.конечное(Math.PI*width/wavelength*Math.sin(Физика.конечное(angle))),a=sinc(x);return a*a;
    }
    public static double slitIntensity(double width, double wavelength, double angle) { return щель(width, wavelength, angle); }

    public static double решётка(int slits, double period, double width, double wavelength, double angle) {
        if(slits<1||width>period)throw new IllegalArgumentException();Физика.положительное(period);Физика.положительное(wavelength);double phase=Физика.конечное(Math.PI*period/wavelength*Math.sin(angle)),r=Math.IEEEremainder(phase,Math.PI),factor=sinc(slits*r)/sinc(r);return щель(width,wavelength,angle)*factor*factor;
    }
    public static double gratingIntensity(int slits, double period, double width, double wavelength, double angle) { return решётка(slits, period, width, wavelength, angle); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица апертура(Матрица aperture, double spacing, Вектор spatialFrequencies) {
        if(aperture.cols()!=2)throw new IllegalArgumentException();Физика.положительное(spacing);int m=spatialFrequencies.size();double[] out=new double[m*2];for(int j=0;j<m;j++){double f=Физика.конечное(spatialFrequencies.get(j));for(int i=0;i<aperture.rows();i++){double theta=Физика.конечное(-2*Math.PI*f*(i-(aperture.rows()-1)*.5)*spacing),c=Math.cos(theta),s=Math.sin(theta),x=aperture.get(i,0),y=aperture.get(i,1);out[j*2]+=spacing*(c*x-s*y);out[j*2+1]+=spacing*(s*x+c*y);}Физика.конечное(out[j*2]);Физика.конечное(out[j*2+1]);}return new Матрица(m,2,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица fraunhofer(Матрица aperture, double spacing, Вектор spatialFrequencies) { return апертура(aperture, spacing, spatialFrequencies); }
}
