package иркут.совместимость.javafx;
import иркут.рантайм.IrkutMetadata;
import иркут.приложения.*;
import javafx.application.Platform;
import javafx.stage.*;
import java.io.File;
import java.util.*;
public final class ФайловыеДиалогиJavaFX {
    private ФайловыеДиалогиJavaFX(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static РезультатФайловогоДиалога показать(ФайловыйДиалог dialog){return show(dialog,null);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static РезультатФайловогоДиалога показать(ФайловыйДиалог dialog,ОкноJavaFX owner){return show(dialog,Objects.requireNonNull(owner).в_Stage());}
    static РезультатФайловогоДиалога show(ФайловыйДиалог dialog,Window owner){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");Objects.requireNonNull(dialog);File initial=null;if(!dialog.начальный_каталог().isEmpty()){initial=new File(dialog.начальный_каталог()).getAbsoluteFile();if(!initial.isDirectory())throw new IllegalArgumentException("Начальный каталог не существует");}if(dialog.режим()==РежимФайловогоДиалога.КАТАЛОГ){DirectoryChooser d=new DirectoryChooser();d.setTitle(dialog.заголовок());if(initial!=null)d.setInitialDirectory(initial);return result(d.showDialog(owner));}FileChooser f=new FileChooser();f.setTitle(dialog.заголовок());if(initial!=null)f.setInitialDirectory(initial);if(!dialog.начальное_имя().isEmpty())f.setInitialFileName(dialog.начальное_имя());for(ФильтрФайлов x:dialog.фильтры())f.getExtensionFilters().add(new FileChooser.ExtensionFilter(x.название(),x.шаблоны()));if(!f.getExtensionFilters().isEmpty())f.setSelectedExtensionFilter(f.getExtensionFilters().getFirst());if(dialog.режим()==РежимФайловогоДиалога.ОТКРЫТЬ_НЕСКОЛЬКО){List<File> files=f.showOpenMultipleDialog(owner);return files==null?РезультатФайловогоДиалога.отмена():new РезультатФайловогоДиалога(files.stream().map(File::getPath).toList());}return result(dialog.режим()==РежимФайловогоДиалога.СОХРАНИТЬ?f.showSaveDialog(owner):f.showOpenDialog(owner));}
    private static РезультатФайловогоДиалога result(File f){return f==null?РезультатФайловогоДиалога.отмена():new РезультатФайловогоДиалога(List.of(f.getPath()));}
}
