package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import java.lang.foreign.*;
import java.nio.channels.*;
import java.io.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ЗаёмКадра implements AutoCloseable {
 private final ПулКадров pool;private ПулКадров.Slot slot;private final int w,h,stride;private final ФорматПикселей format;
 ЗаёмКадра(ПулКадров pool,ПулКадров.Slot slot,int w,int h,ФорматПикселей format,int stride){this.pool=pool;this.slot=slot;this.w=w;this.h=h;this.format=format;this.stride=stride;}
 private ПулКадров.Slot live(){if(slot==null)throw new IllegalStateException("Кадр возвращён");return slot;}
 public synchronized int ширина(){live();return w;} public synchronized int высота(){live();return h;} public synchronized int шаг_строки(){live();return stride;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized ФорматПикселей формат(){live();return format;} public synchronized long байтов(){return live().size;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized MemorySegment нативный_сегмент(){return live().data;}
 public synchronized int байт(long index){return live().data.get(ValueLayout.JAVA_BYTE,index)&255;}
 public synchronized void установить_байт(long index,int value){if(value<0||value>255)throw new IllegalArgumentException("Байт");live().data.set(ValueLayout.JAVA_BYTE,index,(byte)value);}
 public synchronized void заполнить(int value){if(value<0||value>255)throw new IllegalArgumentException("Байт");live().data.fill((byte)value);}
 public synchronized void загрузить(byte[] src){var s=live();if(src.length!=s.size)throw new IllegalArgumentException("Размер");MemorySegment.copy(MemorySegment.ofArray(src),0,s.data,0,s.size);}
 public synchronized long читать_из(ReadableByteChannel source)throws IOException{var b=live().data.asByteBuffer();long count=0;while(b.hasRemaining()){int n=source.read(b);if(n<0)break;if(n==0)throw new IOException("Канал не продвигается");count+=n;}return count;}
 public synchronized void записать_в(WritableByteChannel dest)throws IOException{var b=live().data.asByteBuffer();while(b.hasRemaining())if(dest.write(b)<=0)throw new IOException("Канал не продвигается");}
 public synchronized long контрольная_сумма(){var b=live().data.asByteBuffer();long a=0,c=0;while(b.hasRemaining()){int limit=Math.min(4096,b.remaining());for(int i=0;i<limit;i++){a+=b.get()&255;c+=a;}a%=65521;c%=65521;}return (c<<16)|a;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized byte[] копия_байтов(){return live().data.toArray(ValueLayout.JAVA_BYTE);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized иркут.изображения.Изображение изображение(){live();if(format!=ФорматПикселей.RGBA8)throw new IllegalStateException("Нужно явное преобразование формата");if((long)w*h>иркут.изображения.Изображение.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalStateException("Поверхность превышает лимит Изображение");int[] out=new int[Math.multiplyExact(w,h)];var data=live().data;for(int y=0;y<h;y++)for(int x=0;x<w;x++){long p=(long)y*stride+x*4L;out[y*w+x]=((data.get(ValueLayout.JAVA_BYTE,p+3)&255)<<24)|((data.get(ValueLayout.JAVA_BYTE,p)&255)<<16)|((data.get(ValueLayout.JAVA_BYTE,p+1)&255)<<8)|(data.get(ValueLayout.JAVA_BYTE,p+2)&255);}return иркут.изображения.Изображение.из_argb(w,h,out);}
 public void закрыть(){close();} @Override public synchronized void close(){if(slot!=null){var s=slot;slot=null;pool.release(s);}}
}
