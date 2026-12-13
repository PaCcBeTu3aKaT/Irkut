package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Приближённый цвет излучателя абсолютно чёрного тела, 1000–40000 K; не спектральная модель. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class ЦветоваяТемпература {
    private ЦветоваяТемпература(){}
    private static int канал(double v){return (int)Math.round(Math.max(0,Math.min(255,v)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_кельвинов(double температура){if(!(температура>=1000&&температура<=40000))throw new IllegalArgumentException("Температура 1000–40000 K");double t=температура/100;double r=t<=66?255:329.698727446*Math.pow(t-60,-0.1332047592),g=t<=66?99.4708025861*Math.log(t)-161.1195681661:288.1221695283*Math.pow(t-60,-0.0755148492),b=t>=66?255:t<=19?0:138.5177312231*Math.log(t-10)-305.0447927307;return Цвет.из_rgb(канал(r),канал(g),канал(b));}
}
