package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ЧасыМедиа {
 private final java.util.function.LongSupplier nanos;private boolean playing,audio;private double base;private long start,frameBase,played;private int rate;
 public ЧасыМедиа(){this(System::nanoTime);} public ЧасыМедиа(java.util.function.LongSupplier nanos){this.nanos=java.util.Objects.requireNonNull(nanos);}
 public synchronized double время(){return base+(playing?(audio?(played-frameBase)/(double)rate:Math.max(0,nanos.getAsLong()-start)/1e9):0);}
 public synchronized void перемотать(double t){if(t<0||!Double.isFinite(t))throw new IllegalArgumentException("Время");base=t;start=nanos.getAsLong();frameBase=played;}
 public synchronized void запустить(){if(!playing){start=nanos.getAsLong();frameBase=played;playing=true;}}
 public synchronized void пауза(){if(playing){base=время();playing=false;}}
 public synchronized void аудиочасы(int rate,long frames){if(rate<8000||rate>192000||frames<0)throw new IllegalArgumentException("Аудиочасы");base=время();this.rate=rate;frameBase=played=frames;audio=true;}
 public synchronized void позиция_звука(long frames){if(!audio||frames<played)throw new IllegalArgumentException("Позиция звука");played=frames;}
 public synchronized void монотонные(){base=время();start=nanos.getAsLong();audio=false;}
 public synchronized boolean работает(){return playing;}
}
