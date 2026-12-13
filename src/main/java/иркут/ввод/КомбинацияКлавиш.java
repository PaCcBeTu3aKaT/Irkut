package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class КомбинацияКлавиш {
    private final EnumSet<Клавиша> keys;
    public КомбинацияКлавиш(Клавиша key){keys=EnumSet.of(key);}
    private КомбинацияКлавиш(EnumSet<Клавиша> keys){this.keys=keys;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КомбинацияКлавиш с_клавишей(Клавиша key){var copy=keys.clone();copy.add(key);return new КомбинацияКлавиш(copy);} 
    boolean downBits(BitSet bits){for(var key:keys)if(!bits.get(key.ordinal()))return false;return true;}
    public boolean удерживается(Клавиатура k){for(var key:keys)if(!k.удерживается(key))return false;return true;} 
    public boolean нажата(Клавиатура k){if(!удерживается(k))return false;for(var key:keys)if(k.нажата(key))return true;return false;} 
}
