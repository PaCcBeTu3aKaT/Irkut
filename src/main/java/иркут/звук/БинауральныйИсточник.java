package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class БинауральныйИсточник implements ИсточникЗвука {
    private final ИсточникЗвука source;private final БинауральныйЗвук binaural;private final БыстраяСвёрткаЗвука fft;private final ФорматЗвука format;private final float[] scratch=new float[4096];private final int tailLength;private int tail;private boolean eof,received;
    public БинауральныйИсточник(ИсточникЗвука source,НаборHRTF set,double az,double el){this(source,set,az,el,0);}
    public БинауральныйИсточник(ИсточникЗвука source,НаборHRTF set,double az,double el,int fftBlock){this.source=java.util.Objects.requireNonNull(source);if(source.формат().каналы()!=1||source.формат().частота()!=set.частота())throw new IllegalArgumentException("Моно и частота HRIR обязательны");format=new ФорматЗвука(set.частота(),2);binaural=fftBlock==0?new БинауральныйЗвук(set,az,el):null;fft=fftBlock==0?null:new БыстраяСвёрткаЗвука(set.отклик(az,el,true),set.отклик(az,el,false),fftBlock);tailLength=set.длина_фильтра()-1+fftBlock;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return format;} public long длина(){long n=source.длина();return n<0?-1:n==0?0:Math.addExact(n,tailLength);}
    public synchronized void направление(double az,double el,int frames){if(binaural==null)throw new IllegalStateException("FFT-режим фиксированного направления");binaural.направление(az,el,frames);}
    public int задержка(){return fft==null?0:fft.задержка();}
    private void process(float[] out,int off,int n){if(fft==null)binaural.обработать(scratch,0,out,off,n);else fft.обработать(scratch,0,out,off,n);}
    public synchronized int читать(float[] out,int off,int frames)throws java.io.IOException{if(off<0||frames<0||((long)off+frames)*2>out.length)throw new IndexOutOfBoundsException();if(frames==0)return 0;int n=Math.min(frames,scratch.length);if(!eof){int k=source.читать(scratch,0,n);if(k>0){received=true;process(out,off,k);for(int i=off*2;i<(off+k)*2;i++)out[i]=Аудиоданные.clip(out[i]);return k;}if(k==0)return 0;eof=true;tail=received?tailLength:0;}int k=Math.min(n,tail);if(k==0)return -1;java.util.Arrays.fill(scratch,0,k,0);process(out,off,k);for(int i=off*2;i<(off+k)*2;i++)out[i]=Аудиоданные.clip(out[i]);tail-=k;return k;}
    @Override public void close()throws java.io.IOException{source.close();}
}
