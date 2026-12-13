package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class ТочныеПолиномы {
    private ТочныеПолиномы() {}
    private static BigInteger[] rat(String s){String[] t=s.trim().split("/",-1);if(t.length>2)throw new IllegalArgumentException("Дробь");return norm(new BigInteger(t[0]),t.length==1?BigInteger.ONE:new BigInteger(t[1]));}
    private static BigInteger[] norm(BigInteger a,BigInteger b){if(b.signum()==0)throw new ArithmeticException("Нулевой знаменатель");BigInteger g=a.gcd(b);if(b.signum()<0)g=g.negate();return new BigInteger[]{a.divide(g),b.divide(g)};}
    private static BigInteger[] add(BigInteger[] a,BigInteger[] b){return norm(a[0].multiply(b[1]).add(b[0].multiply(a[1])),a[1].multiply(b[1]));}
    private static BigInteger[] mul(BigInteger[] a,BigInteger[] b){return norm(a[0].multiply(b[0]),a[1].multiply(b[1]));}
    private static BigInteger[] div(BigInteger[] a,BigInteger[] b){return norm(a[0].multiply(b[1]),a[1].multiply(b[0]));}
    private static BigInteger[] neg(BigInteger[] a){return new BigInteger[]{a[0].negate(),a[1]};}
    private static BigInteger[] zero(){return new BigInteger[]{BigInteger.ZERO,BigInteger.ONE};}
    private static BigInteger[][] trim(BigInteger[][] a){int n=a.length;while(n>1&&a[n-1][0].signum()==0)n--;return Arrays.copyOf(a,n);}
    private static BigInteger[][] parse(String s){String[] t=s.split(",",-1);BigInteger[][] a=new BigInteger[t.length][];for(int i=0;i<t.length;i++)a[i]=rat(t[i]);return trim(a);}
    private static String format(BigInteger[] a){return a[1].equals(BigInteger.ONE)?a[0].toString():a[0]+"/"+a[1];}
    private static String format(BigInteger[][] a){StringJoiner j=new StringJoiner(",");for(var r:trim(a))j.add(format(r));return j.toString();}
    private static boolean isZero(BigInteger[][] a){return a.length==1&&a[0][0].signum()==0;}
    private static BigInteger[][] rem(BigInteger[][] a,BigInteger[][] b){a=a.clone();while(!isZero(a)&&a.length>=b.length){int d=a.length-b.length;var c=div(a[a.length-1],b[b.length-1]);for(int i=0;i<b.length;i++)a[i+d]=add(a[i+d],neg(mul(c,b[i])));a=trim(a);}return a;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String сложить(String a, String b) {
        var x=parse(a);var y=parse(b);BigInteger[][] z=new BigInteger[Math.max(x.length,y.length)][];for(int i=0;i<z.length;i++)z[i]=add(i<x.length?x[i]:zero(),i<y.length?y[i]:zero());return format(z);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String add(String a, String b) { return сложить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String умножить(String a, String b) {
        var x=parse(a);var y=parse(b);BigInteger[][] z=new BigInteger[Math.addExact(x.length,y.length)-1][];for(int i=0;i<z.length;i++)z[i]=zero();for(int i=0;i<x.length;i++)for(int j=0;j<y.length;j++)z[i+j]=add(z[i+j],mul(x[i],y[j]));return format(z);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String mul(String a, String b) { return умножить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String производная(String a) {
        var x=parse(a);if(x.length==1)return "0";BigInteger[][] z=new BigInteger[x.length-1][];for(int i=1;i<x.length;i++)z[i-1]=mul(x[i],new BigInteger[]{BigInteger.valueOf(i),BigInteger.ONE});return format(z);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String derivative(String a) { return производная(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String нод(String a, String b) {
        var x=parse(a);var y=parse(b);while(!isZero(y)){var z=rem(x,y);x=y;y=z;}if(isZero(x))return "0";var lead=x[x.length-1];for(int i=0;i<x.length;i++)x[i]=div(x[i],lead);return format(x);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String gcd(String a, String b) { return нод(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String значение(String a, String at) {
        var x=parse(a);var q=rat(at);var r=zero();for(int i=x.length-1;i>=0;i--)r=add(mul(r,q),x[i]);return format(r);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String evaluate(String a, String at) { return значение(a, at); }

    static String quotientExact(String a,String b){var x=parse(a);var y=parse(b);if(isZero(y))throw new ArithmeticException("Деление на ноль");BigInteger[][] q=new BigInteger[Math.max(1,x.length-y.length+1)][];Arrays.setAll(q,i->zero());while(!isZero(x)&&x.length>=y.length){int d=x.length-y.length;var c=div(x[x.length-1],y[y.length-1]);q[d]=c;for(int i=0;i<y.length;i++)x[i+d]=add(x[i+d],neg(mul(c,y[i])));x=trim(x);}if(!isZero(x))throw new ArithmeticException("Ненулевой остаток");return format(q);}

    static String remainderMod(String a,String b){var x=parse(a);var y=parse(b);if(y.length<2)throw new IllegalArgumentException("Модуль должен иметь положительную степень");return format(rem(x,y));}
    private static BigInteger[][] quotient(BigInteger[][] a,BigInteger[][] b){if(isZero(b))throw new ArithmeticException("Нулевой делитель");a=a.clone();BigInteger[][] q=new BigInteger[Math.max(1,a.length-b.length+1)][];Arrays.setAll(q,i->zero());while(!isZero(a)&&a.length>=b.length){int d=a.length-b.length;var c=div(a[a.length-1],b[b.length-1]);q[d]=c;for(int i=0;i<b.length;i++)a[i+d]=add(a[i+d],neg(mul(c,b[i])));a=trim(a);}return trim(q);}
    static String inverseMod(String a,String modulus){var m=parse(modulus);if(m.length<2)throw new IllegalArgumentException("Модуль");String r0=format(m),r1=format(rem(parse(a),m)),t0="0",t1="1";while(!r1.equals("0")){String q=format(quotient(parse(r0),parse(r1)));String r2=format(rem(parse(r0),parse(r1)));String t2=сложить(t0,умножить("-1",умножить(q,t1)));r0=r1;r1=r2;t0=t1;t1=t2;}var g=parse(r0);if(g.length!=1||isZero(g))throw new ArithmeticException("Необратимый элемент");return remainderMod(умножить(t0,format(div(new BigInteger[]{BigInteger.ONE,BigInteger.ONE},g[0]))),modulus);}
}
