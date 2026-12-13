package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПотокВидео implements ИсточникВидео {
 private final ИсточникВидео source;private final ФорматВидео format;private final int capacity;private final boolean seekable;private final ArrayDeque<КадрВидео> queue=new ArrayDeque<>();private final Thread worker;
 private boolean closed,eof;private IOException error;private long generation,seek=-1;private КадрВидео current;
 public ПотокВидео(ИсточникВидео source,int capacity){this.source=Objects.requireNonNull(source);format=source.формат();seekable=source.перематываемый();if(capacity<1||capacity>64||(long)(capacity+2)*format.байтов_в_кадре()>128L*1024*1024)throw new IllegalArgumentException("Буфер 1–64 кадра, до 128 МиБ полезных данных с резервом двух кадров");this.capacity=capacity;worker=Thread.ofPlatform().daemon().name("Иркут: видео").start(this::pump);}
 private void pump(){try{for(;;){long g,target;synchronized(this){while(!closed&&seek<0&&(eof||queue.size()==capacity))wait();if(closed)return;g=generation;target=seek;seek=-1;}if(target>=0){source.перемотать(target);continue;}boolean ok=source.следующий();КадрВидео frame=ok?source.кадр():null;synchronized(this){if(closed)return;if(g!=generation)continue;if(ok)queue.addLast(frame);else eof=true;notifyAll();}}}catch(InterruptedException e){Thread.currentThread().interrupt();synchronized(this){if(!closed)error=new IOException(e);notifyAll();}}catch(Exception e){synchronized(this){if(!closed)error=new IOException("Декодирование видео",e);notifyAll();}}finally{try{source.close();}catch(Exception e){synchronized(this){if(!closed&&error==null)error=new IOException(e);notifyAll();}}}}
 private void check()throws IOException{if(closed)throw new IOException("Поток закрыт");if(error!=null)throw error;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматВидео формат(){return format;} public boolean перематываемый(){return seekable;} public synchronized int доступно(){return queue.size();} public synchronized boolean конец(){return eof&&queue.isEmpty();}
 public synchronized boolean попробовать()throws IOException{check();current=queue.pollFirst();notifyAll();return current!=null;}
 public synchronized boolean следующий()throws IOException{check();while(queue.isEmpty()&&!eof){try{wait();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}check();}return попробовать();}
 public synchronized boolean ожидать(int count,long ms)throws IOException,InterruptedException{if(count<0||count>capacity||ms<0)throw new IllegalArgumentException();check();long end=System.nanoTime()+Math.min(ms,86400000L)*1000000;while(queue.size()<count&&!eof){long left=end-System.nanoTime();if(left<=0)break;wait(Math.max(1,left/1000000));check();}return queue.size()>=count;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized КадрВидео кадр(){return Objects.requireNonNull(current,"Нет кадра");}
 public synchronized void перемотать(long i)throws IOException{check();if(!seekable)throw new IOException("Перемотка недоступна");if(i<0)throw new IllegalArgumentException("Позиция");generation++;queue.clear();current=null;seek=i;eof=false;notifyAll();}
 public void закрыть()throws IOException{close();}
 @Override public void close()throws IOException{synchronized(this){if(closed)return;closed=true;queue.clear();current=null;notifyAll();}worker.interrupt();try{source.close();}finally{try{worker.join(2000);}catch(InterruptedException e){Thread.currentThread().interrupt();}}}
}
