package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПотоковыйГолос implements AutoCloseable {
    final ПотокЗвука stream;final boolean loop;volatile boolean done,paused;volatile double gain=1,pan;volatile String error="";private volatile long position;private volatile double attenuation=1;private volatile int smoothFrames;private double sg=1,sp;private volatile long underrun;
    ПотоковыйГолос(ПотокЗвука s,boolean loop){if(loop&&!s.перематываемый())throw new IllegalArgumentException("Цикл требует перемотки");stream=s;this.loop=loop;}
    public void громкость(double v){ЗвуковыеЭффекты.finite(v,0,16);gain=v;}public void панорама(double v){ЗвуковыеЭффекты.finite(v,-1,1);pan=v;}public void пауза(){paused=true;}public void продолжить(){paused=false;}public boolean завершён(){return done;}public long позиция(){return position;}public long недогрузка(){return underrun;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String ошибка(){return error;}
    public synchronized void перемотать(long frame)throws java.io.IOException{if(done)throw new java.io.IOException("Голос завершён");stream.перемотать(frame);position=frame;}
    public void плавность(int frames){if(frames<0||frames>stream.формат().частота()*10)throw new IllegalArgumentException();smoothFrames=frames;}
    public void расположить(СценаЗвука scene,СлушательЗвука listener,ИсточникПространственногоЗвука source,double reference,double rolloff){attenuation=scene.громкость(listener,source,reference,rolloff);pan=-Math.sin(Math.toRadians(scene.азимут(listener,source)));}
    void mix(double[] sum,float[] scratch,int frames,int c){int n;double level,target,alpha;synchronized(this){if(done||paused)return;try{n=stream.читать(scratch,0,frames);if(n<0){if(loop&&stream.длина()!=0){stream.перемотать(0);position=0;underrun+=frames;}else{done=true;stream.завершить_после_eof();}return;}position+=n;if(n<frames&&!stream.конец())underrun+=frames-n;level=gain*attenuation;target=pan;alpha=smoothFrames==0?0:Math.exp(-1.0/smoothFrames);}catch(java.io.IOException e){error=e.toString();done=true;stream.завершить_после_eof();return;}}if(alpha==0){sg=level;sp=target;double l=sg*(c==2?Math.min(1,1-sp):1),r=sg*Math.min(1,1+sp);for(int i=0;i<n;i++){sum[i*c]+=scratch[i*c]*l;if(c==2)sum[i*c+1]+=scratch[i*c+1]*r;}}else for(int i=0;i<n;i++){sg=alpha*sg+(1-alpha)*level;sp=alpha*sp+(1-alpha)*target;sum[i*c]+=scratch[i*c]*sg*(c==2?Math.min(1,1-sp):1);if(c==2)sum[i*c+1]+=scratch[i*c+1]*sg*Math.min(1,1+sp);}}
    public void остановить()throws java.io.IOException{done=true;stream.close();} @Override public void close()throws java.io.IOException{остановить();}
}
