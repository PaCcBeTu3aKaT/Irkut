package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface ИсточникПоверхностей extends AutoCloseable {
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") default РежимЧастотыКадров режим_частоты(){return РежимЧастотыКадров.ПЕРЕМЕННАЯ;}
 default boolean аппаратный(){return false;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") default String декодер(){return "программный";}
 int ширина(); int высота(); @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ФорматПикселей формат(); boolean перематываемый();
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nullable") КадрПоверхности читать() throws java.io.IOException;
 void перемотать(double секунды,РежимПеремотки режим)throws java.io.IOException;
 @Override void close()throws java.io.IOException;
}
