package иркут.совместимость.javafx;
import иркут.рантайм.IrkutMetadata;
import иркут.приложения.*;
import javafx.application.Platform;
import java.util.Objects;
import java.util.concurrent.*;
public final class ПриложениеJavaFX {
    private ПриложениеJavaFX(){}
    public static void запустить(Приложение app){Objects.requireNonNull(app);if(Platform.isFxApplicationThread())throw new IllegalStateException("В действующем JavaFX используйте начать");if(app.состояние()!=СостояниеПриложения.СОЗДАНО)throw new IllegalStateException("Приложение уже запускалось");CompletableFuture<Void> done=new CompletableFuture<>();try{Platform.startup(()->{Platform.setImplicitExit(false);Platform.runLater(()->{try{app.начать(new СредаПриложенияJavaFX(done,true));}catch(Throwable x){done.completeExceptionally(x);Platform.exit();}});});}catch(IllegalStateException ex){throw new IllegalStateException("JavaFX уже запускался",ex);}try{done.get();}catch(InterruptedException ex){Platform.runLater(()->{if(app.состояние()==СостояниеПриложения.РАБОТАЕТ||app.состояние()==СостояниеПриложения.ЗАПУСК)app.прервать();});Thread.currentThread().interrupt();throw new IllegalStateException("Ожидание приложения прервано",ex);}catch(ExecutionException ex){throw new IllegalStateException("Ошибка приложения",ex.getCause());}}
    public static void начать(Приложение app){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");Objects.requireNonNull(app).начать(new СредаПриложенияJavaFX(new CompletableFuture<>(),false));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ОкноJavaFX в_javafx(ОкноПриложения window){if(!(window.приложение().среда() instanceof СредаПриложенияJavaFX backend))throw new IllegalArgumentException("Не JavaFX");return backend.nativeWindow(window);}
}
