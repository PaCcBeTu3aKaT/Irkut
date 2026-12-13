package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПоследовательностьКадров implements ИсточникВидео {
 private final ФорматВидео format;private final List<КадрВидео> list=new ArrayList<>();private int next;private КадрВидео current;private boolean closed;
 public ПоследовательностьКадров(ФорматВидео format){this.format=Objects.requireNonNull(format);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматВидео формат(){return format;}
 public void добавить(Изображение img){check();if(img.ширина()!=format.ширина()||img.высота()!=format.высота())throw new IllegalArgumentException("Размер кадра");if((long)(list.size()+1)*format.байтов_в_кадре()>128L*1024*1024)throw new IllegalStateException("Лимит последовательности 128 МиБ");list.add(new КадрВидео(list.size(),format.частота().время(list.size()),img));}
 public int количество(){return list.size();} public boolean перематываемый(){return true;}
 private void check(){if(closed)throw new IllegalStateException("Источник закрыт");}
 public boolean следующий(){check();current=next<list.size()?list.get(next++):null;return current!=null;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КадрВидео кадр(){check();return Objects.requireNonNull(current,"Нет кадра");}
 public void перемотать(long i){check();if(i<0||i>list.size())throw new IllegalArgumentException("Позиция");next=(int)i;current=null;}
 public void закрыть(){close();} @Override public void close(){closed=true;current=null;list.clear();}
}
