package иркут.память;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Objects;
import иркут.рантайм.IrkutMetadata;

public final class АсинхронныйКолбэк {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
    private static final int NEW=0, REGISTERING=1, ACTIVE=2, STOPPING=3, CLOSED=4;
    private final Arena arena;
    private final Колбэк callback;
    private final ThreadLocal<Integer> depth = new ThreadLocal<>();
    private int state=NEW;
    private int inFlight;
    private Thread transitionOwner;

    private АсинхронныйКолбэк(MethodHandle target) {
        arena=Arena.ofShared();
        try {
            var enter=LOOKUP.findVirtual(АсинхронныйКолбэк.class,"enter",MethodType.methodType(void.class)).bindTo(this);
            var exit=LOOKUP.findVirtual(АсинхронныйКолбэк.class,"exit",MethodType.methodType(void.class)).bindTo(this);
            var result=target.type().returnType();
            MethodHandle cleanup=result==void.class
                ? MethodHandles.dropArguments(exit,0,Throwable.class)
                : MethodHandles.foldArguments(MethodHandles.dropArguments(MethodHandles.identity(result),0,Throwable.class),exit);
            callback=Колбэк.создать(arena,MethodHandles.foldArguments(MethodHandles.tryFinally(target,cleanup),enter));
        } catch (ReflectiveOperationException e) {
            arena.close();
            throw new IllegalStateException(e);
        } catch (RuntimeException | Error e) {
            arena.close();
            throw e;
        }
    }

    static АсинхронныйКолбэк создать(MethodHandle target) {
        return new АсинхронныйКолбэк(Objects.requireNonNull(target));
    }

    static АсинхронныйКолбэк создать(Object fn,Class<?> sam,String method,MethodType type) {
        try { return создать(LOOKUP.findVirtual(sam,method,type).bindTo(Objects.requireNonNull(fn))); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private synchronized void enter() {
        if(state==NEW || state==CLOSED)throw new IllegalStateException("Колбэк не зарегистрирован или закрыт");
        var d=depth.get();
        depth.set(d==null?1:Math.addExact(d,1));
        inFlight++;
    }

    private synchronized void exit() {
        int d=depth.get();
        if(d==1)depth.remove();else depth.set(d-1);
        inFlight--;
    }

    private synchronized void begin(int next) {
        if(depth.get()!=null)throw new IllegalStateException("Нельзя менять регистрацию из самого колбэка");
        if(next==REGISTERING ? state!=NEW : state!=NEW && state!=ACTIVE)
            throw new IllegalStateException("Недопустимое состояние регистрации колбэка");
        state=next;
        transitionOwner=Thread.currentThread();
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public void зарегистрировать(Runnable registration) {
        Objects.requireNonNull(registration);
        begin(REGISTERING);
        try { registration.run(); }
        finally { synchronized(this) { state=ACTIVE; transitionOwner=null; } }
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public void закрыть_после(Runnable stopAndJoin) {
        Objects.requireNonNull(stopAndJoin);
        synchronized(this) { if(state==CLOSED)return; begin(STOPPING); }
        boolean closed=false;
        try {
            stopAndJoin.run();
            synchronized(this) {
                if(inFlight!=0)throw new IllegalStateException("Нативная сторона не завершила активные вызовы колбэка");
            }
            arena.close();
            closed=true;
        } finally {
            synchronized(this) { state=closed?CLOSED:ACTIVE; transitionOwner=null; }
        }
    }

    synchronized MemorySegment адрес() {
        if((state!=REGISTERING&&state!=STOPPING)||transitionOwner!=Thread.currentThread())
            throw new IllegalStateException("Адрес асинхронного колбэка доступен только при регистрации или отключении");
        return callback.адрес();
    }

    public synchronized boolean открыт() { return state!=CLOSED; }
    public synchronized int активные_вызовы() { return inFlight; }
    public void проверить() { callback.проверить(); }
}
