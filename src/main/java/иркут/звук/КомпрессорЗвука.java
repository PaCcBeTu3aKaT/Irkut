package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class КомпрессорЗвука implements ОбработчикЗвука {
    private final ФорматЗвука f;private volatile ПараметрыКомпрессора p;private final double rmsAlpha;private double reduction,rms,makeup;
    public КомпрессорЗвука(ФорматЗвука f,ПараметрыКомпрессора p){this.f=java.util.Objects.requireNonNull(f);this.p=java.util.Objects.requireNonNull(p);makeup=p.makeup;rmsAlpha=alpha(10);}
    private double alpha(double ms){return ms==0?0:Math.exp(-1000/(ms*f.частота()));}
    public void параметры(ПараметрыКомпрессора p){this.p=java.util.Objects.requireNonNull(p);}
    public void сбросить(){reduction=rms=0;makeup=p.makeup;}public double сжатие_дб(){return reduction;}
    public void обработать(float[] a,int off,int frames){int c=f.каналы();if(off<0||frames<0||((long)off+frames)*c>a.length)throw new IndexOutOfBoundsException();ПараметрыКомпрессора p=this.p;double attack=alpha(p.attack),release=alpha(p.release),makeupAlpha=alpha(10);for(int i=off;i<off+frames;i++){double peak=0,power=0;for(int ch=0;ch<c;ch++){double x=a[i*c+ch];if(!Double.isFinite(x))throw new IllegalArgumentException("PCM");peak=Math.max(peak,Math.abs(x));power+=x*x/c;}rms=rmsAlpha*rms+(1-rmsAlpha)*power;double level=20*Math.log10(Math.max(1e-12,p.rms?Math.sqrt(rms):peak));double target=p.усиление_дб(level)-p.makeup,k=target<reduction?attack:release;reduction=k*reduction+(1-k)*target;makeup=makeupAlpha*makeup+(1-makeupAlpha)*p.makeup;double g=Math.pow(10,(reduction+makeup)/20);for(int ch=0;ch<c;ch++)a[i*c+ch]=(float)(a[i*c+ch]*g);}}
}
