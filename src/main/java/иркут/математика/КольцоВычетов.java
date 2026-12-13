package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import java.math.BigInteger;

public final class КольцоВычетов {
    private final long modulus;
    private final BigInteger m;
    public КольцоВычетов(long modulus) {
        if (modulus < 2) throw new IllegalArgumentException("Модуль должен быть не меньше двух");
        this.modulus=modulus; m=BigInteger.valueOf(modulus);
    }
    private BigInteger residue(long x) { return BigInteger.valueOf(x).mod(m); }
    public long модуль() {
        return modulus;
    }
    public long modulus() { return модуль(); }
    public long остаток(long x) {
        return residue(x).longValueExact();
    }
    public long reduce(long x) { return остаток(x); }
    public long сложить(long a, long b) {
        return residue(a).add(residue(b)).mod(m).longValueExact();
    }
    public long add(long a, long b) { return сложить(a, b); }
    public long вычесть(long a, long b) {
        return residue(a).subtract(residue(b)).mod(m).longValueExact();
    }
    public long sub(long a, long b) { return вычесть(a, b); }
    public long умножить(long a, long b) {
        return residue(a).multiply(residue(b)).mod(m).longValueExact();
    }
    public long mul(long a, long b) { return умножить(a, b); }
    public boolean обратим(long a) {
        return residue(a).gcd(m).equals(BigInteger.ONE);
    }
    public boolean isUnit(long a) { return обратим(a); }
    public long обратный(long a) {
        return residue(a).modInverse(m).longValueExact();
    }
    public long inverse(long a) { return обратный(a); }
    public long степень(long a, long exponent) {
        return residue(a).modPow(BigInteger.valueOf(exponent),m).longValueExact();
    }
    public long pow(long a, long exponent) { return степень(a, exponent); }
    public long разделить(long a, long b) {
        return умножить(a,обратный(b));
    }
    public long div(long a, long b) { return разделить(a, b); }
}
