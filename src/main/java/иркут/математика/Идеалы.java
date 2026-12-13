package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class Идеалы {
    private Идеалы() {}
    private static BigInteger modulus(long m){if(m<2)throw new IllegalArgumentException("Модуль");return BigInteger.valueOf(m);}
    private static BigInteger gen(long m,long a){return modulus(m).gcd(BigInteger.valueOf(a));}

    public static long образующая(long modulus, long a) {
        return gen(modulus,a).longValueExact();
    }
    public static long generator(long modulus, long a) { return образующая(modulus, a); }
    public static boolean содержит(long modulus, long a, long x) {
        return BigInteger.valueOf(x).mod(gen(modulus,a)).signum()==0;
    }
    public static boolean contains(long modulus, long a, long x) { return содержит(modulus, a, x); }
    public static long сумма(long modulus, long a, long b) {
        return gen(modulus,a).gcd(gen(modulus,b)).longValueExact();
    }
    public static long sum(long modulus, long a, long b) { return сумма(modulus, a, b); }
    public static long пересечение(long modulus, long a, long b) {
        BigInteger x=gen(modulus,a),y=gen(modulus,b);return x.divide(x.gcd(y)).multiply(y).longValueExact();
    }
    public static long intersection(long modulus, long a, long b) { return пересечение(modulus, a, b); }
    public static long произведение(long modulus, long a, long b) {
        return modulus(modulus).gcd(gen(modulus,a).multiply(gen(modulus,b))).longValueExact();
    }
    public static long product(long modulus, long a, long b) { return произведение(modulus, a, b); }
}
