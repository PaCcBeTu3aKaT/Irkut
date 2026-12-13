package иркут.изображения;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
/** Неразрушающие операции над RGB, альфа сохраняется. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class КоррекцияИзображения {
    private КоррекцияИзображения(){}
    private static Изображение таблицы(Изображение src,int[] r,int[] g,int[] b){var out=src.копия();int[] p=out.raw();for(int i=0;i<p.length;i++){int q=p[i];p[i]=(q&0xff000000)|r[q>>>16&255]<<16|g[q>>>8&255]<<8|b[q&255];}return out;}
    private static int[] кривая(double[] x,double[] y){if(x.length<2||x.length!=y.length||x.length>256||x[0]!=0||x[x.length-1]!=1)throw new IllegalArgumentException("Кривая: точки от 0 до 1");for(int i=0;i<x.length;i++)if(!(x[i]>=0&&x[i]<=1&&y[i]>=0&&y[i]<=1)||(i>0&&x[i]<=x[i-1]))throw new IllegalArgumentException("Некорректная кривая");int[] out=new int[256];int j=0;for(int i=0;i<256;i++){double v=i/255d;while(j<x.length-2&&v>x[j+1])j++;out[i]=(int)Math.round(255*(y[j]+(y[j+1]-y[j])*(v-x[j])/(x[j+1]-x[j])));}return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение кривые(Изображение изображение,double[] вход,double[] выход){int[] lut=кривая(вход,выход);return таблицы(изображение,lut,lut,lut);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение уровни(Изображение изображение,double чёрный,double белый,double гамма){if(!(чёрный>=0&&белый<=1&&чёрный<белый&&гамма>0&&гамма<=100))throw new IllegalArgumentException("Уровни: 0≤чёрный<белый≤1, гамма (0,100]");int[] t=new int[256];for(int i=0;i<256;i++)t[i]=(int)Math.round(255*Math.pow(Math.max(0,Math.min(1,(i/255d-чёрный)/(белый-чёрный))),1/гамма));return таблицы(изображение,t,t,t);}
    private static int[] усиление(double k){if(!(k>=0&&k<=Math.pow(2,64)))throw new IllegalArgumentException("Усиление вне диапазона");int[] t=new int[256];for(int i=0;i<256;i++)t[i]=ДокументИзображения.кодировать(ДокументИзображения.линейный(i)*k);return t;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение экспозиция(Изображение изображение,double ступени){if(!(ступени>=-64&&ступени<=64))throw new IllegalArgumentException("Экспозиция -64–64 EV");int[] t=усиление(Math.pow(2,ступени));return таблицы(изображение,t,t,t);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение баланс_белого(Изображение изображение,double красный,double зелёный,double синий){return таблицы(изображение,усиление(красный),усиление(зелёный),усиление(синий));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра палитра(Изображение изображение,int количество){return КвантизацияЦветов.из_argb(изображение.raw(),количество);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение квантизировать(Изображение изображение,Палитра палитра){if(палитра.количество()>256)throw new IllegalArgumentException("Не более 256 цветов");var out=изображение.копия();int[] p=out.raw(),цвета=new int[палитра.количество()];for(int i=0;i<цвета.length;i++)цвета[i]=палитра.цвет(i).rgb888();if((long)p.length*цвета.length>250_000_000L)throw new IllegalArgumentException("Бюджет квантизации 250 млн сравнений");for(int i=0;i<p.length;i++){int q=p[i],a=q>>>24;if(a==0){p[i]=0;continue;}int best=0,dist=Integer.MAX_VALUE;for(int c:цвета){int r=(q>>>16&255)-(c>>>16&255),g=(q>>>8&255)-(c>>>8&255),b=(q&255)-(c&255),d=r*r+g*g+b*b;if(d<dist){dist=d;best=c;}}p[i]=a<<24|best;}return out;}
}
