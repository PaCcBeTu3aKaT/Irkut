package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ГенераторЗвука {
    private ГенераторЗвука(){}
    static void amplitude(double a){if(!Double.isFinite(a)||a<0||a>1)throw new IllegalArgumentException("Амплитуда 0–1");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные тон(ФорматЗвука f,Волна wave,double hz,double seconds,double amplitude){amplitude(amplitude);if(!Double.isFinite(hz)||hz<=0||hz>=f.частота()/2.0)throw new IllegalArgumentException("Частота тона");Objects.requireNonNull(wave);float[] a=new float[Аудиоданные.length(f,f.кадры(seconds))];int c=f.каналы();for(int i=0;i<a.length/c;i++){double p=i*hz/f.частота();p-=Math.floor(p);double v=switch(wave){case СИНУС->Math.sin(2*Math.PI*p);case ТРЕУГОЛЬНИК->1-4*Math.abs(p-.5);case ПИЛА->2*p-1;case ПРЯМОУГОЛЬНИК->p<.5?1:-1;};for(int j=0;j<c;j++)a[i*c+j]=(float)(v*amplitude);}return Аудиоданные.own(f,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные шум(ФорматЗвука f,double seconds,double amplitude,long seed){amplitude(amplitude);float[] a=new float[Аудиоданные.length(f,f.кадры(seconds))];Random random=new Random(seed);for(int i=0;i<a.length;i++)a[i]=(float)((2*random.nextDouble()-1)*amplitude);return Аудиоданные.own(f,a);}
}
