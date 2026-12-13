package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.Изображение;
import java.util.List;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public interface БуферОбмена {
    boolean есть_текст(); @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") String текст(); void записать_текст(String text);
    boolean есть_изображение(); @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") Изображение изображение(); void записать_изображение(Изображение image);
    boolean есть_файлы(); @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") List<String> файлы(); void записать_файлы(List<String> paths);
    void очистить();
}
