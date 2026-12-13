package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class МногострочноеПоле extends ПолеТекста {
    private boolean wrap=true;private int rows=4;
    public МногострочноеПоле(){}public МногострочноеПоле(String text){super(text);}
    public boolean перенос_строк(){return wrap;}public void перенос_строк(boolean x){wrap=x;}
    public int строки(){return rows;}public void строки(int x){if(x<1)throw new IllegalArgumentException("Число строк");rows=x;}
}
