package иркут.математика;

import java.math.BigInteger;

public final class КонечноеПоле {
    private final int p,n;
    private final int[] f;
    private final long q;
    public КонечноеПоле(int p, int[] polynomial){
        if(p<2||!prime(p)||polynomial==null||polynomial.length<2||polynomial[polynomial.length-1]!=1)throw new IllegalArgumentException("Нужно простое p и монический многочлен");
        this.p=p; n=polynomial.length-1; f=polynomial.clone(); long size=1;
        for(int i=0;i<n;i++){if(f[i]<0||f[i]>=p)throw new IllegalArgumentException("Коэффициент вне поля");size=Math.multiplyExact(size,p);}
        q=size;
        if(n>1){long x=p,z=x;for(int i=1;i<=n;i++){z=степень(z,p);if(i<=n/2){int[] diff=decode(вычесть(z,x));if(degree(gcd(f,diff))>0)throw new IllegalArgumentException("Приводимый многочлен");}}if(z!=x)throw new IllegalArgumentException("Приводимый многочлен");}
    }
    public КонечноеПоле(int p, Вектор polynomial){this(p,ints(polynomial));}
    private static int[] ints(Вектор v){double[] a=v.data();int[] r=new int[a.length];for(int i=0;i<a.length;i++){if(a[i]!=(int)a[i])throw new IllegalArgumentException("Нужны целые коэффициенты");r[i]=(int)a[i];}return r;}
    private static boolean prime(int p){if(p%2==0)return p==2;for(int d=3;(long)d*d<=p;d+=2)if(p%d==0)return false;return true;}
    private int mod(long x){return (int)Math.floorMod(x,(long)p);}
    private void check(long a){if(a<0||a>=q)throw new IllegalArgumentException("Элемент вне поля");}
    private int[] decode(long a){check(a);int[] r=new int[n];for(int i=0;i<n;i++){r[i]=(int)(a%p);a/=p;}return r;}
    private long encode(int[] a){long x=0;for(int i=n-1;i>=0;i--)x=x*p+a[i];return x;}
    private static int degree(int[] a){int i=a.length-1;while(i>=0&&a[i]==0)i--;return i;}
    private int invCoeff(int a){return BigInteger.valueOf(a).modInverse(BigInteger.valueOf(p)).intValueExact();}
    private int[] gcd(int[] a,int[] b){a=a.clone();b=b.clone();while(degree(b)>=0){int db=degree(b),inv=invCoeff(b[db]);for(int i=degree(a);i>=db;i--){int t=mod((long)a[i]*inv);for(int j=0;j<=db;j++)a[i-db+j]=mod(a[i-db+j]-(long)t*b[j]);}int[] temp=a;a=b;b=temp;}return a;}
    public long порядок(){return q;}
    public long order(){return порядок();}
    public int характеристика(){return p;}
    public int characteristic(){return характеристика();}
    public int размерность(){return n;}
    public int degree(){return размерность();}
    public long сложить(long a,long b){int[] u=decode(a),v=decode(b);for(int i=0;i<n;i++)u[i]=mod((long)u[i]+v[i]);return encode(u);}
    public long add(long a,long b){return сложить(a,b);}
    public long вычесть(long a,long b){int[] u=decode(a),v=decode(b);for(int i=0;i<n;i++)u[i]=mod((long)u[i]-v[i]);return encode(u);}
    public long sub(long a,long b){return вычесть(a,b);}
    public long умножить(long a,long b){int[] u=decode(a),v=decode(b),r=new int[2*n-1];for(int i=0;i<n;i++)for(int j=0;j<n;j++)r[i+j]=mod(r[i+j]+(long)u[i]*v[j]);for(int i=r.length-1;i>=n;i--){int t=r[i];for(int j=0;j<n;j++)r[i-n+j]=mod(r[i-n+j]-(long)t*f[j]);}return encode(r);}
    public long mul(long a,long b){return умножить(a,b);}
    public long степень(long a,long k){check(a);if(k<0)throw new IllegalArgumentException("Отрицательная степень");long r=1;while(k!=0){if((k&1)!=0)r=умножить(r,a);k>>>=1;if(k!=0)a=умножить(a,a);}return r;}
    public long pow(long a,long k){return степень(a,k);}
    public long обратный(long a){check(a);if(a==0)throw new ArithmeticException("Ноль не обратим");return степень(a,q-2);}
    public long inverse(long a){return обратный(a);}
    public long разделить(long a,long b){return умножить(a,обратный(b));}
    public long div(long a,long b){return разделить(a,b);}
    public int[] коэффициенты(long a){return decode(a);}
    public int[] coefficients(long a){return коэффициенты(a);}
}
