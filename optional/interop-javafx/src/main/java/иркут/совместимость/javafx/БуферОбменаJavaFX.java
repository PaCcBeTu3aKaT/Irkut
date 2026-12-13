package иркут.совместимость.javafx;
import иркут.рантайм.IrkutMetadata;
import иркут.приложения.*;
import javafx.application.Platform;
import javafx.scene.input.*;
import иркут.изображения.Изображение;
import java.io.File;
import java.util.*;
public final class БуферОбменаJavaFX implements БуферОбмена {
    private static Clipboard clipboard(){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");return Clipboard.getSystemClipboard();}
    private static void put(ClipboardContent x){if(!clipboard().setContent(x))throw new IllegalStateException("Системный буфер обмена недоступен");}
    public boolean есть_текст(){return clipboard().hasString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){String s=clipboard().getString();if(s==null)throw new NoSuchElementException("В буфере нет текста");return s;}
    public void записать_текст(String text){ClipboardContent x=new ClipboardContent();x.putString(Objects.requireNonNull(text));put(x);}
    public boolean есть_изображение(){return clipboard().hasImage();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изображение(){var x=clipboard().getImage();if(x==null)throw new NoSuchElementException("В буфере нет изображения");return ИзображениеJavaFX.из_javafx(x);}
    public void записать_изображение(Изображение image){ClipboardContent x=new ClipboardContent();x.putImage(ИзображениеJavaFX.в_javafx(Objects.requireNonNull(image)));put(x);}
    public boolean есть_файлы(){return clipboard().hasFiles();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<String> файлы(){return clipboard().getFiles().stream().map(f->f.toPath().toAbsolutePath().normalize().toString()).toList();}
    public void записать_файлы(List<String> paths){var files=new РезультатФайловогоДиалога(paths).пути().stream().map(File::new).toList();if(files.isEmpty()){очистить();return;}ClipboardContent x=new ClipboardContent();x.putFiles(files);put(x);}
    public void очистить(){clipboard().clear();}
}
