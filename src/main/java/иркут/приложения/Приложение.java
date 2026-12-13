package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import иркут.интерфейс.Интерфейс;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class Приложение {
    private final String name;private volatile СостояниеПриложения state=СостояниеПриложения.СОЗДАНО;private volatile СредаПриложения environment;private Thread owner;
    private final LinkedHashMap<String,ОкноПриложения> windows=new LinkedHashMap<>();private final ArrayList<Runnable> start=new ArrayList<>(),stop=new ArrayList<>();private boolean autoStop=true,checkingStop;
    public Приложение(String name){this.name=Objects.requireNonNull(name);if(name.isBlank())throw new IllegalArgumentException("Имя приложения");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СостояниеПриложения состояние(){return state;}
    private void created(){if(state!=СостояниеПриложения.СОЗДАНО)throw new IllegalStateException("Настройка до запуска");}
    public synchronized void при_запуске(Runnable action){created();start.add(Objects.requireNonNull(action));}
    public synchronized void при_завершении(Runnable action){created();stop.add(Objects.requireNonNull(action));}
    public synchronized void завершать_без_окон(boolean value){created();autoStop=value;}
    public boolean завершать_без_окон(){return autoStop;}
    void проверить_поток(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Требуется поток приложения");}
    private boolean active(){return state==СостояниеПриложения.ЗАПУСК||state==СостояниеПриложения.РАБОТАЕТ;}
    private void live(){проверить_поток();if(!active())throw new IllegalStateException("Приложение не работает");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СредаПриложения среда(){проверить_поток();if(environment==null)throw new IllegalStateException("Среда не назначена");return environment;}
    public void начать(СредаПриложения backend){synchronized(this){created();Objects.requireNonNull(backend);owner=Thread.currentThread();environment=backend;state=СостояниеПриложения.ЗАПУСК;}try{for(Runnable r:List.copyOf(start)){if(!active())break;r.run();}if(state==СостояниеПриложения.ЗАПУСК){state=СостояниеПриложения.РАБОТАЕТ;if(autoStop&&windows.isEmpty())finish(null);}}catch(RuntimeException|Error e){if(state!=СостояниеПриложения.ЗАВЕРШЕНО)finish(e);throw e;}finally{start.clear();}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ОкноПриложения открыть_окно(String id,Интерфейс model){live();if(checkingStop)throw new IllegalStateException("Проверка завершения");Objects.requireNonNull(model);if(Objects.requireNonNull(id).isBlank()||windows.containsKey(id))throw new IllegalArgumentException("Имя окна уже занято или пусто");for(ОкноПриложения w:windows.values())if(w.интерфейс()==model||w.интерфейс().корень()==model.корень())throw new IllegalArgumentException("Интерфейс уже открыт");ОкноПриложения w=new ОкноПриложения(this,id,model);windows.put(id,w);try{environment.открыть(w);}catch(RuntimeException|Error e){windows.remove(id,w);w.отменить_открытие();throw e;}return w;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<ОкноПриложения> окна(){проверить_поток();return List.copyOf(windows.values());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ОкноПриложения окно(String id){проверить_поток();ОкноПриложения w=windows.get(id);if(w==null)throw new NoSuchElementException(id);return w;}
    public boolean есть_окно(String id){проверить_поток();return windows.containsKey(id);}
    boolean закрыть_окно(ОкноПриложения w){live();if(checkingStop||!w.можно_закрыть())return false;if(w.открыто())w.закрыть_без_проверки();return true;}
    void удалить_закрытое_окно(ОкноПриложения w){windows.remove(w.имя(),w);}
    void окно_закрыто(Throwable failure){if(state==СостояниеПриложения.РАБОТАЕТ&&autoStop&&windows.isEmpty()&&!checkingStop)finish(failure);бросить(failure);}
    public boolean завершить(){live();if(checkingStop)return false;checkingStop=true;try{for(ОкноПриложения w:List.copyOf(windows.values()))if(w.открыто()&&!w.можно_закрыть())return false;}finally{checkingStop=false;}finish(null);return true;}
    public void прервать(){live();if(checkingStop)throw new IllegalStateException("Проверка завершения");finish(null);}
    private void finish(Throwable failure){state=СостояниеПриложения.ЗАВЕРШЕНИЕ;for(ОкноПриложения w:List.copyOf(windows.values())){try{w.закрыть_без_проверки();}catch(RuntimeException|Error e){failure=объединить(failure,e);try{w.уведомить_о_закрытии();}catch(RuntimeException|Error x){failure=объединить(failure,x);}}}for(Runnable r:List.copyOf(stop))try{r.run();}catch(RuntimeException|Error e){failure=объединить(failure,e);}stop.clear();windows.clear();state=СостояниеПриложения.ЗАВЕРШЕНО;try{environment.завершить(Optional.ofNullable(failure));}catch(RuntimeException|Error e){failure=объединить(failure,e);}бросить(failure);}
    static Throwable объединить(Throwable first,Throwable next){if(first==null)return next;if(first!=next)first.addSuppressed(next);return first;}
    static void бросить(Throwable failure){if(failure instanceof RuntimeException e)throw e;if(failure instanceof Error e)throw e;}
    public void выполнить_позже(Runnable action){Objects.requireNonNull(action);if(!active())throw new IllegalStateException("Приложение не работает");СредаПриложения backend=environment;backend.выполнить_позже(()->{проверить_поток();if(active())action.run();});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public БуферОбмена буфер_обмена(){live();return Objects.requireNonNull(environment.буфер_обмена());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog){live();return Objects.requireNonNull(environment.выбрать_файлы(Objects.requireNonNull(dialog)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog,ОкноПриложения owner){live();if(owner.приложение()!=this||!owner.открыто())throw new IllegalArgumentException("Чужое или закрытое окно");return Objects.requireNonNull(environment.выбрать_файлы(Objects.requireNonNull(dialog),owner));}
}
