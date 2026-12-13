package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Свёртка с повторением краевых пикселей. Положительные нормированные ядра обрабатывают премультиплированный линейный RGB и альфу. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ЯдроСвёртки {
    private final int w,h;private final double[] веса;private final boolean сглаживание;
    public ЯдроСвёртки(int ширина,int высота,double[] веса){if(ширина<1||высота<1||ширина>31||высота>31||ширина%2==0||высота%2==0||веса.length!=ширина*высота)throw new IllegalArgumentException("Нечётное ядро 1–31");w=ширина;h=высота;this.веса=веса.clone();double sum=0;boolean positive=true;for(double v:веса){if(!Double.isFinite(v)||Math.abs(v)>1024)throw new IllegalArgumentException("Недопустимый вес");sum+=v;positive&=v>=0;}сглаживание=positive&&Math.abs(sum-1)<1e-9;}
    public int ширина(){return w;} public int высота(){return h;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public double[] веса(){return веса.clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static ЯдроСвёртки среднее(int радиус){if(радиус<0||радиус>15)throw new IllegalArgumentException("Радиус 0–15");int n=2*радиус+1;double[] a=new double[n*n];java.util.Arrays.fill(a,1d/a.length);return new ЯдроСвёртки(n,n,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static ЯдроСвёртки резкость(){return new ЯдроСвёртки(3,3,new double[]{0,-1,0,-1,5,-1,0,-1,0});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static ЯдроСвёртки границы(){return new ЯдроСвёртки(3,3,new double[]{-1,-1,-1,-1,8,-1,-1,-1,-1});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение применить(Изображение источник){int iw=источник.ширина(),ih=источник.высота();if((long)iw*ih*w*h>250_000_000L)throw new IllegalArgumentException("Бюджет свёртки 250 млн отсчётов");var out=new Изображение(iw,ih);int[] src=источник.raw(),dst=out.raw();for(int y=0;y<ih;y++)for(int x=0;x<iw;x++){double a=0,r=0,g=0,b=0;for(int j=0;j<h;j++)for(int i=0;i<w;i++){int p=src[Math.max(0,Math.min(ih-1,y+j-h/2))*iw+Math.max(0,Math.min(iw-1,x+i-w/2))];double k=веса[j*w+i],alpha=(p>>>24)/255d;a+=k*alpha;double f=k*alpha;r+=f*ДокументИзображения.линейный(p>>>16&255);g+=f*ДокументИзображения.линейный(p>>>8&255);b+=f*ДокументИзображения.линейный(p&255);}int index=y*iw+x;double alpha=сглаживание?Math.max(0,Math.min(1,a)):(src[index]>>>24)/255d;int q=(int)Math.round(alpha*255);if(q!=0)dst[index]=q<<24|ДокументИзображения.кодировать(r/alpha)<<16|ДокументИзображения.кодировать(g/alpha)<<8|ДокументИзображения.кодировать(b/alpha);}return out;}
}
