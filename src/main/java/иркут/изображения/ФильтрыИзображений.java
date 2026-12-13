package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ФильтрыИзображений {
    private ФильтрыИзображений(){}
    private static Изображение map(Изображение src,java.util.function.UnaryOperator<Цвет> f){Изображение out=src.копия();int[] a=out.raw();for(int i=0;i<a.length;i++)a[i]=f.apply(Цвет.из_argb8888(a[i])).argb8888();return out;}
    private static int clamp(double x){return (int)Math.round(Math.max(0,Math.min(255,x)));}
    private static void finite(double x){if(!Double.isFinite(x))throw new IllegalArgumentException("Неконечный параметр");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение серый(Изображение src){return map(src,Цвет::серый);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение инверсия(Изображение src){return map(src,Цвет::инвертировать);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение порог(Изображение src,int threshold){if(threshold<0||threshold>255)throw new IllegalArgumentException();return map(src,c->{int q=c.серый().красный()>=threshold?255:0;return Цвет.из_rgba(q,q,q,c.альфа());});}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение яркость(Изображение src,double offset){finite(offset);return map(src,c->Цвет.из_rgba(clamp(c.красный()+offset),clamp(c.зелёный()+offset),clamp(c.синий()+offset),c.альфа()));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение контраст(Изображение src,double factor){if(!(factor>=0&&Double.isFinite(factor)))throw new IllegalArgumentException();return map(src,c->Цвет.из_rgba(clamp(127.5+(c.красный()-127.5)*factor),clamp(127.5+(c.зелёный()-127.5)*factor),clamp(127.5+(c.синий()-127.5)*factor),c.альфа()));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение насыщенность(Изображение src,double factor){if(!(factor>=0&&Double.isFinite(factor)))throw new IllegalArgumentException();return map(src,c->{double[] h=c.в_hsl();return Цвет.из_hsl(h[0],Math.min(100,h[1]*factor),h[2],c.альфа());});}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение оттенок(Изображение src,Цвет tint){return map(src,c->Цвет.из_rgba((c.красный()*tint.красный()+127)/255,(c.зелёный()*tint.зелёный()+127)/255,(c.синий()*tint.синий()+127)/255,(c.альфа()*tint.альфа()+127)/255));}
    
    private static long component(int p,int c){int a=p>>>24;return c==0?a:((p>>>(24-8*c))&255)*a;}
    private static int pixel(long[] s,long n){long a=s[0];if(a==0)return 0;int q=(int)((a+n/2)/n);if(q==0)return 0;return q<<24|((int)((s[1]+a/2)/a)<<16)|((int)((s[2]+a/2)/a)<<8)|(int)((s[3]+a/2)/a);}
    private static int[] blurPass(int[] src,int w,int h,int radius,boolean horizontal){int[] out=new int[src.length];int lines=horizontal?h:w,len=horizontal?w:h;long window=2L*radius+1;for(int l=0;l<lines;l++){long[] sum=new long[4];int first=src[horizontal?l*w:l],last=src[horizontal?l*w+len-1:(len-1)*w+l],end=Math.min(radius,len-1);for(int c=0;c<4;c++)sum[c]=(radius+1L)*component(first,c)+(radius-end)*component(last,c);for(int j=1;j<=end;j++){int p=src[horizontal?l*w+j:j*w+l];for(int c=0;c<4;c++)sum[c]+=component(p,c);}for(int j=0;j<len;j++){out[horizontal?l*w+j:j*w+l]=pixel(sum,window);int a=Math.max(0,j-radius),b=Math.min(len-1,j+radius+1);int pa=src[horizontal?l*w+a:a*w+l],pb=src[horizontal?l*w+b:b*w+l];for(int c=0;c<4;c++)sum[c]+=component(pb,c)-component(pa,c);}}return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение размытие(Изображение src,int radius){if(radius<0||radius>4096)throw new IllegalArgumentException("Радиус 0–4096");if(radius==0)return src.копия();return Изображение.из_argb(src.ширина(),src.высота(),blurPass(blurPass(src.raw(),src.ширина(),src.высота(),radius,true),src.ширина(),src.высота(),radius,false));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") private static Изображение blur(Изображение src,int radius){return размытие(src,radius);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение резкость(Изображение src,double amount){if(!(amount>=0&&Double.isFinite(amount)))throw new IllegalArgumentException();if(amount==0)return src.копия();Изображение low=blur(src,1),out=src.копия();int[] a=out.raw(),b=low.raw();for(int i=0;i<a.length;i++){int p=a[i],q=b[i];if((p>>>24)==0)continue;int rgb=p&0xff000000;for(int shift=0;shift<=16;shift+=8){int x=(p>>>shift)&255,y=(q>>>shift)&255;rgb|=clamp(x+amount*(x-y))<<shift;}a[i]=rgb;}return out;}
    
}
