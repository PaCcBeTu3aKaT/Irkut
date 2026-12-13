package иркут.изображения;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
/** Многослойный растровый документ; порядок от нижнего к верхнему, композиция в линейном sRGB. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ДокументИзображения {
    private final int w,h;private final java.util.ArrayList<СлойИзображения> слои=new java.util.ArrayList<>();private long пиксели;
    public ДокументИзображения(int ширина,int высота){Изображение.validateSize(ширина,высота);w=ширина;h=высота;}
    public int ширина(){return w;} public int высота(){return h;} public int количество(){return слои.size();}
    public void добавить(СлойИзображения слой){java.util.Objects.requireNonNull(слой);long n=(long)слой.ширина()*слой.высота();if(слои.size()>=64||пиксели+n>Изображение.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Бюджет слоёв: 64 слоя, 32 млн пикселей");слои.add(слой);пиксели+=n;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public СлойИзображения слой(int индекс){return слои.get(индекс);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public СлойИзображения удалить(int индекс){var s=слои.remove(индекс);пиксели-=(long)s.ширина()*s.высота();return s;}
    public void переместить(int откуда,int куда){java.util.Objects.checkIndex(куда,слои.size());var s=слои.remove(откуда);слои.add(куда,s);}
    private static double[] таблица(){double[] d=new double[256];for(int i=0;i<256;i++){double v=i/255d;d[i]=v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);}return d;}
    private static final double[] ЛИН=таблица();
    static int кодировать(double v){v=Math.max(0,Math.min(1,v));return (int)Math.round(255*(v<=.0031308?v*12.92:1.055*Math.pow(v,1/2.4)-.055));}
    static double линейный(int v){return ЛИН[v];}
    /** Сводит слои без промежуточного округления, блоками не более 4096 пикселей. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение свести(){
        var out=new Изображение(w,h);int[] p=out.raw();int cap=Math.min(w,4096);double[] a=new double[cap],r=new double[cap],g=new double[cap],b=new double[cap];
        for(int y=0;y<h;y++)for(int x0=0;x0<w;x0+=cap){
            int n=Math.min(cap,w-x0);java.util.Arrays.fill(a,0,n,0);java.util.Arrays.fill(r,0,n,0);java.util.Arrays.fill(g,0,n,0);java.util.Arrays.fill(b,0,n,0);
            for(var s:слои){
                if(!s.видимый()||s.непрозрачность()==0||y<s.у()||(long)y>=((long)s.у()+s.высота()))continue;
                int left=Math.max(x0,s.х()),right=(int)Math.min(x0+n,(long)s.х()+s.ширина());if(left>=right)continue;
                int[] src=s.пиксели();int row=(y-s.у())*s.ширина();var mode=s.режим();
                for(int x=left;x<right;x++){
                    int si=row+x-s.х(),i=x-x0,q=src[si];double sa=(q>>>24)/255d*s.непрозрачность()*s.покрытие(si);if(sa==0)continue;
                    double da=a[i],sr=ЛИН[q>>>16&255],sg=ЛИН[q>>>8&255],sb=ЛИН[q&255];
                    r[i]=композиция(r[i],sr,da,sa,mode);g[i]=композиция(g[i],sg,da,sa,mode);b[i]=композиция(b[i],sb,da,sa,mode);a[i]=sa+da*(1-sa);
                }
            }
            for(int i=0;i<n;i++){int alpha=(int)Math.round(a[i]*255);if(alpha>0)p[y*w+x0+i]=alpha<<24|кодировать(r[i]/a[i])<<16|кодировать(g[i]/a[i])<<8|кодировать(b[i]/a[i]);}
        }
        return out;
    }
    private static double композиция(double dst,double src,double da,double sa,РежимНаложения mode){if(da==0)return sa*src;return sa*(1-da)*src+sa*da*mode.смешать(dst/da,src)+(1-sa)*dst;}
}
