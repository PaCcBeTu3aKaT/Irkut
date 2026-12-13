package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Многострочная вёрстка Java2D TextLayout с Unicode/BiDi, переносом по ширине и метриками строк. Координата y задаёт верх блока. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class ТекстовыйБлок {
    private final ФорматированныйТекст текст;private final float ширина;private final ВыравниваниеТекста выравнивание;
    private final java.util.List<Строка> строки;private final double высота;
    private record Строка(java.awt.font.TextLayout макет,float x,float y){}
    public ТекстовыйБлок(ФорматированныйТекст текст,double ширина,ВыравниваниеТекста выравнивание){this.текст=Objects.requireNonNull(текст);if(!(ширина>=1&&ширина<=100000))throw new IllegalArgumentException("Ширина 1–100000");this.ширина=(float)ширина;this.выравнивание=Objects.requireNonNull(выравнивание);var frc=new java.awt.font.FontRenderContext(null,true,true);var lines=new java.util.ArrayList<Строка>();float y=0;String s=текст.текст();int start=0;while(start<=s.length()){int end=s.indexOf('\n',start);if(end<0)end=s.length();int stop=end>start&&s.charAt(end-1)=='\r'?end-1:end;if(stop==start){var lm=текст.шрифт_строки(start).getLineMetrics(" ",frc);y+=lm.getHeight();lines.add(new Строка(null,0,y));}else{var it=текст.диапазон(start,stop).getIterator();var meas=new java.awt.font.LineBreakMeasurer(it,frc);while(meas.getPosition()<it.getEndIndex()){int before=meas.getPosition();var layout=meas.nextLayout(this.ширина);if(layout==null||meas.getPosition()<=before)throw new IllegalStateException("Нет прогресса вёрстки");y+=layout.getAscent();float x=switch(выравнивание){case ЛЕВОЕ->0;case ЦЕНТР->(this.ширина-layout.getAdvance())/2;case ПРАВОЕ->this.ширина-layout.getAdvance();};lines.add(new Строка(layout,x,y));y+=layout.getDescent()+layout.getLeading();}}if(end==s.length())break;start=end+1;}строки=java.util.List.copyOf(lines);высота=y;}
    public double ширина(){return ширина;}public double высота(){return высота;}public int строк(){return строки.size();}
    public void рисовать(Холст холст,double x,double y){Фигуры.finite(x,y);холст.рисовать_блок(this,x,y);}
    void рисовать(Graphics2D g,double x,double y){Graphics2D a=(Graphics2D)g.create();try{a.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);a.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);for(var s:строки)if(s.макет!=null)s.макет.draw(a,(float)x+s.x,(float)y+s.y);}finally{a.dispose();}}
}
