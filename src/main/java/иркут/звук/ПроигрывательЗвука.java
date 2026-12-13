package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import javax.sound.sampled.*;
import java.util.Objects;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПроигрывательЗвука implements AutoCloseable {
    private final Микшер mixer;private final int frames;private final String device;private volatile long sent;private volatile СостояниеЗвука state=СостояниеЗвука.СОЗДАН;private volatile String error="";private SourceDataLine line;private Thread thread;
    public ПроигрывательЗвука(Микшер mixer,int frames){this(mixer,frames,"");}
    public ПроигрывательЗвука(Микшер mixer,int frames,String device){this.device=Objects.requireNonNull(device);this.mixer=Objects.requireNonNull(mixer);if(frames<64||frames>8192)throw new IllegalArgumentException("Размер блока 64–8192");this.frames=frames;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СостояниеЗвука состояние(){return state;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String ошибка(){return error;}
    public synchronized void запустить() throws LineUnavailableException{if(state!=СостояниеЗвука.СОЗДАН)throw new IllegalStateException("Проигрыватель одноразовый");SourceDataLine opened=null;try{AudioFormat f=ФорматыЗвука.pcm(mixer.формат());if(device.isEmpty())opened=AudioSystem.getSourceDataLine(f);else{Mixer.Info match=null;for(Mixer.Info m:AudioSystem.getMixerInfo())if(m.getName().equals(device)){match=m;break;}if(match==null)throw new IllegalArgumentException("Устройство не найдено");opened=AudioSystem.getSourceDataLine(f,match);}opened.open(f,frames*f.getFrameSize()*4);opened.start();line=opened;state=СостояниеЗвука.РАБОТАЕТ;SourceDataLine sink=opened;thread=Thread.ofPlatform().daemon().name("Иркут: звук").start(()->pump(sink));}catch(LineUnavailableException|RuntimeException ex){if(opened!=null)opened.close();error=ex.toString();state=СостояниеЗвука.ОШИБКА;throw ex;}}
    private void pump(SourceDataLine sink){try{float[] pcm=new float[frames*mixer.формат().каналы()];byte[] block=new byte[pcm.length*2];while(state==СостояниеЗвука.РАБОТАЕТ){mixer.смешать_в(pcm,0,frames);for(int i=0;i<pcm.length;i++){float x=pcm[i];int v=Math.round(x*(x<0?32768:32767));block[2*i]=(byte)v;block[2*i+1]=(byte)(v>>8);}int p=0;while(p<block.length&&state==СостояниеЗвука.РАБОТАЕТ){int n=sink.write(block,p,block.length-p);if(n<=0){if(state==СостояниеЗвука.РАБОТАЕТ)throw new IllegalStateException("Аудиоустройство перестало принимать данные");break;}p+=n;sent+=n/(2*mixer.формат().каналы());}}}catch(RuntimeException ex){synchronized(this){if(state==СостояниеЗвука.РАБОТАЕТ){error=ex.toString();state=СостояниеЗвука.ОШИБКА;}}}finally{sink.close();}}
    public long передано_кадров(){return sent;}
    public synchronized long воспроизведено_кадров(){return line==null?0:line.getLongFramePosition();}
    public synchronized double задержка(){return Math.max(0,sent-воспроизведено_кадров())/(double)mixer.формат().частота();}
    public void остановить(){SourceDataLine sink;Thread worker;synchronized(this){if(state!=СостояниеЗвука.ОШИБКА)state=СостояниеЗвука.ОСТАНОВЛЕН;sink=line;worker=thread;}if(sink!=null){sink.stop();sink.flush();sink.close();}if(worker!=null&&worker!=Thread.currentThread())try{worker.join(2000);}catch(InterruptedException ex){Thread.currentThread().interrupt();}}
    @Override public void close(){остановить();}
}
