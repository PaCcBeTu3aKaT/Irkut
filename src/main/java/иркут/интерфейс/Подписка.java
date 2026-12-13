package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Подписка implements AutoCloseable {
    private Runnable action;
    Подписка(Runnable action){this.action=Objects.requireNonNull(action);}
    public boolean активна(){return action!=null;}
    public void отключить(){if(action!=null){Runnable r=action;action=null;r.run();}}
    @Override public void close(){отключить();}
}
