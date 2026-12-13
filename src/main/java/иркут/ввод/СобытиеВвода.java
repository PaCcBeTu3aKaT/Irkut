package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class СобытиеВвода {
    final ТипСобытияВвода type; final int code, device; final double x,y; final String text;
    СобытиеВвода(ТипСобытияВвода type,int code,int device,double x,double y,String text){this.type=type;this.code=code;this.device=device;this.x=x;this.y=y;this.text=text;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ТипСобытияВвода тип(){return type;} 
    public int код(){return code;} 
    public int устройство(){return device;} 
    public double х(){return x;} public double у(){return y;}  
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Клавиша клавиша(){if(type!=ТипСобытияВвода.КЛАВИША_НАЖАТА&&type!=ТипСобытияВвода.КЛАВИША_ОТПУЩЕНА)throw new IllegalStateException("Не событие клавиатуры");return Клавиша.values()[code];}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КнопкаМыши кнопка_мыши(){if(type!=ТипСобытияВвода.МЫШЬ_НАЖАТА&&type!=ТипСобытияВвода.МЫШЬ_ОТПУЩЕНА)throw new IllegalStateException("Не событие кнопки мыши");return КнопкаМыши.values()[code];}
}
