package иркут.приложения;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

/** Фоновая работа в виртуальном потоке, с кооперативной отменой и наблюдаемым прогрессом. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class ФоноваяЗадача implements AutoCloseable {
    private final Thread worker;
    private volatile СостояниеФоновойЗадачи state=СостояниеФоновойЗадачи.РАБОТАЕТ;
    private volatile double progress;
    private volatile Throwable error;
    private ФоноваяЗадача(Consumer<ФоноваяЗадача> действие){worker=Thread.ofVirtual().unstarted(()->run(действие));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static ФоноваяЗадача запустить(Consumer<ФоноваяЗадача> действие){var task=new ФоноваяЗадача(Objects.requireNonNull(действие));task.worker.start();return task;}
    private void run(Consumer<ФоноваяЗадача> action){Throwable failure=null;try{проверить_отмену();action.accept(this);}catch(Throwable t){failure=t;}synchronized(this){if(failure!=null&&!(failure instanceof CancellationException&&state==СостояниеФоновойЗадачи.ОТМЕНЯЕТСЯ)){error=failure;state=СостояниеФоновойЗадачи.ОШИБКА;}else if(state==СостояниеФоновойЗадачи.ОТМЕНЯЕТСЯ){state=СостояниеФоновойЗадачи.ОТМЕНЕНА;}else{progress=1;state=СостояниеФоновойЗадачи.ЗАВЕРШЕНА;}}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public СостояниеФоновойЗадачи состояние(){return state;}
    public double прогресс(){return progress;}
    public Throwable ошибка(){return error;}
    public synchronized void прогресс(double значение){if(!Double.isFinite(значение)||значение<0||значение>1)throw new IllegalArgumentException("Прогресс вне [0,1]");проверить_отмену();if(state!=СостояниеФоновойЗадачи.РАБОТАЕТ)throw new IllegalStateException("Задача не работает");progress=значение;}
    public boolean запрошена_отмена(){return state==СостояниеФоновойЗадачи.ОТМЕНЯЕТСЯ||state==СостояниеФоновойЗадачи.ОТМЕНЕНА;}
    public void проверить_отмену(){if(запрошена_отмена())throw new CancellationException("Отмена задачи");}
    public synchronized boolean отменить(){if(state!=СостояниеФоновойЗадачи.РАБОТАЕТ)return false;state=СостояниеФоновойЗадачи.ОТМЕНЯЕТСЯ;worker.interrupt();return true;}
    public boolean завершена(){return !worker.isAlive();}
    public boolean дождаться(long таймаут_мс) throws InterruptedException {if(таймаут_мс<0)throw new IllegalArgumentException("Таймаут");if(Thread.currentThread()==worker)throw new IllegalStateException("Ожидание самого себя");if(таймаут_мс>0)worker.join(таймаут_мс);return !worker.isAlive();}
    public void закрыть(){close();}
    @Override public void close(){отменить();}
}
