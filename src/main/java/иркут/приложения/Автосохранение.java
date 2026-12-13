package иркут.приложения;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import java.util.concurrent.TimeUnit;

/** Автосохранение по монотонному времени на вызывающем потоке, без изменения исходного документа. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class Автосохранение {
    private final ВосстановлениеСеанса store;
    private final long interval;
    private long lastTime=System.nanoTime(), savedRevision;
    private boolean saved, busy;
    public Автосохранение(ВосстановлениеСеанса хранилище,long интервал_мс){store=Objects.requireNonNull(хранилище);if(интервал_мс<1||интервал_мс>86400000)throw new IllegalArgumentException("Интервал автосохранения");interval=TimeUnit.MILLISECONDS.toNanos(интервал_мс);}
    public synchronized boolean проверить(long ревизия,Supplier<byte[]> снимок) throws IOException {
        Objects.requireNonNull(снимок);if(busy)throw new IllegalStateException("Автосохранение занято");
        if((saved&&savedRevision==ревизия)||System.nanoTime()-lastTime<interval)return false;
        busy=true;try{write(ревизия,Objects.requireNonNull(снимок.get()));return true;}finally{busy=false;}
    }
    public synchronized void сохранить_сейчас(long ревизия,byte[] снимок) throws IOException {if(busy)throw new IllegalStateException("Автосохранение занято");write(ревизия,снимок);}
    private void write(long revision,byte[] snapshot) throws IOException {store.сохранить(Map.of("документ",Objects.requireNonNull(snapshot)));savedRevision=revision;saved=true;lastTime=System.nanoTime();}
    public synchronized boolean есть_снимок(){return store.существует();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized byte[] восстановить() throws IOException {byte[] b=store.прочитать().get("документ");if(b==null)throw new IOException("Нет снимка документа");return b;}
    public synchronized void очистить() throws IOException {if(busy)throw new IllegalStateException("Автосохранение занято");store.удалить();saved=false;lastTime=System.nanoTime();}
}
