package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public interface КодекЗвука {
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") СведенияОЗвуке сведения(String путь) throws java.io.IOException;
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ИсточникЗвука декодировать(String путь) throws java.io.IOException;
    void кодировать(ИсточникЗвука источник,String путь,ПараметрыКодирования параметры) throws java.io.IOException;
}
