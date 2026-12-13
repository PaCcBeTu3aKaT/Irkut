package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Гармонии на цветовом круге HSL; исходный цвет сохраняется первым. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class ЦветовыеГармонии {
    private ЦветовыеГармонии(){}
    private static Палитра смещения(Цвет цвет,double... углы){double[] h=цвет.в_hsl();Цвет[] результат=new Цвет[углы.length+1];результат[0]=цвет;for(int i=0;i<углы.length;i++)результат[i+1]=Цвет.из_hsl(h[0]+углы[i],h[1],h[2],цвет.альфа());return new Палитра(результат);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра дополнительная(Цвет цвет){return new Палитра(new Цвет[]{цвет,ЦветовыеМодели.дополнительный(цвет)});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра триадная(Цвет цвет){return new Палитра(ЦветовыеМодели.триада(цвет).toArray(Цвет[]::new));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра аналогичная(Цвет цвет,double угол){if(!(угол>=0&&угол<=180))throw new IllegalArgumentException("Угол 0–180");return смещения(цвет,-угол,угол);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра раздельно_дополнительная(Цвет цвет){return смещения(цвет,150,210);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра тетрадная(Цвет цвет){return смещения(цвет,90,180,270);}
}
