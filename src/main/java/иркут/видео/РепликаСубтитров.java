package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class РепликаСубтитров {
 private final long start,end;private final String text;
 public РепликаСубтитров(long startMs,long endMs,String text){if(startMs<0||endMs<=startMs||text==null||text.isBlank()||text.length()>16384||text.indexOf(0)>=0)throw new IllegalArgumentException("Реплика субтитров");start=startMs;end=endMs;this.text=text.replace("\r\n","\n").replace('\r','\n');}
 public long начало_мс(){return start;} public long конец_мс(){return end;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;}
 public boolean активна(long ms){return start<=ms&&ms<end;}
}
