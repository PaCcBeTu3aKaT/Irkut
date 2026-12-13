package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import иркут.интерфейс.Интерфейс;
import java.util.*;
import java.util.function.BooleanSupplier;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class ОкноПриложения {
    private final Приложение app; private final String id;private final Интерфейс model;
    private boolean open=true,checking,closing;private BooleanSupplier veto=()->true;private final ArrayList<Runnable> onClose=new ArrayList<>();
    ОкноПриложения(Приложение app,String id,Интерфейс model){this.app=app;this.id=id;this.model=model;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return id;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Интерфейс интерфейс(){return model;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Приложение приложение(){return app;}
    public boolean открыто(){app.проверить_поток();return open;}
    private void live(){app.проверить_поток();if(!open)throw new IllegalStateException("Окно закрыто");}
    public void разрешение_закрытия(BooleanSupplier predicate){live();veto=Objects.requireNonNull(predicate);}
    public void при_закрытии(Runnable action){live();onClose.add(Objects.requireNonNull(action));}
    public boolean можно_закрыть(){live();if(closing)return true;if(checking)return false;checking=true;try{return veto.getAsBoolean();}finally{checking=false;}}
    public boolean закрыть(){live();return app.закрыть_окно(this);}
    public void обновить(){live();app.среда().обновить(this);}
    public void активировать(){live();app.среда().активировать(this);}
    public void свернуть(boolean value){live();app.среда().свернуть(this,value);}
    public void развернуть(boolean value){live();app.среда().развернуть(this,value);}
    public void полноэкранный(boolean value){live();app.среда().полноэкранный(this,value);}
    public void уведомить_о_закрытии(){app.проверить_поток();if(!open)return;open=false;app.удалить_закрытое_окно(this);Throwable failure=null;for(Runnable r:List.copyOf(onClose))try{r.run();}catch(RuntimeException|Error x){failure=Приложение.объединить(failure,x);}onClose.clear();app.окно_закрыто(failure);}
    void закрыть_без_проверки(){if(!open||closing)return;closing=true;try{app.среда().закрыть(this);уведомить_о_закрытии();}finally{closing=false;}}
    void отменить_открытие(){open=false;onClose.clear();}
}
