package иркут.математика;

import java.math.BigInteger;
public final class Комбинаторика {
    private Комбинаторика(){}
    public static BigInteger факториал(int n){if(n<0)throw new IllegalArgumentException("Отрицательный аргумент");BigInteger r=BigInteger.ONE;for(long i=2;i<=n;i++){иркут.наука.внутреннее.Ядро.cancel();r=r.multiply(BigInteger.valueOf(i));}return r;}
    public static BigInteger сочетания(int n,int k){if(n<0||k<0||k>n)throw new IllegalArgumentException("Некорректные аргументы");k=Math.min(k,n-k);BigInteger r=BigInteger.ONE;for(int i=1;i<=k;i++){иркут.наука.внутреннее.Ядро.cancel();r=r.multiply(BigInteger.valueOf((long)n-k+i)).divide(BigInteger.valueOf(i));}return r;}

    public static java.math.BigInteger fact(int n){return факториал(n);}
    public static java.math.BigInteger nCr(int n, int k){return сочетания(n,k);}
}
