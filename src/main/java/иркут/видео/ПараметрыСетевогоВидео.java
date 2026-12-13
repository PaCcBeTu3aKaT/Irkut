package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПараметрыСетевогоВидео {
 private final long connect,idle,total;private final boolean hls,rtsp,vod;private final int queue;
 public ПараметрыСетевогоВидео(long timeoutMs,int queue,boolean hls,boolean rtsp){this(timeoutMs,timeoutMs,0,queue,hls,rtsp,false);}
 public ПараметрыСетевогоВидео(long connectMs,long idleMs,long totalMs,int queue,boolean hls,boolean rtsp,boolean vod){if(connectMs<100||connectMs>120000||idleMs<100||idleMs>120000||totalMs<0||totalMs>86400000L||queue<1||queue>16)throw new IllegalArgumentException("Сетевые параметры");this.connect=connectMs;this.idle=idleMs;this.total=totalMs;this.queue=queue;this.hls=hls;this.rtsp=rtsp;this.vod=vod;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ПараметрыСетевогоВидео стандартные(){return new ПараметрыСетевогоВидео(10000,3,true,false);}
 public long тайм_аут_мс(){return idle;} public long подключение_мс(){return connect;} public long бездействие_мс(){return idle;} public long общий_срок_мс(){return total;} public boolean по_запросу(){return vod;} public int кадров_в_очереди(){return queue;} public boolean hls(){return hls;} public boolean rtsp(){return rtsp;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String проверить_адрес(String url){if(url==null||url.length()>4096)throw new IllegalArgumentException("Адрес");java.net.URI u;try{u=java.net.URI.create(url);}catch(RuntimeException e){throw new IllegalArgumentException("Некорректный адрес");}String scheme=u.getScheme();if(u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||!("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme)||(rtsp&&"rtsp".equalsIgnoreCase(scheme))))throw new IllegalArgumentException("Протокол/адрес недопустим");return u.toASCIIString();}
}
