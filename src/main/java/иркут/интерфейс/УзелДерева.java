package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class УзелДерева {
    private final String text;private final List<УзелДерева> children;
    public УзелДерева(String text){this(text,List.of());}private УзелДерева(String text,List<УзелДерева> children){this.text=Objects.requireNonNull(text);this.children=List.copyOf(children);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<УзелДерева> потомки(){return children;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public УзелДерева с_потомком(УзелДерева x){var a=new ArrayList<>(children);a.add(Objects.requireNonNull(x));return new УзелДерева(text,a);}
}
