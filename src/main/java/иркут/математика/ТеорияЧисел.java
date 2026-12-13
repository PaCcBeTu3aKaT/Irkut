package иркут.математика;
import java.math.BigInteger;
public final class ТеорияЧисел {
    private ТеорияЧисел(){}
    public static BigInteger НОД(BigInteger a,BigInteger b){return a.gcd(b);}
    public static long НОД(long a,long b){return BigInteger.valueOf(a).gcd(BigInteger.valueOf(b)).longValueExact();}
    public static long НОК(long a,long b){if(a==0||b==0)return 0;return BigInteger.valueOf(a).divide(BigInteger.valueOf(a).gcd(BigInteger.valueOf(b))).multiply(BigInteger.valueOf(b)).abs().longValueExact();}
    public static boolean вероятно_простое(BigInteger a,int точность){if(точность<1)throw new IllegalArgumentException();return a.signum()>0&&a.isProbablePrime(точность);}
    public static boolean простое(long n){if(n<2)return false;if(n%2==0)return n==2;BigInteger N=BigInteger.valueOf(n),last=N.subtract(BigInteger.ONE);int s=last.getLowestSetBit();BigInteger d=last.shiftRight(s);for(long base:new long[]{2,325,9375,28178,450775,9780504,1795265022}){BigInteger a=BigInteger.valueOf(base).mod(N);if(a.signum()==0)continue;BigInteger x=a.modPow(d,N);if(x.equals(BigInteger.ONE)||x.equals(last))continue;boolean witness=true;for(int i=1;i<s;i++){x=x.multiply(x).mod(N);if(x.equals(last)){witness=false;break;}}if(witness)return false;}return true;}
    public static BigInteger степень_по_модулю(BigInteger a,BigInteger b,BigInteger m){return a.modPow(b,m);}
    public static BigInteger обратное_по_модулю(BigInteger a,BigInteger m){return a.modInverse(m);}

    public static java.math.BigInteger gcd(java.math.BigInteger a, java.math.BigInteger b){return НОД(a,b);}
    public static long gcd(long a, long b){return НОД(a,b);}
    public static long lcm(long a, long b){return НОК(a,b);}
    public static boolean isProbablePrime(java.math.BigInteger a, int точность){return вероятно_простое(a,точность);}
    public static boolean isPrime(long n){return простое(n);}
    public static java.math.BigInteger modPow(java.math.BigInteger a, java.math.BigInteger b, java.math.BigInteger m){return степень_по_модулю(a,b,m);}
    public static java.math.BigInteger modInv(java.math.BigInteger a, java.math.BigInteger m){return обратное_по_модулю(a,m);}
}
