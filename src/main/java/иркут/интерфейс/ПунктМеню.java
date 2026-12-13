package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public class ПунктМеню {
    private String text;private boolean enabled=true,checked;private final boolean checkable,separator;private Runnable action=()->{};Меню parent;
    public ПунктМеню(String text){this(text,false,false);}protected ПунктМеню(String text,boolean checkable,boolean separator){this.text=Objects.requireNonNull(text);this.checkable=checkable;this.separator=separator;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ПунктМеню флажок(String text,boolean checked){var p=new ПунктМеню(text,true,false);p.checked=checked;return p;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ПунктМеню разделитель(){return new ПунктМеню("",false,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;}public void текст(String x){text=Objects.requireNonNull(x);}
    public boolean доступен(){return enabled;}public void доступен(boolean x){enabled=x;}
    public boolean переключаемый(){return checkable;}public boolean разделительный(){return separator;}public boolean отмечен(){return checked;}public void отмечен(boolean x){if(!checkable)throw new IllegalStateException("Не флажок");checked=x;}
    public void при_нажатии(Runnable x){action=Objects.requireNonNull(x);}
    public boolean нажать(){if(separator||this instanceof Меню)return false;for(ПунктМеню p=this;p!=null;p=p.parent)if(!p.enabled||(p instanceof Меню m&&m.bar!=null&&!m.bar.активен()))return false;if(checkable)checked=!checked;action.run();return true;}
}
