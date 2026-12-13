package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Гистограммы RGBA и линейной яркости, полностью прозрачные RGB исключаются. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ГистограммаИзображения {
    private final long[][] h=new long[5][256];private final long видимые;
    public ГистограммаИзображения(Изображение изображение){long n=0;for(int p:изображение.raw()){int a=p>>>24;h[3][a]++;if(a==0)continue;n++;int r=p>>>16&255,g=p>>>8&255,b=p&255;h[0][r]++;h[1][g]++;h[2][b]++;h[4][ДокументИзображения.кодировать(.2126*ДокументИзображения.линейный(r)+.7152*ДокументИзображения.линейный(g)+.0722*ДокументИзображения.линейный(b))]++;}видимые=n;}
    public long видимые_пиксели(){return видимые;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public long[] красный(){return h[0].clone();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public long[] зелёный(){return h[1].clone();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public long[] синий(){return h[2].clone();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public long[] альфа(){return h[3].clone();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public long[] яркость(){return h[4].clone();}
    public int процентиль_яркости(double доля){if(!(доля>=0&&доля<=1)||видимые==0)throw new IllegalArgumentException("Доля 0–1 и непустая гистограмма");long цель=Math.max(1,(long)Math.ceil(доля*видимые)),sum=0;for(int i=0;i<256;i++){sum+=h[4][i];if(sum>=цель)return i;}return 255;}
}
