package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Цветокоррекция с сохранением альфа-канала. Усиление и экспозиция выполняются в линейном RGB. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class КоррекцияЦвета {
    private КоррекцияЦвета(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет экспозиция(Цвет цвет,double ступени){return ЦветHdr.из_цвета(цвет).экспозиция(ступени).в_цвет();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет усиление(Цвет цвет,double красный,double зелёный,double синий){double[] k={красный,зелёный,синий};for(double v:k)if(!(v>=0&&v<=256))throw new IllegalArgumentException("Усиление 0–256");var c=ЦветHdr.из_цвета(цвет);return new ЦветHdr(c.красный()*красный,c.зелёный()*зелёный,c.синий()*синий,c.альфа()).в_цвет();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет гамма(Цвет цвет,double гамма){if(!(гамма>0&&гамма<=100))throw new IllegalArgumentException("Гамма (0,100]");return Цвет.из_нормализованного(Math.pow(цвет.красный()/255d,1/гамма),Math.pow(цвет.зелёный()/255d,1/гамма),Math.pow(цвет.синий()/255d,1/гамма),цвет.альфа()/255d);}
}
