package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПроигрывательВидео implements AutoCloseable {
 private final ИсточникВидео source;private final ФорматВидео format;private double time;private long shown,dropped;private КадрВидео current,pending;private boolean eof;private СостояниеВидео state=СостояниеВидео.СОЗДАН;
 public ПроигрывательВидео(ИсточникВидео source){this.source=Objects.requireNonNull(source);format=source.формат();}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматВидео формат(){return format;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СостояниеВидео состояние(){return state;} public double время(){return time;}
 private void check(){if(state==СостояниеВидео.ЗАКРЫТ)throw new IllegalStateException("Проигрыватель закрыт");}
 public void запустить(){check();if(state!=СостояниеВидео.ЗАВЕРШЁН)state=СостояниеВидео.ВОСПРОИЗВОДИТСЯ;}
 public void пауза(){check();if(state==СостояниеВидео.ВОСПРОИЗВОДИТСЯ)state=СостояниеВидео.ПАУЗА;}
 public void перемотать(double t)throws IOException{check();long i=format.частота().номер(t);source.перемотать(i);time=t;current=pending=null;eof=false;if(state==СостояниеВидео.ЗАВЕРШЁН)state=СостояниеВидео.ПАУЗА;}
 public boolean обновить(double delta)throws IOException{check();if(!Double.isFinite(delta)||delta<0||!Double.isFinite(time+delta))throw new IllegalArgumentException("Время");if(state!=СостояниеВидео.ВОСПРОИЗВОДИТСЯ)return false;time+=delta;return draw();}
 public boolean синхронизировать(long frames,ФорматЗвука f)throws IOException{check();if(frames<0)throw new IllegalArgumentException("Позиция звука");double t=frames/(double)f.частота();if(state!=СостояниеВидео.ВОСПРОИЗВОДИТСЯ)return false;if(t+1e-9<time)throw new IllegalArgumentException("Для обратной перемотки вызовите перемотать");time=Math.max(time,t);return draw();}
 public boolean синхронизировать(ПроигрывательЗвука audio,ФорматЗвука f,long base)throws IOException{if(base<0)throw new IllegalArgumentException("Смещение");return синхронизировать(Math.addExact(audio.воспроизведено_кадров(),base),f);}
 private boolean draw()throws IOException{КадрВидео selected=null;long due=format.частота().номер(time);for(int i=0;i<64;i++){if(pending==null&&!eof){boolean ok;if(source instanceof ПотокВидео p){ok=p.попробовать();if(!ok&&!p.конец())break;}else ok=source.следующий();if(ok)pending=source.кадр();else eof=true;}if(pending==null||pending.номер()>due)break;if(selected!=null)dropped++;selected=pending;pending=null;}if(selected!=null){current=selected;shown++;}if(eof&&pending==null&&(current==null||due>current.номер()))state=СостояниеВидео.ЗАВЕРШЁН;return selected!=null;}
 public boolean есть_кадр(){return current!=null;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КадрВидео кадр(){return Objects.requireNonNull(current,"Нет кадра");}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СтатистикаВидео статистика(){return new СтатистикаВидео(shown,dropped,time,current==null?0:Math.max(0,time-current.время()),eof);}
 public void закрыть()throws IOException{close();} @Override public void close()throws IOException{if(state!=СостояниеВидео.ЗАКРЫТ){state=СостояниеВидео.ЗАКРЫТ;current=pending=null;source.close();}}
}
