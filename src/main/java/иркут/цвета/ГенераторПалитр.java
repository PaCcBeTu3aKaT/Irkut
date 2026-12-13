package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Детерминированное построение цветовых шкал. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class ГенераторПалитр {
    private ГенераторПалитр(){}
    private static void проверить(int количество){if(количество<2||количество>4096)throw new IllegalArgumentException("Количество 2–4096");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра градиент(Цвет начало,Цвет конец,int количество){проверить(количество);Цвет[] ряд=new Цвет[количество];for(int i=0;i<количество;i++)ряд[i]=ЦветовыеМодели.смешать_оклаб(начало,конец,i/(количество-1d));ряд[0]=начало;ряд[количество-1]=конец;return new Палитра(ряд);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра монохромная(Цвет основа,int количество){проверить(количество);double[] h=основа.в_hsl();Цвет[] ряд=new Цвет[количество];for(int i=0;i<количество;i++)ряд[i]=Цвет.из_hsl(h[0],h[1],100*i/(количество-1d),основа.альфа());return new Палитра(ряд);}
}
