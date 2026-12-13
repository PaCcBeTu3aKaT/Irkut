package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ЗахватЗвука implements ИсточникЗвука {
    private final ИсточникЗвука source;private final ФорматЗвука format;private final КольцевойБуферЗвука ring;private final Thread worker;private volatile boolean closed,eof;private volatile long missed,received;private volatile String error="";
    public ЗахватЗвука(ИсточникЗвука source,int capacity){this.source=java.util.Objects.requireNonNull(source);format=source.формат();ring=new КольцевойБуферЗвука(format,capacity);worker=Thread.ofPlatform().daemon().name("Иркут: запись звука").start(this::capture);}
    private void capture(){float[] block=new float[4096*format.каналы()];try{while(!closed){int n=source.читать(block,0,4096);if(n<0)break;if(n>4096)throw new java.io.IOException("Размер блока");if(n==0){Thread.sleep(2);continue;}for(int i=0;i<n*format.каналы();i++)if(!Float.isFinite(block[i])||Math.abs(block[i])>1)throw new java.io.IOException("Некорректный PCM");received+=n;missed+=n-ring.записать(block,0,n);}}catch(InterruptedException e){Thread.currentThread().interrupt();}catch(Exception e){if(!closed)error=e.toString();}finally{try{source.close();}catch(Exception e){if(!closed&&error.isEmpty())error=e.toString();}eof=true;}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return format;}public long принято_кадров(){return received;}public long потеряно_кадров(){return missed;}public int доступно(){return ring.доступно();}
    public int читать(float[] a,int off,int n)throws java.io.IOException{if(closed)throw new java.io.IOException("Захват закрыт");if(!error.isEmpty())throw new java.io.IOException(error);int k=ring.читать(a,off,n);return k==0&&n>0&&eof?-1:k;}
    public synchronized void close()throws java.io.IOException{if(closed)return;closed=true;worker.interrupt();try{source.close();}finally{try{worker.join(2000);}catch(InterruptedException e){Thread.currentThread().interrupt();}}}
}
