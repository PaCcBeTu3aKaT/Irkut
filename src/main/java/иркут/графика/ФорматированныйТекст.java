package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Неизменяемый текст со стилями отдельных диапазонов UTF-16. Стиль применяется к последующим добавляемым фрагментам. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class ФорматированныйТекст {
    private final String текст; private final java.util.List<Фрагмент> части;
    private record Фрагмент(int начало,int конец,Шрифт шрифт,Цвет цвет){}
    public ФорматированныйТекст(){текст="";части=java.util.List.of();}
    private ФорматированныйТекст(String t,java.util.List<Фрагмент> p){текст=t;части=java.util.List.copyOf(p);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ФорматированныйТекст добавить(String фрагмент,Шрифт шрифт,Цвет цвет){Objects.requireNonNull(фрагмент);Objects.requireNonNull(шрифт);Objects.requireNonNull(цвет);if((long)текст.length()+фрагмент.length()>100000||части.size()>=4096)throw new IllegalArgumentException("Бюджет текста");if(фрагмент.isEmpty())return this;var p=new java.util.ArrayList<>(части);p.add(new Фрагмент(текст.length(),текст.length()+фрагмент.length(),шрифт,цвет));return new ФорматированныйТекст(текст+фрагмент,p);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String текст(){return текст;}
    public int длина_utf16(){return текст.length();}
    java.text.AttributedString диапазон(int a,int b){var out=new java.text.AttributedString(текст.substring(a,b));for(var f:части){int x=Math.max(a,f.начало),y=Math.min(b,f.конец);if(x<y){out.addAttribute(java.awt.font.TextAttribute.FONT,f.шрифт.awt(),x-a,y-a);out.addAttribute(java.awt.font.TextAttribute.FOREGROUND,Кисть.awt(f.цвет),x-a,y-a);}}return out;}
    Font шрифт_строки(int i){for(var f:части)if(i>=f.начало&&i<f.конец)return f.шрифт.awt();return части.isEmpty()?new Font("SansSerif",Font.PLAIN,12):части.getLast().шрифт.awt();}
}
