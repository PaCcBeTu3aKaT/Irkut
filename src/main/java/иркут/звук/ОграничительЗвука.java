package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ОграничительЗвука implements ОбработчикЗвука {
    private final int c,delay;private final double ceiling,release;private final float[] ring;private final double[] peaks;private final long[] indices;private int head,size;private long pos;private double gain=1;
    public ОграничительЗвука(ФорматЗвука f,double ceilingDb,double lookaheadMs,double releaseMs){ЗвуковыеЭффекты.finite(ceilingDb,-60,0);ЗвуковыеЭффекты.finite(lookaheadMs,0,100);ЗвуковыеЭффекты.finite(releaseMs,0,10000);c=f.каналы();delay=(int)Math.round(lookaheadMs*f.частота()/1000);ceiling=Math.pow(10,ceilingDb/20);release=releaseMs==0?0:Math.exp(-1000/(releaseMs*f.частота()));ring=new float[(delay+1)*c];peaks=new double[delay+2];indices=new long[delay+2];}
    public int задержка(){return delay;}public void сбросить(){java.util.Arrays.fill(ring,0);head=size=0;pos=0;gain=1;}
    public void обработать(float[] a,int off,int frames){if(off<0||frames<0||((long)off+frames)*c>a.length)throw new IndexOutOfBoundsException();for(int i=off;i<off+frames;i++,pos++){double p=0;int slot=(int)(pos%(delay+1))*c;for(int ch=0;ch<c;ch++){float x=a[i*c+ch];if(!Float.isFinite(x))throw new IllegalArgumentException("PCM");ring[slot+ch]=x;p=Math.max(p,Math.abs(x));}while(size>0&&indices[head]<pos-delay){head=(head+1)%peaks.length;size--;}while(size>0&&peaks[(head+size-1)%peaks.length]<=p)size--;int tail=(head+size)%peaks.length;peaks[tail]=p;indices[tail]=pos;size++;double target=peaks[head]>ceiling?ceiling/peaks[head]:1;gain=target<gain?target:release*gain+(1-release)*target;for(int ch=0;ch<c;ch++)a[i*c+ch]=pos<delay?0:(float)(ring[(int)((pos-delay)%(delay+1))*c+ch]*gain);}}
}
