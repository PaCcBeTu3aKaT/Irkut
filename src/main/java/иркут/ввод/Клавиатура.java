package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class Клавиатура {
    final BitSet held,pressed,released; final String text;
    Клавиатура(BitSet h,BitSet p,BitSet r,String t){held=(BitSet)h.clone();pressed=(BitSet)p.clone();released=(BitSet)r.clone();text=t;}
    public boolean удерживается(Клавиша k){return held.get(k.ordinal());} 
    public boolean нажата(Клавиша k){return pressed.get(k.ordinal());} 
    public boolean отпущена(Клавиша k){return released.get(k.ordinal());} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;} 
}
