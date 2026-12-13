package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КодыХэмминга {
    private КодыХэмминга() {}

    public static int кодировать(int data) { Ядро.require(data>=0&&data<16);int c=((data&1)<<2)|((data&2)<<3)|((data&4)<<3)|((data&8)<<3);for(int p=1;p<=4;p*=2){int parity=0;for(int i=1;i<=7;i++)if((i&p)!=0)parity^=(c>>(i-1))&1;c|=parity<<(p-1);}return c|((Integer.bitCount(c)&1)<<7); }
    public static int encode(int data) { return кодировать(data); }
    public static int декодировать(int code) { Ядро.require(code>=0&&code<256);int syndrome=0;for(int i=1;i<=7;i++)if(((code>>(i-1))&1)!=0)syndrome^=i;int parity=Integer.bitCount(code)&1;if(syndrome!=0&&parity==0)throw new ArithmeticException("Обнаружены две ошибки");if(syndrome!=0)code^=1<<(syndrome-1);return ((code>>2)&1)|((code>>3)&14); }
    public static int decode(int code) { return декодировать(code); }
}
