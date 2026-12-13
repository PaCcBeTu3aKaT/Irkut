package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ОтображениеСубтитров {
 private ДорожкаСубтитров track;private boolean enabled=true;
 public ОтображениеСубтитров(ДорожкаСубтитров track){this.track=java.util.Objects.requireNonNull(track);}
 public void дорожка(ДорожкаСубтитров t){track=java.util.Objects.requireNonNull(t);} public void включить(boolean value){enabled=value;} public boolean включено(){return enabled;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public java.util.List<РепликаСубтитров> активные(long ms){return enabled?track.активные(ms):java.util.List.of();}
 public void рисовать(иркут.графика.Холст canvas,long ms,double width,double height,иркут.графика.Шрифт font,иркут.цвета.Цвет color,иркут.цвета.Цвет background){if(!Double.isFinite(width)||!Double.isFinite(height)||width<=0||height<=0)throw new IllegalArgumentException("Размер");var lines=new java.util.ArrayList<String>();for(var cue:активные(ms))for(String line:cue.текст().split("\n",-1)){if(lines.size()>=64)throw new IllegalStateException("Лимит строк");lines.add(line);}double lineHeight=font.размер()*1.35;double y=height-lineHeight*(lines.size()+.3);for(String line:lines){double w=canvas.ширина_текста(line,font);double x=(width-w)*.5;canvas.заливка_прямоугольника(x-4,y-font.размер(),w+8,lineHeight,background);canvas.текст(line,x,y,font,color);y+=lineHeight;}}
}
