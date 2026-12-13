package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КодыРидаСоломона {
    private КодыРидаСоломона() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор кодировать(Вектор data, int parity) {
        require(parity>=1&&parity<=254&&data.size()<=255-parity);int[] g={1};int root=1;for(int i=0;i<parity;i++){int[] next=new int[g.length+1];for(int j=0;j<g.length;j++){next[j]^=g[j];next[j+1]^=mul(g[j],root);}g=next;root=mul(root,2);}int[] a=new int[data.size()+parity];for(int i=0;i<data.size();i++)a[i]=symbol(data.get(i));for(int i=0;i<data.size();i++){int q=a[i];for(int j=0;j<g.length;j++)a[i+j]^=mul(g[j],q);}double[] out=new double[a.length];for(int i=0;i<data.size();i++)out[i]=data.get(i);for(int i=data.size();i<a.length;i++)out[i]=a[i];return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор encode(Вектор data, int parity) { return кодировать(data, parity); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор синдромы(Вектор code, int parity) {
        require(parity>=1&&parity<code.size()&&code.size()<=255);double[] out=new double[parity];int root=1;for(int i=0;i<parity;i++){int s=0;for(int j=0;j<code.size();j++)s=mul(s,root)^symbol(code.get(j));out[i]=s;root=mul(root,2);}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор syndromes(Вектор code, int parity) { return синдромы(code, parity); }
    private static int symbol(double q){require(q>=0&&q<=255&&q==Math.rint(q));return (int)q;}
    private static int mul(int a,int b){int r=0;while(b!=0){if((b&1)!=0)r^=a;b>>>=1;a<<=1;if((a&256)!=0)a^=0x11d;}return r;}

}
