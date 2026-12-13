package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class СтатистикаВидео {
 private final long shown,dropped;private final double time,lag;private final boolean eof;
 public СтатистикаВидео(long shown,long dropped,double time,double lag,boolean eof){this.shown=shown;this.dropped=dropped;this.time=time;this.lag=lag;this.eof=eof;}
 public long показано(){return shown;} public long пропущено(){return dropped;} public double время(){return time;} public double отставание(){return lag;} public boolean конец(){return eof;}
}
