package иркут.совместимость.javafx;
import иркут.интерфейс.Интерфейс;
import иркут.рантайм.IrkutMetadata;
import javafx.application.Platform;
import java.util.Objects;
import java.util.concurrent.*;
public final class ИнтерфейсJavaFX {
    private ИнтерфейсJavaFX(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ОкноJavaFX показать(Интерфейс model){return new ОкноJavaFX(model);}
    public static void выполнить(Runnable action){Objects.requireNonNull(action);if(Platform.isFxApplicationThread())action.run();else Platform.runLater(action);}
    public static void запустить(Интерфейс model){Objects.requireNonNull(model);if(Platform.isFxApplicationThread())throw new IllegalStateException("На потоке JavaFX используйте показать");CompletableFuture<Void> done=new CompletableFuture<>();Runnable open=()->{try{ОкноJavaFX w=показать(model);w.в_Stage().addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN,e->done.complete(null));}catch(Throwable ex){done.completeExceptionally(ex);Platform.exit();}};try{Platform.startup(open);}catch(IllegalStateException already){throw new IllegalStateException("JavaFX уже запускался; для действующего JavaFX используйте показать на его потоке",already);}try{done.get();}catch(InterruptedException ex){Thread.currentThread().interrupt();Platform.exit();throw new IllegalStateException("Ожидание окна прервано",ex);}catch(ExecutionException ex){throw new IllegalStateException("Не удалось открыть интерфейс",ex.getCause());}}
}
