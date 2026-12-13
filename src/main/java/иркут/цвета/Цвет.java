package иркут.цвета;

import иркут.рантайм.IrkutMetadata;
import java.util.Locale;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, module="иркут.цвета")
public final class Цвет {
    private final int rgba;
    public Цвет(int r,int g,int b){this(r,g,b,255);}
    public Цвет(int r,int g,int b,int a){rgba=(channel(r)<<24)|(channel(g)<<16)|(channel(b)<<8)|channel(a);}
    private Цвет(int packed){rgba=packed;}
    static int channel(int x){if(x<0||x>255)throw new IllegalArgumentException("Компонента цвета вне 0–255: "+x);return x;}
    static double unit(double x){if(!(x>=0&&x<=1))throw new IllegalArgumentException("Значение вне 0–1: "+x);return x;}
    static int quantize(double x){return (int)Math.round(unit(x)*255);}
    static double clip(double x){return Math.max(0,Math.min(1,x));}
    static double decode(double x){return x<=0.04045?x/12.92:Math.pow((x+0.055)/1.055,2.4);}
    static double encode(double x){return x<=0.0031308?12.92*x:1.055*Math.pow(x,1/2.4)-0.055;}
    public int красный(){return rgba>>>24;}
    public int зелёный(){return rgba>>>16&255;}
    public int зеленый(){return зелёный();}
    public int синий(){return rgba>>>8&255;}
    public int альфа(){return rgba&255;}
    
    
    
    
    private float r(){return красный()/255f;}
    private float g(){return зелёный()/255f;}
    private float b(){return синий()/255f;}
    private float a(){return альфа()/255f;}
    public int rgba8888(){return rgba;}
    public int argb8888(){return Integer.rotateRight(rgba,8);}
    public int abgr8888(){return Integer.reverseBytes(rgba);}
    public int rgb888(){return rgba>>>8;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет rgb(int r,int g,int b){return new Цвет(r,g,b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет rgba(int r,int g,int b,int a){return new Цвет(r,g,b,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_rgb(int r,int g,int b){return rgb(r,g,b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_rgba(int r,int g,int b,int a){return rgba(r,g,b,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_rgba8888(int x){return new Цвет(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_argb8888(int x){return new Цвет(Integer.rotateLeft(x,8));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_abgr8888(int x){return new Цвет(Integer.reverseBytes(x));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_rgb888(int x){if((x&0xff000000)!=0)throw new IllegalArgumentException("RGB888 вне 24 бит");return new Цвет(x<<8|255);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_нормализованного(double r,double g,double b,double a){return rgba(quantize(r),quantize(g),quantize(b),quantize(a));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    private static Цвет hex(String text){String s=Objects.requireNonNull(text).strip();if(s.startsWith("#"))s=s.substring(1);int n=s.length();if(n!=3&&n!=4&&n!=6&&n!=8)throw new IllegalArgumentException("Ожидается HEX RGB/RGBA: "+text);long value=0;for(int i=0;i<n;i++){char c=s.charAt(i);int q=c>='0'&&c<='9'?c-'0':c>='a'&&c<='f'?c-'a'+10:c>='A'&&c<='F'?c-'A'+10:-1;if(q<0)throw new IllegalArgumentException("Неверный HEX: "+text);value=n<=4?(value<<8)|(q*17):(value<<4)|q;}if(n==3||n==6)value=value<<8|255;return new Цвет((int)value);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет из_hex(String s){return hex(s);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String в_hex_rgb(){return String.format(Locale.ROOT,"#%06X",rgb888());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String в_hex_rgba(){return String.format(Locale.ROOT,"#%08X",rgba);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String в_hex(){return альфа()==255?в_hex_rgb():в_hex_rgba();}
    static double hue(double h){if(!Double.isFinite(h))throw new IllegalArgumentException("Неконечный оттенок");double x=h%360;if(x<0)x+=360;return x==360?0:x;}
    static double percentage(double p){if(!(p>=0&&p<=100))throw new IllegalArgumentException("Процент вне 0–100");return p/100;}
    private static Цвет chroma(double h,double c,double m,int a){double u=hue(h)/60,x=c*(1-Math.abs(u%2-1));double r=0,g=0,b=0;switch((int)u){case 0:r=c;g=x;break;case 1:r=x;g=c;break;case 2:g=c;b=x;break;case 3:g=x;b=c;break;case 4:r=x;b=c;break;default:r=c;b=x;}return rgba(quantize(clip(r+m)),quantize(clip(g+m)),quantize(clip(b+m)),a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет hsv(double h,double s,double v){return hsv(h,s,v,255);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет hsv(double h,double s,double v,int a){s=percentage(s);v=percentage(v);double c=v*s;return chroma(h,c,v-c,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет hsl(double h,double s,double l){return hsl(h,s,l,255);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет hsl(double h,double s,double l,int a){s=percentage(s);l=percentage(l);double c=(1-Math.abs(2*l-1))*s;return chroma(h,c,l-c/2,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Цвет cmyk(double c,double m,double y,double k){c=percentage(c);m=percentage(m);y=percentage(y);k=percentage(k);return из_нормализованного((1-c)*(1-k),(1-m)*(1-k),(1-y)*(1-k),1);}
    private double[] model(boolean hsl){double r=красный()/255d,g=зелёный()/255d,b=синий()/255d,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),d=max-min,h=0;if(d!=0){h=max==r?60*((g-b)/d):max==g?60*((b-r)/d+2):60*((r-g)/d+4);h=hue(h);}double l=(max+min)/2,s=d==0?0:hsl?d/(1-Math.abs(2*l-1)):d/max;return new double[]{h,clip(s)*100,clip(hsl?l:max)*100};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] в_hsv(){return model(false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] в_hsl(){return model(true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] в_cmyk(){double r=красный()/255d,g=зелёный()/255d,b=синий()/255d,max=Math.max(r,Math.max(g,b));return max==0?new double[]{0,0,0,100}:new double[]{100*((max-r)/max),100*((max-g)/max),100*((max-b)/max),100*(1-max)};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет с_альфой(int a){return rgba(красный(),зелёный(),синий(),a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет непрозрачность(double percent){return с_альфой(quantize(percentage(percent)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет прозрачность(double percent){return с_альфой(quantize(1-percentage(percent)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Цвет смешать(Цвет other,double t){unit(t);return rgba((int)Math.round(красный()+(other.красный()-красный())*t),(int)Math.round(зелёный()+(other.зелёный()-зелёный())*t),(int)Math.round(синий()+(other.синий()-синий())*t),(int)Math.round(альфа()+(other.альфа()-альфа())*t));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Цвет смешать_линейно(Цвет other,double t){unit(t);if(t==0)return this;if(t==1)return other;double a=альфа()/255d,b=other.альфа()/255d,alpha=a*(1-t)+b*t;if(alpha==0)return rgba(0,0,0,0);return rgba(linearMix(красный(),other.красный(),a,b,t,alpha),linearMix(зелёный(),other.зелёный(),a,b,t,alpha),linearMix(синий(),other.синий(),a,b,t,alpha),quantize(clip(alpha)));}
    private static int linearMix(int x,int y,double a,double b,double t,double alpha){return quantize(clip(encode((decode(x/255d)*a*(1-t)+decode(y/255d)*b*t)/alpha)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Цвет поверх(Цвет background){double s=альфа()/255d,d=background.альфа()/255d*(1-s),a=s+d;if(a==0)return rgba(0,0,0,0);if(s==0)return background;if(d==0)return this;return rgba(composite(красный(),background.красный(),s,d,a),composite(зелёный(),background.зелёный(),s,d,a),composite(синий(),background.синий(),s,d,a),quantize(clip(a)));}
    private static int composite(int x,int y,double s,double d,double a){return quantize(clip(encode((decode(x/255d)*s+decode(y/255d)*d)/a)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет инвертировать(){return rgba(255-красный(),255-зелёный(),255-синий(),альфа());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет осветлить(double t){unit(t);return смешать( rgba(255,255,255,альфа()),t);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет затемнить(double t){unit(t);return смешать(rgba(0,0,0,альфа()),t);}
    public double яркость(){return .2126*decode(красный()/255d)+.7152*decode(зелёный()/255d)+.0722*decode(синий()/255d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет серый(){int q=quantize(clip(encode(яркость())));return rgba(q,q,q,альфа());}
    public double контраст(Цвет other){if(альфа()!=255||other.альфа()!=255)throw new IllegalArgumentException("Сначала наложите полупрозрачные цвета на непрозрачный фон");double a=яркость(),b=other.яркость();return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет цвет_текста(){if(альфа()!=255)throw new IllegalArgumentException("Фон должен быть непрозрачным");double y=яркость();return y>.179128784747792?rgb(0,0,0):rgb(255,255,255);}
    @Override public boolean equals(Object obj){return obj instanceof Цвет x&&x.rgba==rgba;}
    @Override public int hashCode(){return rgba;}
    @Override public String toString(){return в_hex();}

    public float красный_нормализованный(){return r();} public float зелёный_нормализованный(){return g();} public float синий_нормализованный(){return b();} public float альфа_нормализованная(){return a();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет из_hsv(double h,double s,double v){return hsv(h,s,v);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет из_hsv(double h,double s,double v,int a){return hsv(h,s,v,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет из_hsl(double h,double s,double l){return hsl(h,s,l);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет из_hsl(double h,double s,double l,int a){return hsl(h,s,l,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Цвет из_cmyk(double c,double m,double y,double k){return cmyk(c,m,y,k);}
}
