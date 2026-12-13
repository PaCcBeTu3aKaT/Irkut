package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class Аудиоданные {
    public static final int МАКСИМУМ_ОТСЧЁТОВ=32_000_000;
    private final ФорматЗвука format; private final float[] samples;
    public Аудиоданные(ФорматЗвука format,float[] samples){this(format,samples.clone(),true);}
    Аудиоданные(ФорматЗвука format,float[] samples,boolean owned){this.format=Objects.requireNonNull(format);this.samples=samples;if(samples.length>МАКСИМУМ_ОТСЧЁТОВ||samples.length%format.каналы()!=0)throw new IllegalArgumentException("Размер PCM");for(float x:samples)if(!Float.isFinite(x)||x< -1||x>1)throw new IllegalArgumentException("Отсчёт вне [-1;1]");}
    static int length(ФорматЗвука f,int frames){if(frames<0||(long)frames*f.каналы()>МАКСИМУМ_ОТСЧЁТОВ)throw new IllegalArgumentException("Размер PCM");return frames*f.каналы();}
    static float clip(double x){return (float)Math.max(-1,Math.min(1,x));}
    static Аудиоданные own(ФорматЗвука f,float[] a){return new Аудиоданные(f,a,true);}
    float[] raw(){return samples;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные тишина(ФорматЗвука f,double seconds){return own(f,new float[length(f,f.кадры(seconds))]);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return format;}
    public int кадры(){return samples.length/format.каналы();}
    public double длительность(){return format.длительность(кадры());}
    public float отсчёт(int frame,int channel){if(frame<0||frame>=кадры()||channel<0||channel>=format.каналы())throw new IndexOutOfBoundsException();return samples[frame*format.каналы()+channel];}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public float[] отсчёты(){return samples.clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Аудиоданные фрагмент(int start,int count){Objects.checkFromIndexSize(start,count,кадры());return own(format,Arrays.copyOfRange(samples,start*format.каналы(),(start+count)*format.каналы()));}
    public double пик(){double peak=0;for(float x:samples)peak=Math.max(peak,Math.abs(x));return peak;}
    public double среднеквадратичное(){double sum=0;for(float x:samples)sum+=(double)x*x;return samples.length==0?0:Math.sqrt(sum/samples.length);}
}
