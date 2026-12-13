package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import java.lang.foreign.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПулКадров implements AutoCloseable {
 static final class Slot { final Arena arena;final MemorySegment data;final long size; Slot(long size){this.size=size;arena=Arena.ofShared();try{data=arena.allocate(size,64);}catch(Throwable e){arena.close();throw e;}} void free(){arena.close();}}
 private final long budget;private long allocated,used,created;private boolean closed;private final ArrayDeque<Slot> idle=new ArrayDeque<>();
 public ПулКадров(long budget){if(budget<=0)throw new IllegalArgumentException("Бюджет");this.budget=budget;}
 public long бюджет(){return budget;} public synchronized long выделено(){return allocated;} public synchronized long занято(){return used;} public synchronized long выделений(){return created;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ЗаёмКадра взять(int w,int h,ФорматПикселей f){return взять(w,h,f,f.минимальная_строка(w));}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized ЗаёмКадра взять(int w,int h,ФорматПикселей f,int stride){if(closed)throw new IllegalStateException("Пул закрыт");long size=f.размер(w,h,stride);if(size>budget||size>Integer.MAX_VALUE||used>budget-size)throw new IllegalStateException("Бюджет видеопамяти исчерпан");Slot slot=null;for(var it=idle.iterator();it.hasNext();){var s=it.next();if(s.size==size){slot=s;it.remove();break;}}
 if(slot==null){while(allocated>budget-size){var s=idle.removeFirst();allocated-=s.size;s.free();}slot=new Slot(size);allocated+=size;created++;}used+=size;return new ЗаёмКадра(this,slot,w,h,f,stride);}
 synchronized void release(Slot s){used-=s.size;if(closed){allocated-=s.size;s.free();}else idle.addLast(s);}
 public void закрыть(){close();} @Override public synchronized void close(){if(!closed){closed=true;while(!idle.isEmpty()){var s=idle.removeFirst();allocated-=s.size;s.free();}}}
}
