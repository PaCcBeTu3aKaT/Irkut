package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЦиклическиеКоды {
    private ЦиклическиеКоды() {}
private static BigInteger parse(String s){if(!s.matches("[01]+"))throw new IllegalArgumentException();return new BigInteger(s,2);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String остаток(String bits, String generator) { BigInteger a=parse(bits),g=parse(generator);if(g.bitLength()<2||!g.testBit(0))throw new IllegalArgumentException();while(a.bitLength()>=g.bitLength())a=a.xor(g.shiftLeft(a.bitLength()-g.bitLength()));return a.toString(2); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String remainder(String bits, String generator) { return остаток(bits, generator); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String кодировать(String bits, String generator) { BigInteger g=parse(generator);parse(bits);if(g.bitLength()<2||!g.testBit(0))throw new IllegalArgumentException();String pad=bits+"0".repeat(g.bitLength()-1),rem=remainder(pad,generator);return bits+"0".repeat(g.bitLength()-1-rem.length())+rem; }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String encode(String bits, String generator) { return кодировать(bits, generator); }
}
