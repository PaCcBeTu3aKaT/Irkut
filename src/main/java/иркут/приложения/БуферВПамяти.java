package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.Изображение;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class БуферВПамяти implements БуферОбмена {
    private String text;private Изображение image;private List<String> files=List.of();
    public synchronized boolean есть_текст(){return text!=null;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized String текст(){if(text==null)throw new NoSuchElementException("В буфере нет текста");return text;}
    public synchronized void записать_текст(String x){Objects.requireNonNull(x);очистить();text=x;}
    public synchronized boolean есть_изображение(){return image!=null;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized Изображение изображение(){if(image==null)throw new NoSuchElementException("В буфере нет изображения");return image.копия();}
    public synchronized void записать_изображение(Изображение x){Изображение copy=Objects.requireNonNull(x).копия();очистить();image=copy;}
    public synchronized boolean есть_файлы(){return !files.isEmpty();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized List<String> файлы(){return files;}
    public synchronized void записать_файлы(List<String> paths){List<String> copy=new РезультатФайловогоДиалога(paths).пути();очистить();files=copy;}
    public synchronized void очистить(){text=null;image=null;files=List.of();}
}
