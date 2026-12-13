package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ЧастотаКадров {
 private final int n,d;
 public ЧастотаКадров(int n,int d){if(n<=0||d<=0||n/(double)d<0.01||n/(double)d>240)throw new IllegalArgumentException("Частота кадров 0,01–240");int a=n,b=d;while(b!=0){int t=a%b;a=b;b=t;}this.n=n/a;this.d=d/a;}
 public ЧастотаКадров(int n){this(n,1);}
 public int числитель(){return n;} public int знаменатель(){return d;} public double кадров_в_секунду(){return n/(double)d;}
 public double время(long i){if(i<0)throw new IllegalArgumentException("Номер кадра");return i*(double)d/n;}
 public long номер(double t){if(!Double.isFinite(t)||t<0||t*n/d>=Long.MAX_VALUE)throw new IllegalArgumentException("Время");double x=t*n/d;return (long)Math.floor(x+Math.min(1e-7,Math.ulp(x)*2));}
 @Override public boolean equals(Object o){return o instanceof ЧастотаКадров f&&f.n==n&&f.d==d;} @Override public int hashCode(){return 31*n+d;} @Override public String toString(){return n+"/"+d;}
}
