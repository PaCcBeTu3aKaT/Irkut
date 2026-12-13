package иркут.наука.внутреннее;

public final class Сетка {
    private Сетка(){}
    public static int size(int[] shape){if(shape.length==0)throw new IllegalArgumentException("Размер сетки");int n=1;for(int s:shape){if(s<1)throw new IllegalArgumentException("Размер сетки");n=Math.multiplyExact(n,s);}return n;}
    public static int[] shape(double[] sizes,int n,int minimum){if(minimum<1||sizes.length==0)throw new IllegalArgumentException("Размер сетки");int[] a=new int[sizes.length];for(int i=0;i<a.length;i++){double v=sizes[i];if(v<minimum||v>Integer.MAX_VALUE||v!=(int)v)throw new IllegalArgumentException("Размер сетки");a[i]=(int)v;}if(size(a)!=n)throw new IllegalArgumentException("Размер сетки");return a;}
    public static int[] stride(int[] a){size(a);int[] s=new int[a.length];s[0]=1;for(int i=1;i<a.length;i++)s[i]=Math.multiplyExact(s[i-1],a[i-1]);return s;}
    public static int neighbor(int i,int k,int delta,int[] a,int[] s){int q=i/s[k]%a[k];int n=a[k];if(delta==1)return i+(q==n-1?1-n:1)*s[k];if(delta==-1)return i+(q==0?n-1:-1)*s[k];return i+((int)Math.floorMod((long)q+delta,(long)n)-q)*s[k];}
}
