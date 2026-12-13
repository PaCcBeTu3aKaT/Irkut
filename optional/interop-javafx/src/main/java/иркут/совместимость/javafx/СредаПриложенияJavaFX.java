package иркут.совместимость.javafx;
import иркут.рантайм.IrkutMetadata;
import иркут.приложения.*;
import javafx.application.Platform;
import javafx.stage.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
final class СредаПриложенияJavaFX implements СредаПриложения {
    private final Map<ОкноПриложения,ОкноJavaFX> windows=new IdentityHashMap<>();private final Set<ОкноПриложения> closing=Collections.newSetFromMap(new IdentityHashMap<>());private final БуферОбмена clipboard=new БуферОбменаJavaFX();private final CompletableFuture<Void> done;private final boolean owned;
    СредаПриложенияJavaFX(CompletableFuture<Void> done,boolean owned){this.done=done;this.owned=owned;}
    private static void thread(){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");}
    ОкноJavaFX nativeWindow(ОкноПриложения w){thread();ОкноJavaFX n=windows.get(w);if(n==null)throw new IllegalStateException("Окно не открыто");return n;}
    public void открыть(ОкноПриложения w){thread();ОкноJavaFX n=ИнтерфейсJavaFX.показать(w.интерфейс());windows.put(w,n);Stage stage=n.в_Stage();stage.addEventHandler(WindowEvent.WINDOW_CLOSE_REQUEST,e->{try{if(!w.можно_закрыть())e.consume();}catch(RuntimeException|Error x){e.consume();throw x;}});stage.addEventHandler(WindowEvent.WINDOW_HIDDEN,e->{windows.remove(w);if(!closing.contains(w))w.уведомить_о_закрытии();});}
    public void закрыть(ОкноПриложения w){ОкноJavaFX n=nativeWindow(w);closing.add(w);try{n.закрыть();}finally{closing.remove(w);}}
    public void обновить(ОкноПриложения w){nativeWindow(w).обновить();}
    public void активировать(ОкноПриложения w){Stage s=nativeWindow(w).в_Stage();s.setIconified(false);s.toFront();s.requestFocus();}
    public void свернуть(ОкноПриложения w,boolean value){nativeWindow(w).в_Stage().setIconified(value);}
    public void развернуть(ОкноПриложения w,boolean value){nativeWindow(w).в_Stage().setMaximized(value);}
    public void полноэкранный(ОкноПриложения w,boolean value){nativeWindow(w).в_Stage().setFullScreen(value);}
    public void выполнить_позже(Runnable action){Platform.runLater(action);}
    public БуферОбмена буфер_обмена(){thread();return clipboard;}
    public РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog){thread();return ФайловыеДиалогиJavaFX.показать(dialog);}
    public РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog,ОкноПриложения owner){return ФайловыеДиалогиJavaFX.показать(dialog,nativeWindow(owner));}
    public void завершить(Optional<Throwable> failure){thread();Throwable problem=failure.orElse(null);for(ОкноJavaFX w:new ArrayList<>(windows.values()))try{w.закрыть();}catch(RuntimeException|Error x){if(problem==null)problem=x;else if(problem!=x)problem.addSuppressed(x);}windows.clear();if(owned)Platform.exit();if(problem!=null)done.completeExceptionally(problem);else done.complete(null);}
}
