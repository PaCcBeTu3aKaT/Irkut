package иркут.графика.vulkan;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.JarFile;

final class ВстроенныйVulkan {
    private static Path loadedPath;
    private static Class<?> workerClass;
    private static final AtomicBoolean listing=new AtomicBoolean();
    private static final Semaphore SLOTS=new Semaphore(32);
    private final ExecutorService executor=newExecutor();
    private final int timeout;
    private Object worker;
    private Method operation;
    private boolean closed;

    static boolean enabled(Path path,boolean window) {
        return !window&&path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")&&"in-process".equals(System.getProperty("irkut.vulkan.mode"));
    }
    private static ExecutorService newExecutor(){return Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("irkut-vulkan-embedded").factory());}
    private static synchronized Class<?> load(Path path)throws Exception {
        path=path.toRealPath();
        if(workerClass!=null){if(!loadedPath.equals(path))throw new IOException("В одной JVM разрешён один JAR встроенного Vulkan");return workerClass;}
        try(var jar=new JarFile(path.toFile())){
            var manifest=jar.getManifest();if(manifest==null||!"1".equals(manifest.getMainAttributes().getValue("Irkut-Vulkan-Embedded")))throw new IOException("JAR не поддерживает встроенный Vulkan");
        }
        var loader=new URLClassLoader(new URL[]{path.toUri().toURL()},ClassLoader.getPlatformClassLoader());
        try{var type=Class.forName("irkut.vulkan.LwjglWorker",false,loader);workerClass=type;loadedPath=path;return type;}
        catch(Exception|LinkageError e){loader.close();throw e;}
    }
    private static Object invoke(Method method,Object receiver,Object... args)throws Exception {
        try{return method.invoke(receiver,args);}catch(InvocationTargetException e){Throwable cause=e.getCause();if(cause instanceof Exception x)throw x;if(cause instanceof Error x)throw x;throw e;}
    }
    private static <T> T waitFor(Future<T> future,int timeout)throws IOException {
        try{return future.get(timeout,TimeUnit.MILLISECONDS);}
        catch(TimeoutException e){throw new IOException("Истекло время операции встроенного Vulkan; нативная операция может продолжаться",e);}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Операция встроенного Vulkan прервана",e);}
        catch(ExecutionException e){throw new IOException("Ошибка встроенного Vulkan",e.getCause());}
    }
    static String list(Path path,int timeout)throws IOException {
        if(!listing.compareAndSet(false,true))throw new IOException("Предыдущий запрос устройств встроенного Vulkan ещё выполняется");
        ExecutorService executor=null;boolean submitted=false;
        try{
            executor=newExecutor();
            var future=executor.submit(()->{try{return (String)invoke(load(path).getMethod("listEmbedded"),null);}finally{listing.set(false);}});
            submitted=true;return waitFor(future,timeout);
        }finally{if(!submitted)listing.set(false);if(executor!=null)executor.shutdown();}
    }
    ВстроенныйVulkan(Path path,int index,boolean hardware,int timeout)throws IOException {
        this.timeout=timeout;
        if(!SLOTS.tryAcquire()){executor.shutdown();throw new IOException("Достигнут лимит встроенных сеансов Vulkan (32); используйте изолированный режим");}
        try{waitFor(executor.submit(()->{var type=load(path);operation=type.getMethod("executeEmbedded",String.class,byte[].class,byte[].class);worker=invoke(type.getMethod("openEmbedded",int.class,boolean.class),null,index,hardware);return null;}),timeout);}
        catch(IOException|RuntimeException e){abort();throw e;}
    }
    long[] execute(String command,byte[] input,byte[] output)throws IOException {
        if(closed)throw new IOException("Встроенный Vulkan закрыт");
        long[] stats=waitFor(executor.submit(()->(long[])invoke(operation,worker,command,input,output)),timeout);
        if(stats==null||stats.length!=4)throw new IOException("Неверная статистика Vulkan");
        for(long n:stats)if(n<0)throw new IOException("Отрицательная статистика Vulkan");
        if(stats[3]>268435456L)throw new IOException("Превышен бюджет памяти Vulkan");return stats;
    }
    private void release()throws Exception {try{if(worker!=null){try{((AutoCloseable)worker).close();}finally{worker=null;}}}finally{SLOTS.release();}}
    void close()throws IOException {
        if(closed)return;closed=true;try{waitFor(executor.submit(()->{release();return null;}),timeout);}finally{executor.shutdown();}
    }
    void abort(){if(closed)return;closed=true;try{executor.submit(()->{release();return null;});}finally{executor.shutdown();}}
}
