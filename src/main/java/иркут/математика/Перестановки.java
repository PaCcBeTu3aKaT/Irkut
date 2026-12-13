package иркут.математика;

import java.math.BigInteger;

public final class Перестановки {
    private Перестановки() {}
    private static void validate(int[] p) {
        if(p==null || p.length>1_000_000) throw new IllegalArgumentException("Размер перестановки");
        boolean[] seen=new boolean[p.length];
        for(int x:p){if(x<0||x>=p.length||seen[x])throw new IllegalArgumentException("Некорректная перестановка");seen[x]=true;}
    }
    public static int[] тождественная(int n){if(n<0||n>1_000_000)throw new IllegalArgumentException("Размер");int[] p=new int[n];for(int i=0;i<n;i++)p[i]=i;return p;}
    public static int[] identity(int n){return тождественная(n);}
    public static int[] композиция(int[] p,int[] q){validate(p);validate(q);if(p.length!=q.length)throw new IllegalArgumentException("Размеры");int[] r=new int[p.length];for(int i=0;i<r.length;i++)r[i]=p[q[i]];return r;}
    public static int[] compose(int[] p,int[] q){return композиция(p,q);}
    public static int[] обратная(int[] p){validate(p);int[] q=new int[p.length];for(int i=0;i<p.length;i++)q[p[i]]=i;return q;}
    public static int[] inverse(int[] p){return обратная(p);}
    public static int знак(int[] p){validate(p);boolean[] seen=new boolean[p.length];int cycles=0;for(int i=0;i<p.length;i++)if(!seen[i]){cycles++;for(int j=i;!seen[j];j=p[j])seen[j]=true;}return ((p.length-cycles)&1)==0?1:-1;}
    public static int sign(int[] p){return знак(p);}
    public static BigInteger порядок(int[] p){validate(p);boolean[] seen=new boolean[p.length];BigInteger result=BigInteger.ONE;for(int i=0;i<p.length;i++)if(!seen[i]){int k=0;for(int j=i;!seen[j];j=p[j]){seen[j]=true;k++;}BigInteger len=BigInteger.valueOf(k);result=result.divide(result.gcd(len)).multiply(len);}return result;}
    public static BigInteger order(int[] p){return порядок(p);}
    public static int[] степень(int[] p,long exponent){validate(p);int[] r=new int[p.length],cycle=new int[p.length];boolean[] seen=new boolean[p.length];for(int i=0;i<p.length;i++)if(!seen[i]){int n=0;for(int j=i;!seen[j];j=p[j]){seen[j]=true;cycle[n++]=j;}int shift=(int)Math.floorMod(exponent,(long)n);for(int j=0;j<n;j++)r[cycle[j]]=cycle[(j+shift)%n];}return r;}
    public static int[] pow(int[] p,long exponent){return степень(p,exponent);}
}
