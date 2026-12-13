package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ФорматыЗвука {
    private ФорматыЗвука(){}
    static AudioFormat pcm(ФорматЗвука f){return new AudioFormat(f.частота(),16,f.каналы(),true,false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static byte[] в_pcm16(Аудиоданные a){byte[] b=new byte[a.raw().length*2];for(int i=0;i<a.raw().length;i++){float x=a.raw()[i];int v=Math.round(x*(x<0?32768:32767));b[2*i]=(byte)v;b[2*i+1]=(byte)(v>>8);}return b;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные из_pcm16(ФорматЗвука f,byte[] b){if(b.length%(2*f.каналы())!=0||b.length/2>Аудиоданные.МАКСИМУМ_ОТСЧЁТОВ)throw new IllegalArgumentException("Размер PCM16");float[] out=new float[b.length/2];for(int i=0;i<out.length;i++){short v=(short)((b[2*i]&255)|(b[2*i+1]<<8));out[i]=v<0?v/32768f:v/32767f;}return Аудиоданные.own(f,out);}
    private static Аудиоданные decode(AudioInputStream source) throws IOException{AudioFormat s=source.getFormat();float rate=s.getSampleRate();if(!Float.isFinite(rate)||rate!=(int)rate)throw new IOException("Неподдерживаемая частота");ФорматЗвука f=new ФорматЗвука((int)rate,s.getChannels());try(AudioInputStream stream=AudioSystem.getAudioInputStream(pcm(f),source)){int limit=Аудиоданные.МАКСИМУМ_ОТСЧЁТОВ*2;ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=stream.read(buf))!=-1){if(n==0)throw new IOException("Нет прогресса чтения PCM");if(n>limit-out.size())throw new IOException("Слишком большое аудио");out.write(buf,0,n);}return из_pcm16(f,out.toByteArray());}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные открыть(String path) throws IOException,UnsupportedAudioFileException{try(AudioInputStream in=AudioSystem.getAudioInputStream(new File(path))){return decode(in);}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные декодировать(byte[] data) throws IOException,UnsupportedAudioFileException{try(AudioInputStream in=AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))){return decode(in);}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static byte[] в_wav(Аудиоданные a) throws IOException{byte[] pcm=в_pcm16(a);ByteArrayOutputStream out=new ByteArrayOutputStream();try(AudioInputStream in=new AudioInputStream(new ByteArrayInputStream(pcm),pcm(a.формат()),a.кадры())){if(AudioSystem.write(in,AudioFileFormat.Type.WAVE,out)<=0)throw new IOException("WAV не записан");}return out.toByteArray();}
    public static void сохранить_wav(Аудиоданные a,String path) throws IOException{Files.write(Path.of(path),в_wav(a));}
}
