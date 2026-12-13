package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ЭквалайзерЗвука implements ОбработчикЗвука {
    private final ФорматЗвука f;private double[][] coeff,old;private double[][] state,oldState;private int fade,total;
    public ЭквалайзерЗвука(ФорматЗвука f,ПолосаЭквалайзера... bands){this(f,java.util.List.of(bands));}
    public ЭквалайзерЗвука(ФорматЗвука f,java.util.List<ПолосаЭквалайзера> bands){this.f=java.util.Objects.requireNonNull(f);coeff=build(bands);state=new double[coeff.length][2*f.каналы()];}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЭквалайзерЗвука графический(ФорматЗвука f,double[] gains){double[] freq=switch(gains.length){case 3->new double[]{100,1000,6000};case 5->new double[]{80,250,1000,4000,10000};case 10->new double[]{31.25,62.5,125,250,500,1000,2000,4000,8000,16000};default->throw new IllegalArgumentException("3, 5 или 10 полос");};var bands=new java.util.ArrayList<ПолосаЭквалайзера>();for(int i=0;i<freq.length;i++){if(freq[i]>=f.частота()/2.0)throw new IllegalArgumentException("Профиль выше Найквиста");bands.add(new ПолосаЭквалайзера(ВидФильтраЗвука.ПИКОВЫЙ,freq[i],1.4,gains[i]));}return new ЭквалайзерЗвука(f,bands);}
    private double[][] build(java.util.List<ПолосаЭквалайзера> bands){if(bands.size()>64)throw new IllegalArgumentException("До 64 полос");double[][] a=new double[bands.size()][];for(int i=0;i<a.length;i++)a[i]=bands.get(i).coefficients(f.частота());return a;}
    public void полосы(int transitionFrames,ПолосаЭквалайзера... bands){полосы(java.util.List.of(bands),transitionFrames);}
    public void полосы(java.util.List<ПолосаЭквалайзера> bands,int transitionFrames){if(transitionFrames<0||transitionFrames>f.частота())throw new IllegalArgumentException();double[][] next=build(bands);old=transitionFrames==0?null:coeff;oldState=transitionFrames==0?null:state;coeff=next;state=new double[next.length][2*f.каналы()];fade=total=transitionFrames;}
    public void сбросить(){for(double[] s:state)java.util.Arrays.fill(s,0);old=oldState=null;fade=0;}
    private static double run(double x,int ch,double[][] h,double[][] z){for(int k=0;k<h.length;k++){double[] b=h[k],s=z[k];int j=2*ch;double y=b[0]*x+s[j];s[j]=b[1]*x-b[3]*y+s[j+1];s[j+1]=b[2]*x-b[4]*y;x=y;}return x;}
    public void обработать(float[] a,int off,int frames){int c=f.каналы();if(off<0||frames<0||((long)off+frames)*c>a.length)throw new IndexOutOfBoundsException();for(int i=off;i<off+frames;i++){for(int ch=0;ch<c;ch++){double x=a[i*c+ch];if(!Double.isFinite(x))throw new IllegalArgumentException("PCM");double y=run(x,ch,coeff,state);if(fade>0){double t=1-fade/(double)total;y=run(x,ch,old,oldState)*(1-t)+y*t;}a[i*c+ch]=(float)y;}if(fade>0&&--fade==0){old=oldState=null;}}}
    public double усиление_дб(double frequency){ЗвуковыеЭффекты.finite(frequency,0,f.частота()/2.0);double w=2*Math.PI*frequency/f.частота(),r=0;for(double[] h:coeff){double nr=h[0]+h[1]*Math.cos(w)+h[2]*Math.cos(2*w),ni=h[1]*Math.sin(w)+h[2]*Math.sin(2*w),dr=1+h[3]*Math.cos(w)+h[4]*Math.cos(2*w),di=h[3]*Math.sin(w)+h[4]*Math.sin(2*w);r+=20*Math.log10(Math.hypot(nr,ni)/Math.hypot(dr,di));}return r;}
}
