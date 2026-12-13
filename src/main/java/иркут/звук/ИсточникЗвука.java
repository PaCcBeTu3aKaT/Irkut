package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public interface ИсточникЗвука extends AutoCloseable {
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ФорматЗвука формат();
    int читать(float[] буфер,int смещение,int кадры) throws java.io.IOException;
    default boolean перематываемый(){return false;}
    default void перемотать(long кадр) throws java.io.IOException {throw new java.io.IOException("Перемотка не поддерживается");}
    default long длина(){return -1;}
    @Override void close() throws java.io.IOException;
}
