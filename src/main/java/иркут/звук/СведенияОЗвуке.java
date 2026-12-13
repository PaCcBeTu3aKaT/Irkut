package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class СведенияОЗвуке {
    private final String codec;private final ФорматЗвука format;private final double seconds;private final java.util.Map<String,String> tags;
    public СведенияОЗвуке(String codec,ФорматЗвука f,double seconds){this(codec,f,seconds,java.util.Map.of());}
    public СведенияОЗвуке(String codec,ФорматЗвука f,double seconds,java.util.Map<String,String> tags){this.tags=java.util.Map.copyOf(tags);this.codec=java.util.Objects.requireNonNull(codec);format=java.util.Objects.requireNonNull(f);if(!Double.isFinite(seconds)||seconds< -1)throw new IllegalArgumentException();this.seconds=seconds;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String кодек(){return codec;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return format;}public double длительность(){return seconds;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public java.util.Map<String,String> метаданные(){return tags;}
}
