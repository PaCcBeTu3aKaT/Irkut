package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Неизменяемая восьмибитная маска покрытия; ноль прозрачен, 255 непрозрачен. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class МаскаИзображения {
    private final int w,h; private final byte[] данные;
    public МаскаИзображения(int ширина,int высота,byte[] покрытие){Изображение.validateSize(ширина,высота);if(покрытие.length!=ширина*высота)throw new IllegalArgumentException("Размер маски");w=ширина;h=высота;данные=покрытие.clone();}
    public int ширина(){return w;} public int высота(){return h;}
    public int покрытие(int x,int y){if(x<0||x>=w||y<0||y>=h)throw new IndexOutOfBoundsException();return данные[y*w+x]&255;}
    int покрытие(int i){return данные[i]&255;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public byte[] в_массив(){return данные.clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения заполнить(int ширина,int высота,int покрытие){Изображение.validateSize(ширина,высота);if(покрытие<0||покрытие>255)throw new IllegalArgumentException("Покрытие 0–255");byte[] b=new byte[ширина*высота];java.util.Arrays.fill(b,(byte)покрытие);return new МаскаИзображения(ширина,высота,b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения из_альфы(Изображение изображение){int[] p=изображение.raw();byte[] b=new byte[p.length];for(int i=0;i<p.length;i++)b[i]=(byte)(p[i]>>>24);return new МаскаИзображения(изображение.ширина(),изображение.высота(),b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public МаскаИзображения инвертировать(){byte[] b=new byte[данные.length];for(int i=0;i<b.length;i++)b[i]=(byte)(255-покрытие(i));return new МаскаИзображения(w,h,b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение применить(Изображение изображение){if(изображение.ширина()!=w||изображение.высота()!=h)throw new IllegalArgumentException("Размер маски не совпадает");var out=изображение.копия();int[] p=out.raw();for(int i=0;i<p.length;i++){int a=((p[i]>>>24)*покрытие(i)+127)/255;p[i]=a==0?0:(p[i]&0xffffff)|a<<24;}return out;}
}
