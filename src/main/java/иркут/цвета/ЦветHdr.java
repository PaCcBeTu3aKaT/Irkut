package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Неизменяемый линейный RGB с компонентами выше единицы и независимой альфой 0–1; первичные цвета sRGB. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class ЦветHdr {
    private final double r,g,b,a;
    public ЦветHdr(double красный,double зелёный,double синий,double альфа){r=проверить(красный);g=проверить(зелёный);b=проверить(синий);a=Цвет.unit(альфа);}
    private static double проверить(double v){if(!Double.isFinite(v)||v<0)throw new IllegalArgumentException("HDR-компонента должна быть конечной и неотрицательной");return v;}
    public double красный(){return r;} public double зелёный(){return g;} public double синий(){return b;} public double альфа(){return a;}
    public double яркость(){return .2126*r+.7152*g+.0722*b;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static ЦветHdr из_цвета(Цвет цвет){return new ЦветHdr(Цвет.decode(цвет.красный()/255d),Цвет.decode(цвет.зелёный()/255d),Цвет.decode(цвет.синий()/255d),цвет.альфа()/255d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ЦветHdr экспозиция(double ступени){if(!(ступени>=-64&&ступени<=64))throw new IllegalArgumentException("Экспозиция -64–64 EV");double k=Math.pow(2,ступени);return new ЦветHdr(r*k,g*k,b*k,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет в_цвет(){return Цвет.из_нормализованного(Цвет.encode(Цвет.clip(r)),Цвет.encode(Цвет.clip(g)),Цвет.encode(Цвет.clip(b)),a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет рейнхард(){return Цвет.из_нормализованного(Цвет.encode(r/(1+r)),Цвет.encode(g/(1+g)),Цвет.encode(b/(1+b)),a);}
}
