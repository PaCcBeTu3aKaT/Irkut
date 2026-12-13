package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import javax.sound.sampled.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class Микрофон implements ИсточникЗвука {
    private final TargetDataLine line;private final ФорматЗвука f;private final byte[] bytes=new byte[32768];private volatile boolean closed;
    private Микрофон(TargetDataLine line,ФорматЗвука f){this.line=line;this.f=f;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static java.util.List<УстройствоЗаписи> устройства(){var out=new java.util.ArrayList<УстройствоЗаписи>();for(Mixer.Info i:AudioSystem.getMixerInfo()){Mixer m=AudioSystem.getMixer(i);for(Line.Info l:m.getTargetLineInfo())if(TargetDataLine.class.isAssignableFrom(l.getLineClass())){out.add(new УстройствоЗаписи(i));break;}}return java.util.List.copyOf(out);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Микрофон открыть(ФорматЗвука f)throws LineUnavailableException{return open(AudioSystem.getTargetDataLine(ФорматыЗвука.pcm(f)),f);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Микрофон открыть(УстройствоЗаписи d,ФорматЗвука f)throws LineUnavailableException{return open(AudioSystem.getTargetDataLine(ФорматыЗвука.pcm(f),d.info),f);}
    private static Микрофон open(TargetDataLine line,ФорматЗвука f)throws LineUnavailableException{try{line.open(ФорматыЗвука.pcm(f));line.start();return new Микрофон(line,f);}catch(RuntimeException|LineUnavailableException e){line.close();throw e;}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return f;}public int читать(float[] b,int off,int n)throws java.io.IOException{int c=f.каналы();if(off<0||n<0||((long)off+n)*c>b.length)throw new IndexOutOfBoundsException();if(n==0)return 0;if(closed)return -1;int k=line.read(bytes,0,Math.min(n,bytes.length/(2*c))*2*c);if(k==0&&closed)return -1;for(int i=0;i<k/2;i++){short v=(short)((bytes[2*i]&255)|(bytes[2*i+1]<<8));b[off*c+i]=v<0?v/32768f:v/32767f;}return k/(2*c);}
    @Override public synchronized void close(){if(!closed){closed=true;line.close();}}
}
