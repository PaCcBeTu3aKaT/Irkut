package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Неразрушающие эффекты: separable box blur в линейном премультиплированном RGB, цветная обводка и свечение на исходном холсте. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class ГрафическийЭффект {
    private ГрафическийЭффект(){}
    private static double лин(int v){double x=v/255d;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
    private static int код(double x){x=Math.max(0,Math.min(1,x));return (int)Math.round(255*(x<=.0031308?12.92*x:1.055*Math.pow(x,1/2.4)-.055));}
    private static void лимит(Изображение im,int r){if(r<0||r>128||(long)im.ширина()*im.высота()>4_000_000)throw new IllegalArgumentException("Радиус 0–128, бюджет 4 млн пикселей");}
    private static void проход(float[] a,float[] b,int w,int h,int r,boolean horizontal){int len=horizontal?w:h,lines=horizontal?h:w;for(int l=0;l<lines;l++){double sum=0;for(int i=0;i<=Math.min(r,len-1);i++)sum+=a[horizontal?l*w+i:i*w+l];for(int i=0;i<len;i++){b[horizontal?l*w+i:i*w+l]=(float)(sum/(2*r+1));int left=i-r,right=i+r+1;if(left>=0)sum-=a[horizontal?l*w+left:left*w+l];if(right<len)sum+=a[horizontal?l*w+right:right*w+l];}}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение размытие(Изображение изображение,int радиус){лимит(изображение,радиус);if(радиус==0)return изображение.копия();int w=изображение.ширина(),h=изображение.высота(),n=w*h;int[] p=изображение.в_argb(),out=new int[n];float[] a=new float[n],b=new float[n],alpha=new float[n];for(int k=0;k<4;k++){int shift=24-k*8;for(int i=0;i<n;i++){float al=(p[i]>>>24)/255f;a[i]=k==0?al:(float)(al*лин(p[i]>>>shift&255));}проход(a,b,w,h,радиус,true);проход(b,a,w,h,радиус,false);for(int i=0;i<n;i++){if(k==0){alpha[i]=a[i];out[i]=Math.round(255*Math.max(0,Math.min(1,a[i])))<<24;}else if((out[i]>>>24)!=0&&alpha[i]>0)out[i]|=код(a[i]/alpha[i])<<shift;}}return Изображение.из_argb(w,h,out);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение тень(Изображение источник,Цвет цвет,int dx,int dy,int радиус){лимит(источник,радиус);int w=источник.ширина(),h=источник.высота(),n=w*h;int[] p=источник.в_argb(),out=new int[n];float[] a=new float[n],b=new float[n];for(int i=0;i<n;i++)a[i]=(p[i]>>>24)/255f;проход(a,b,w,h,радиус,true);проход(b,a,w,h,радиус,false);for(int y=0;y<h;y++)for(int x=0;x<w;x++){long sx=(long)x-dx,sy=(long)y-dy;if(sx>=0&&sx<w&&sy>=0&&sy<h){int al=Math.round(цвет.альфа()*Math.max(0,Math.min(1,a[(int)(sy*w+sx)])));if(al!=0)out[y*w+x]=al<<24|цвет.rgb888();}}var result=Изображение.из_argb(w,h,out);result.наложить(источник,0,0);return result;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение свечение(Изображение источник,Цвет цвет,int радиус){return тень(источник,цвет,0,0,радиус);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение обводка(Изображение источник,Цвет цвет,int радиус){лимит(источник,радиус);int w=источник.ширина(),h=источник.высота();int[] p=источник.в_argb(),out=new int[p.length];byte[] a=new byte[p.length];for(int i=0;i<a.length;i++)a[i]=(byte)(p[i]>>>24);var m=МорфологияИзображений.дилатация(new МаскаИзображения(w,h,a),радиус).в_массив();for(int i=0;i<a.length;i++){int al=Math.round((m[i]&255)*цвет.альфа()/255f);if(al>0)out[i]=al<<24|цвет.rgb888();}var result=Изображение.из_argb(w,h,out);result.наложить(источник,0,0);return result;}
}
