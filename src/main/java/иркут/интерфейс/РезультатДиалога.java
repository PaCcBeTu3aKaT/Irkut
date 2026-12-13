package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class РезультатДиалога {private final boolean accepted;private final String text;public РезультатДиалога(boolean accepted,String text){this.accepted=accepted;this.text=Objects.requireNonNull(text);}public boolean подтверждён(){return accepted;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;}}
