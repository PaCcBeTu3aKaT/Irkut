package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class Голос {
    private final Аудиоданные audio;private int position;private boolean loop,playing=true,paused;private double gain=1,pan,attenuation=1,smoothedGain=1,smoothedPan;private long generation;private int smoothFrames;
    Голос(Аудиоданные audio,boolean loop){this.audio=audio;this.loop=loop;playing=audio.кадры()>0;}
    public synchronized void громкость(double value){ЗвуковыеЭффекты.finite(value,0,16);gain=value;}
    public synchronized double громкость(){return gain;}
    public synchronized void панорама(double value){ЗвуковыеЭффекты.finite(value,-1,1);pan=value;}
    public synchronized double панорама(){return pan;}
    public synchronized void цикл(boolean value){loop=value;}
    public synchronized void пауза(){paused=true;}
    public synchronized void продолжить(){paused=false;}
    public synchronized void остановить(){playing=false;paused=false;generation++;}
    public synchronized boolean играет(){return playing&&!paused;}
    public synchronized boolean завершён(){return !playing;}
    public synchronized int позиция(){return position;}
    public synchronized void перемотать(int frame){if(!playing)throw new IllegalStateException("Голос завершён");if(frame<0||frame>audio.кадры())throw new IllegalArgumentException("Позиция");position=frame;playing=frame<audio.кадры();generation++;}
    public synchronized void расположить(double x,double y,double z,double reference,double rolloff){double p=ПространственныйЗвук.панорама(x,y,z),g=ПространственныйЗвук.ослабление(Math.hypot(Math.hypot(x,y),z),reference,rolloff);pan=p;attenuation=g;}
    public synchronized double ослабление(){return attenuation;}
    public synchronized void плавность(int frames){if(frames<0||frames>audio.формат().частота()*10)throw new IllegalArgumentException();smoothFrames=frames;}
    void mix(double[] sum,int frames,int c){int p;boolean repeat;long g;double level,targetPan,sg,sp,alpha;synchronized(this){if(!playing||paused)return;p=position;repeat=loop;g=generation;level=gain*attenuation;targetPan=pan;sg=smoothedGain;sp=smoothedPan;alpha=smoothFrames==0?0:Math.exp(-1.0/smoothFrames);}float[] data=audio.raw();int len=audio.кадры();boolean active=true;if(alpha==0){sg=level;sp=targetPan;double l=sg*(c==2?Math.min(1,1-sp):1),r=sg*Math.min(1,1+sp);for(int i=0;i<frames&&active;i++){sum[i*c]+=data[p*c]*l;if(c==2)sum[i*c+1]+=data[p*c+1]*r;if(++p==len){if(repeat)p=0;else active=false;}}}else{for(int i=0;i<frames&&active;i++){sg=alpha*sg+(1-alpha)*level;sp=alpha*sp+(1-alpha)*targetPan;sum[i*c]+=data[p*c]*sg*(c==2?Math.min(1,1-sp):1);if(c==2)sum[i*c+1]+=data[p*c+1]*sg*Math.min(1,1+sp);if(++p==len){if(repeat)p=0;else active=false;}}}synchronized(this){if(generation==g){position=p;playing=active;smoothedGain=sg;smoothedPan=sp;}}}
}
