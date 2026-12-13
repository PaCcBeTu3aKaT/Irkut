package иркут.графика.vulkan;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.изображения.Изображение;
import java.io.*;
import java.lang.ref.Cleaner;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.VarHandle;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Постоянное устройство Vulkan в изолированном или встроенном режиме. Вызовы сериализуются; после сбоя сеанс закрывается. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public final class СеансVulkan implements AutoCloseable {
    private final КонтекстVulkan context;
    private final int timeout;
    private Path dir;
    private Process process;
    private ВстроенныйVulkan embedded;
    private InputStream replies;
    private OutputStream commands;
    private boolean closed,texture,shared;
    private final Map<Integer,Integer> resourceSizes=new HashMap<>();
    private final Map<Integer,Integer> resourceKinds=new HashMap<>();
    private final Set<Integer> residentTextures=new HashSet<>();
    private final Map<Integer,Long> textureSizes=new HashMap<>();
    private int activeTexture=-1,nextResource=1;
    private int resourceId(){if(nextResource==Integer.MAX_VALUE)throw new IllegalStateException("Исчерпаны идентификаторы Vulkan");return nextResource++;}
    private void bufferRange(int id,int offset,int size){requireOpen();Integer capacity=resourceSizes.get(id);if(capacity==null||offset<0||size<=0||(long)offset+size>capacity)throw new IllegalArgumentException("Диапазон буфера Vulkan");}
    /** Создаёт постоянный буфер: назначение 0 — вершины, 1 — индексы, 2 — uniform, 3 — storage. */
    public synchronized int создать_буфер(int размер,int назначение){
        requireOpen();if(размер<=0||размер>SHARED_CAPACITY||назначение<0||назначение>3||resourceSizes.size()>=256)throw new IllegalArgumentException("Параметры буфера Vulkan");
        int id=resourceId();command("buffer-create "+id+" "+размер+" "+назначение,null);resourceSizes.put(id,размер);resourceKinds.put(id,назначение);return id;
    }
    public synchronized void записать_буфер(int идентификатор,int смещение,byte[] данные){Objects.requireNonNull(данные);bufferRange(идентификатор,смещение,данные.length);command("buffer-write "+идентификатор+" "+смещение+" "+данные.length,данные);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized byte[] прочитать_буфер(int идентификатор,int смещение,int размер){bufferRange(идентификатор,смещение,размер);return executeBytes("buffer-read "+идентификатор+" "+смещение+" "+размер,null,размер);}
    public synchronized void обработать_буфер(int идентификатор,int пиксели,ОперацияVulkan операция){Objects.requireNonNull(операция);if(пиксели<=0||пиксели>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Число пикселей");bufferRange(идентификатор,0,пиксели*4);if(resourceKinds.get(идентификатор)!=3)throw new IllegalArgumentException("Назначение storage-буфера");command("buffer-compute "+идентификатор+" "+пиксели+" "+операция.ordinal(),null);}
    public synchronized int размер_буфера(int идентификатор){requireOpen();Integer size=resourceSizes.get(идентификатор);if(size==null)throw new IllegalArgumentException("Неизвестный буфер Vulkan");return size;}
    public synchronized void удалить_буфер(int идентификатор){bufferRange(идентификатор,0,1);command("buffer-free "+идентификатор,null);resourceSizes.remove(идентификатор);resourceKinds.remove(идентификатор);}
    /** Создаёт и выбирает независимую текстуру RGBA8. */
    public synchronized int создать_текстуру(Изображение изображение,РежимФильтрацииVulkan фильтрация,РежимАдресацииVulkan адресация){
        requireOpen();Objects.requireNonNull(изображение);Objects.requireNonNull(фильтрация);Objects.requireNonNull(адресация);int w=изображение.ширина(),h=изображение.высота();
        if(w<=0||h<=0||(long)w*h>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ||residentTextures.size()-(residentTextures.contains(0)?1:0)>=255)throw new IllegalArgumentException("Параметры текстуры Vulkan");
        int id=resourceId();command("texture-create "+id+" "+w+" "+h+" "+фильтрация.ordinal()+" "+адресация.ordinal(),изображение.в_rgba());residentTextures.add(id);textureSizes.put(id,((long)w<<32)|h);activeTexture=id;texture=true;return id;
    }
    public synchronized void выбрать_текстуру(int идентификатор){requireOpen();if(!residentTextures.contains(идентификатор))throw new IllegalArgumentException("Неизвестная текстура Vulkan");command("texture-select "+идентификатор,null);texture=true;activeTexture=идентификатор;}
    public synchronized void удалить_текстуру(int идентификатор){requireOpen();if(!residentTextures.contains(идентификатор))throw new IllegalArgumentException("Неизвестная текстура Vulkan");command("texture-delete "+идентификатор,null);if(activeTexture==идентификатор){activeTexture=-1;texture=false;}residentTextures.remove(идентификатор);textureSizes.remove(идентификатор);}
    /** Рисует из постоянных буферов. Формат 0/1/2: 28/36/40 байт на вершину. Индексный буфер 0 отключает индексы. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public synchronized Изображение отрисовать_буферы(int ширина,int высота,Цвет фон,int формат,int вершины,int число_вершин,int индексы,int число_элементов){
        requireOpen();Objects.requireNonNull(фон);if(ширина<=0||высота<=0||(long)ширина*высота>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ||формат<0||формат>2||число_вершин<=0||число_вершин>300000)throw new IllegalArgumentException("Параметры кадра Vulkan");
        vertexCount(число_элементов);if(формат!=0&&!texture)throw new IllegalStateException("Текстура не загружена");
        bufferRange(вершины,0,число_вершин*(формат==0?28:формат==1?36:40));if(resourceKinds.get(вершины)!=0)throw new IllegalArgumentException("Назначение вершинного буфера");
        if(индексы!=0){bufferRange(индексы,0,число_элементов*4);if(resourceKinds.get(индексы)!=1)throw new IllegalArgumentException("Назначение индексного буфера");}else if(число_элементов!=число_вершин)throw new IllegalArgumentException("Число вершин");
        byte[] data=executeBytes("resident-draw "+ширина+" "+высота+" "+Integer.toUnsignedString(фон.rgba8888())+" "+формат+" "+вершины+" "+число_вершин+" "+индексы+" "+число_элементов,null,ширина*высота*4);return Изображение.из_rgba(ширина,высота,data);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void записать_мировые_вершины(int буфер,float[] вершины){
        Objects.requireNonNull(вершины);if(вершины.length==0||вершины.length%9!=0||вершины.length>2700000)throw new IllegalArgumentException("Мировые вершины Vulkan");
        bufferRange(буфер,0,вершины.length*4);if(resourceKinds.get(буфер)!=0)throw new IllegalArgumentException("Назначение вершинного буфера");
        var data=ByteBuffer.allocate(вершины.length*4).order(java.nio.ByteOrder.LITTLE_ENDIAN);for(int i=0;i<вершины.length;i++){float v=вершины[i];int k=i%9;if(!Float.isFinite(v)||(k<3?Math.abs(v)>1e12f:k<7?v<0||v>1:Math.abs(v)>65536))throw new IllegalArgumentException("Мировая вершина Vulkan");data.putFloat(v);}записать_буфер(буфер,0,data.array());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void записать_матрицу(int буфер,float[] матрица){
        Objects.requireNonNull(матрица);bufferRange(буфер,0,64);int kind=resourceKinds.get(буфер);if((kind!=2&&kind!=3)||матрица.length!=16)throw new IllegalArgumentException("Матрица Vulkan 4x4");
        var data=ByteBuffer.allocate(64).order(java.nio.ByteOrder.LITTLE_ENDIAN);for(float value:матрица){if(!Float.isFinite(value))throw new IllegalArgumentException("Матрица Vulkan");data.putFloat(value);}записать_буфер(буфер,0,data.array());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public synchronized Изображение отрисовать_преобразованные_буферы(int ширина,int высота,Цвет фон,int матрица,int вершины,int число_вершин,int индексы,int число_элементов){
        requireOpen();Objects.requireNonNull(фон);if(ширина<=0||высота<=0||(long)ширина*высота>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ||число_вершин<=0||число_вершин>300000)throw new IllegalArgumentException("Параметры кадра Vulkan");
        vertexCount(число_элементов);if(!texture)throw new IllegalStateException("Текстура не загружена");
        bufferRange(матрица,0,64);int kind=resourceKinds.get(матрица);if(kind!=2&&kind!=3)throw new IllegalArgumentException("Назначение матричного буфера");
        bufferRange(вершины,0,число_вершин*36);if(resourceKinds.get(вершины)!=0)throw new IllegalArgumentException("Назначение вершинного буфера");
        if(индексы!=0){bufferRange(индексы,0,число_элементов*4);if(resourceKinds.get(индексы)!=1)throw new IllegalArgumentException("Назначение индексного буфера");}else if(число_элементов!=число_вершин)throw new IllegalArgumentException("Число вершин");
        byte[] data=executeBytes("resident-transform "+ширина+" "+высота+" "+Integer.toUnsignedString(фон.rgba8888())+" "+матрица+" "+вершины+" "+число_вершин+" "+индексы+" "+число_элементов,null,ширина*высота*4);return Изображение.из_rgba(ширина,высота,data);
    }
    /** Каждая команда: текстура (-1 для формата 0), матрица (0 для форматов 0–2), вершины, число вершин, индексы (0 без индексов), число элементов. Форматы 3 и 4 — мировые вершины с uniform/storage MVP. */
    private byte[] batch(int format,int[] commands){
        requireOpen();Objects.requireNonNull(commands);if(format<0||format>4||commands.length==0||commands.length%6!=0||commands.length>1536)throw new IllegalArgumentException("Параметры пакета Vulkan");
        var data=ByteBuffer.allocate(commands.length*4).order(java.nio.ByteOrder.LITTLE_ENDIAN);long total=0;
        for(int i=0;i<commands.length;i+=6){int tex=commands[i],m=commands[i+1],v=commands[i+2],vc=commands[i+3],ix=commands[i+4],n=commands[i+5];
            if(vc<1||vc>300000||(total+=n)>300000)throw new IllegalArgumentException("Число вершин");vertexCount(n);
            if(format==0?tex!=-1:!residentTextures.contains(tex))throw new IllegalArgumentException("Текстура Vulkan");
            if(format>=3){bufferRange(m,0,64);if(resourceKinds.get(m)!=format-1)throw new IllegalArgumentException("Назначение матрицы");}else if(m!=0)throw new IllegalArgumentException("Лишняя матрица");
            bufferRange(v,0,vc*(format==0?28:format==2?40:36));if(resourceKinds.get(v)!=0)throw new IllegalArgumentException("Назначение вершинного буфера");
            if(ix!=0){bufferRange(ix,0,n*4);if(resourceKinds.get(ix)!=1)throw new IllegalArgumentException("Назначение индексного буфера");}else if(n!=vc)throw new IllegalArgumentException("Число элементов");
            for(int k=0;k<6;k++)data.putInt(commands[i+k]);
        }return data.array();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public synchronized Изображение отрисовать_пакет(int ширина,int высота,Цвет фон,int формат,int[] команды){
        Objects.requireNonNull(фон);if(ширина<=0||высота<=0||(long)ширина*высота>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер кадра");byte[] data=batch(формат,команды);
        return Изображение.из_rgba(ширина,высота,executeBytes("resident-batch "+ширина+" "+высота+" "+Integer.toUnsignedString(фон.rgba8888())+" "+формат+" "+(команды.length/6),data,ширина*высота*4));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized boolean показать_пакет(Цвет фон,int формат,int[] команды){
        requireWindow();Objects.requireNonNull(фон);byte[] data=batch(формат,команды);long before=presented;windowCommand("present-batch "+Integer.toUnsignedString(фон.rgba8888())+" "+формат+" "+(команды.length/6),data,true);return presented>before;
    }
    /** Обновляет прямоугольную область существующей RGBA8-текстуры без замены её VkImage или sampler. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void обновить_текстуру(int идентификатор,int x,int y,Изображение область){
        requireOpen();Objects.requireNonNull(область);Long size=textureSizes.get(идентификатор);int w=область.ширина(),h=область.высота();
        if(size==null||x<0||y<0||w<1||h<1||(long)x+w>(size>>>32)||(long)y+h>(size&0xffffffffL))throw new IllegalArgumentException("Область текстуры Vulkan");
        command("texture-update "+идентификатор+" "+x+" "+y+" "+w+" "+h,область.в_rgba());
    }
    private static final int SHARED_THRESHOLD=1<<20,SHARED_CAPACITY=1<<24;
    private long pid;
    private static final Cleaner CLEANER=Cleaner.create();
    private static final Set<Cleanup> LIVE=ConcurrentHashMap.newKeySet();
    static {Runtime.getRuntime().addShutdownHook(new Thread(()->{for(Cleanup c:LIVE)c.run();},"irkut-vulkan-shutdown"));}
    private final Cleanup cleanup=new Cleanup();
    private final Cleaner.Cleanable cleanable=CLEANER.register(this,cleanup);
    private static final class Cleanup implements Runnable {
        volatile Path dir;volatile Process process;volatile ВстроенныйVulkan embedded;
        private boolean done;
        private Arena sharedArena;
        private MemorySegment sharedMemory;
        private boolean sharedUnavailable;
        synchronized boolean prepareShared() throws IOException {
            if(done)throw new IOException("Сеанс Vulkan закрыт");
            if(sharedMemory!=null)return true;
            if(sharedUnavailable)return false;
            Path path=dir.resolve("transfer.map");
            Arena arena=Arena.ofShared();
            boolean created=false;
            try{
                MemorySegment mapped;
                try(var file=FileChannel.open(path,StandardOpenOption.CREATE_NEW,StandardOpenOption.READ,StandardOpenOption.WRITE)){
                    created=true;
                    ByteBuffer zeros=ByteBuffer.allocate(1<<20);
                    for(int i=0;i<2*SHARED_CAPACITY/zeros.capacity();i++){
                        zeros.clear();while(zeros.hasRemaining())file.write(zeros);
                    }
                    file.force(false);
                    mapped=file.map(FileChannel.MapMode.READ_WRITE,0,2L*SHARED_CAPACITY,arena);
                }
                sharedMemory=mapped;sharedArena=arena;return true;
            }catch(IOException|UnsupportedOperationException e){
                arena.close();sharedUnavailable=true;
                if(created)try{Files.deleteIfExists(path);}catch(IOException ignored){}
                return false;
            }catch(RuntimeException|Error e){arena.close();throw e;}
        }
        synchronized void putShared(byte[] data)throws IOException {
            if(done||sharedMemory==null)throw new IOException("Разделяемая память Vulkan закрыта");
            MemorySegment.copy(MemorySegment.ofArray(data),0,sharedMemory,0,data.length);VarHandle.releaseFence();
        }
        synchronized byte[] getShared(int size)throws IOException {
            if(done||sharedMemory==null)throw new IOException("Разделяемая память Vulkan закрыта");
            VarHandle.acquireFence();byte[] data=new byte[size];MemorySegment.copy(sharedMemory,SHARED_CAPACITY,MemorySegment.ofArray(data),0,size);return data;
        }
        String diagnostics(){synchronized(log){return log.toString(StandardCharsets.UTF_8);}}
        private final ByteArrayOutputStream log=new ByteArrayOutputStream();
        void drain(Process p){Thread.ofVirtual().name("irkut-vulkan-stderr").start(()->{try(var in=p.getErrorStream()){byte[] bytes=new byte[4096];for(int n;(n=in.read(bytes))!=-1;){synchronized(log){int keep=Math.min(n,65536-log.size());if(keep>0)log.write(bytes,0,keep);}}}catch(IOException ignored){}});}
        public synchronized void run(){if(done)return;done=true;Process p=process;Path d=dir;ВстроенныйVulkan e=embedded;process=null;dir=null;embedded=null;
            try{if(e!=null)e.abort();if(p!=null){НативныйПроцесс.terminate(p);try{p.getOutputStream().close();}catch(IOException ignored){}try{p.getInputStream().close();}catch(IOException ignored){}try{p.getErrorStream().close();}catch(IOException ignored){}}}
            finally{try{if(sharedArena!=null)sharedArena.close();}catch(RuntimeException ex){System.err.println("Vulkan mapping cleanup: "+ex);}finally{sharedArena=null;sharedMemory=null;try{if(d!=null)НативныйПроцесс.clean(d);}catch(IOException ex){System.err.println("Vulkan cleanup: "+ex);}finally{LIVE.remove(this);}}}
        }
    }
    private final boolean windowMode;
    private boolean windowOpen,windowVisible;
    private int windowWidth,windowHeight;
    private long presented,swapchains;
    private long pipelines,buffers,targets,memory,completed;

    public СеансVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс){
        this(путь,индекс,требовать_графическое,таймаут_мс,0,0,false);
    }
    /** Открывает постоянный сеанс с нативным окном. Оконный бэкенд выполняется в изолированном процессе. */
    public СеансVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота){
        this(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,true);
    }
    private СеансVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int w,int h,boolean window){
        windowMode=window;
        if(window)windowSize(w,h);
        context=new КонтекстVulkan(путь,индекс,требовать_графическое,таймаут_мс,this);
        timeout=таймаут_мс;
        Path exe=НативныйПроцесс.executable(путь);
        try{
            if(ВстроенныйVulkan.enabled(exe,window)){LIVE.add(cleanup);embedded=new ВстроенныйVulkan(exe,индекс,требовать_графическое,timeout);cleanup.embedded=embedded;pid=ProcessHandle.current().pid();return;}
            int protocol=НативныйПроцесс.protocol(exe);shared=protocol>=3&&Boolean.parseBoolean(System.getProperty("irkut.vulkan.shared","true"));LIVE.add(cleanup);dir=Files.createTempDirectory("irkut-vk-session-");cleanup.dir=dir;
            var args=new ArrayList<>(List.of(window?(shared?"window-shared":"window-binary"):(shared?"serve-shared":"serve-binary"),Integer.toString(индекс),требовать_графическое?"1":"0"));
            if(window){args.add(Integer.toString(w));args.add(Integer.toString(h));}
            process=new ProcessBuilder(НативныйПроцесс.command(exe,args))
                .directory(dir.toFile()).start();cleanup.process=process;pid=process.pid();cleanup.drain(process);process.onExit().thenRun(cleanup::run);
            replies=process.getInputStream();commands=process.getOutputStream();
            if(!(shared?"READY 3":"READY 2").equals(timed(this::line)))throw new IOException("Несовместимый протокол Vulkan");
            if(window)windowCommand("window-info",null,false);
        }catch(IOException|RuntimeException e){abort();throw new IllegalStateException("Не удалось открыть сеанс Vulkan: "+cleanup.diagnostics(),e);}
    }
    private String line() throws IOException {
        ByteArrayOutputStream data=new ByteArrayOutputStream(128);
        for(int i=0;i<256;i++){int b=replies.read();if(b==-1)throw new EOFException("Нативный процесс завершился");if(b=='\n')return data.toString(StandardCharsets.US_ASCII);if(b=='\r'){if(replies.read()=='\n')return data.toString(StandardCharsets.US_ASCII);throw new IOException("Неверное окончание строки Vulkan");}if(b<32||b>126)throw new IOException("Неверный ответ Vulkan");data.write(b);}
        throw new IOException("Слишком длинный ответ Vulkan");
    }
    private <T> T timed(Callable<T> work) throws IOException {
        FutureTask<T> task=new FutureTask<>(work);Thread.startVirtualThread(task);
        try{return task.get(timeout,TimeUnit.MILLISECONDS);}
        catch(TimeoutException e){task.cancel(true);throw new IOException("Истекло время операции Vulkan",e);}
        catch(InterruptedException e){task.cancel(true);Thread.currentThread().interrupt();throw new IOException("Операция Vulkan прервана",e);}
        catch(ExecutionException e){throw new IOException("Ошибка нативного протокола Vulkan",e.getCause());}
    }
    private void send(String command)throws IOException{send(command,null);}
    private void send(String command,byte[] input)throws IOException{send(command,input,0);}
    private boolean send(String command,byte[] input,int outputSize)throws IOException{
        int inputSize=input==null?0:input.length;
        boolean useMap=shared&&(inputSize>=SHARED_THRESHOLD||outputSize>=SHARED_THRESHOLD)&&cleanup.prepareShared();
        boolean mappedInput=useMap&&inputSize>=SHARED_THRESHOLD,mappedOutput=useMap&&outputSize>=SHARED_THRESHOLD;
        if(mappedInput)cleanup.putShared(input);
        commands.write((command+"\n").getBytes(StandardCharsets.US_ASCII));
        if(!command.equals("quit")){
            var data=new DataOutputStream(commands);data.writeInt(mappedInput?-inputSize:inputSize);
            if(shared)data.writeInt(mappedOutput?-outputSize:outputSize);
            if(input!=null&&!mappedInput)data.write(input);
        }
        commands.flush();return mappedOutput;
    }
    private long[] response() throws IOException {
        String[] parts=line().split(" ",-1);if(parts.length!=5||!parts[0].equals("OK"))throw new IOException("Неверный ответ Vulkan");
        long[] result=new long[4];for(int i=0;i<4;i++){result[i]=Long.parseLong(parts[i+1]);if(result[i]<0)throw new IOException("Отрицательная статистика Vulkan");}
        if(result[3]>268435456L)throw new IOException("Превышен бюджет памяти Vulkan");return result;
    }
    private void update(long[] r){pipelines=r[0];buffers=r[1];targets=r[2];memory=r[3];}
    private void requireOpen(){if(closed)throw new IllegalStateException("Сеанс Vulkan закрыт");if(embedded==null&&!process.isAlive()){abort();throw new IllegalStateException("Процесс Vulkan завершился");}}
    private record Result(byte[] data,long[] stats){}
    synchronized Изображение execute(int w,int h,ArrayList<String> args,byte[] input){
        return Изображение.из_rgba(w,h,executeBytes(args.get(0)+" "+String.join(" ",args.subList(3,args.size())),input,w*h*4));
    }
    private byte[] executeBytes(String cmd,byte[] input,int size){
        requireOpen();
        try{
            if(embedded!=null){byte[] data=new byte[size];long[] stats=embedded.execute(cmd,input,data);update(stats);completed++;return data;}
            Result result=timed(()->{
                boolean mapped=send(cmd,input,size);long[] stats=response();int length=new DataInputStream(replies).readInt();if(length!=(mapped?-size:size))throw new IOException("Неверный размер результата Vulkan");byte[] data;if(mapped)data=cleanup.getShared(size);else{data=new byte[size];new DataInputStream(replies).readFully(data);}return new Result(data,stats);
            });
            update(result.stats());completed++;return result.data();
        }catch(IOException|RuntimeException e){abort();throw new IllegalStateException("Сеанс Vulkan завершён после ошибки: "+cleanup.diagnostics(),e);}
    }
    /** Синхронно освобождает буферы и конвейеры, не уничтожая VkDevice. */
    public synchronized void освободить_кэш(){requireOpen();try{long[] r=embedded!=null?embedded.execute("trim",null,null):timed(()->{send("trim");return response();});if(r[3]!=0)throw new IOException("Кэш не освобождён");update(r);texture=false;activeTexture=-1;residentTextures.clear();textureSizes.clear();resourceSizes.clear();resourceKinds.clear();}catch(IOException|RuntimeException e){abort();throw new IllegalStateException("Ошибка очистки Vulkan",e);}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение обработать(Изображение изображение,ОперацияVulkan операция){requireOpen();return context.обработать(изображение,операция);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение треугольники(int ширина,int высота,Цвет фон,ВершинаVulkan... вершины){requireOpen();return context.треугольники(ширина,высота,фон,вершины);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение треугольник(int ширина,int высота,Цвет фон,ВершинаVulkan первая,ВершинаVulkan вторая,ВершинаVulkan третья){requireOpen();return context.треугольник(ширина,высота,фон,первая,вторая,третья);}
    private void command(String cmd,byte[] input){requireOpen();try{long[] r=embedded!=null?embedded.execute(cmd,input,null):timed(()->{send(cmd,input);return response();});update(r);}catch(IOException|RuntimeException e){abort();throw new IllegalStateException("Ошибка ресурса Vulkan: "+cleanup.diagnostics(),e);}}
    /** Заменяет единственную резидентную текстуру сеанса. Формат RGBA8 UNORM, без mipmap. */
    public synchronized void загрузить_текстуру(Изображение изображение,РежимФильтрацииVulkan фильтрация,РежимАдресацииVulkan адресация){
        Objects.requireNonNull(изображение);Objects.requireNonNull(фильтрация);Objects.requireNonNull(адресация);
        int w=изображение.ширина(),h=изображение.высота();if(w<=0||h<=0||(long)w*h>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер текстуры");
        command("texture "+w+" "+h+" "+фильтрация.ordinal()+" "+адресация.ordinal(),изображение.в_rgba());texture=true;activeTexture=0;residentTextures.add(0);textureSizes.put(0,((long)w<<32)|h);
    }
    public synchronized boolean есть_текстура(){return открыт()&&texture;}
    public synchronized void освободить_текстуру(){requireOpen();if(texture){command("texture-free",null);texture=false;residentTextures.remove(activeTexture);textureSizes.remove(activeTexture);activeTexture=-1;}}
    /** Устанавливает ограниченный пользовательский фрагментный шейдер для текстурированного конвейера. */
    public synchronized void установить_шейдер(ФрагментныйШейдерVulkan шейдер){byte[] code=Objects.requireNonNull(шейдер).код();command("shader "+code.length,code);}
    public synchronized void стандартный_шейдер(){command("shader-default",null);}
    public synchronized void смешивание_2D(boolean включить){command("blend-2d "+(включить?"1":"0"),null);}
    /** Рисует треугольники с резидентной текстурой, цветом вершины и буфером глубины; альфа не смешивается. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение текстурированные_треугольники(int ширина,int высота,Цвет фон,ВершинаТекстурыVulkan... вершины){
        requireOpen();if(!texture)throw new IllegalStateException("Текстура не загружена");Objects.requireNonNull(фон);Objects.requireNonNull(вершины);
        if(ширина<=0||высота<=0||(long)ширина*высота>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ||вершины.length==0||вершины.length>300000||вершины.length%3!=0)throw new IllegalArgumentException("Размер кадра или число вершин");
        var args=new ArrayList<>(List.of("textured","0","0",Integer.toString(ширина),Integer.toString(высота),Integer.toUnsignedString(фон.rgba8888()),Integer.toString(вершины.length)));
        var b=java.nio.ByteBuffer.allocate(вершины.length*36).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for(var v:вершины){b.putFloat((float)v.горизонталь()).putFloat((float)v.вертикаль()).putFloat((float)v.глубина());Цвет c=v.цвет();b.putFloat(c.красный()/255f).putFloat(c.зелёный()/255f).putFloat(c.синий()/255f).putFloat(c.альфа()/255f).putFloat((float)v.текстура_горизонталь()).putFloat((float)v.текстура_вертикаль());}
        return execute(ширина,высота,args,b.array());
    }
    private static void windowSize(int w,int h){if(w<=0||h<=0||w>8192||h>8192||(long)w*h>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер окна Vulkan");}
    private void requireWindow(){requireOpen();if(!windowMode)throw new IllegalStateException("Сеанс не имеет окна Vulkan");}
    private void windowCommand(String cmd,byte[] input,boolean stats){
        requireWindow();
        try{timed(()->{
            
            send(cmd,input);if(stats)update(response());
            String[] r=line().split(" ",-1);
            if(r.length!=7||!r[0].equals("WINDOW")||!r[1].matches("[01]")||!r[2].matches("[01]"))throw new IOException("Неверное состояние окна Vulkan");
            int w=Integer.parseInt(r[3]),h=Integer.parseInt(r[4]);long frames=Long.parseLong(r[5]),swaps=Long.parseLong(r[6]);
            if(w<0||h<0||frames<presented||swaps<swapchains)throw new IOException("Неверная статистика окна Vulkan");
            windowOpen=r[1].equals("1");windowVisible=r[2].equals("1");windowWidth=w;windowHeight=h;presented=frames;swapchains=swaps;return null;
        });}catch(IOException|RuntimeException e){abort();throw new IllegalStateException("Ошибка окна Vulkan: "+cleanup.diagnostics(),e);}
    }
    /** Обрабатывает накопленные оконные события. Возвращает ложь после запроса закрытия окна. */
    public synchronized boolean обновить_окно(){windowCommand("window-info",null,false);return windowOpen;}
    public synchronized boolean окно_открыто(){return открыт()&&windowMode&&windowOpen;}
    public synchronized boolean окно_видимо(){return окно_открыто()&&windowVisible;}
    public synchronized int ширина_окна(){return windowWidth;}
    public synchronized int высота_окна(){return windowHeight;}
    /** Запрашивает изменение размера. Оконный менеджер может применить иной размер. */
    public synchronized void размер_окна(int ширина,int высота){windowSize(ширина,высота);windowCommand("window-resize "+ширина+" "+высота,null,false);}
    public synchronized long кадров_показано(){return presented;}
    public synchronized long создано_цепочек_обмена(){return swapchains;}
    private static void vertexCount(int n){if(n==0||n>300000||n%3!=0)throw new IllegalArgumentException("Количество вершин вне диапазона");}
    private static void vertex(java.nio.ByteBuffer b,double x,double y,double z,Цвет c){b.putFloat((float)x).putFloat((float)y).putFloat((float)z);b.putFloat(c.красный()/255f).putFloat(c.зелёный()/255f).putFloat(c.синий()/255f).putFloat(c.альфа()/255f);}
    /** Отображает цветные треугольники. Возвращает истину, если кадр принят для показа. Без чтения результата в JVM. */
    public synchronized boolean показать_треугольники(Цвет фон,ВершинаVulkan... вершины){
        requireWindow();Objects.requireNonNull(фон);Objects.requireNonNull(вершины);vertexCount(вершины.length);
        var b=java.nio.ByteBuffer.allocate(вершины.length*28).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for(var v:вершины)vertex(b,v.горизонталь(),v.вертикаль(),v.глубина(),v.цвет());
        long before=presented;windowCommand("present "+Integer.toUnsignedString(фон.rgba8888())+" "+вершины.length,b.array(),true);return presented>before;
    }
    /** Отображает текстурированные треугольники с текущей резидентной текстурой и шейдером. */
    public synchronized boolean показать_текстурированные_треугольники(Цвет фон,ВершинаТекстурыVulkan... вершины){
        requireWindow();if(!texture)throw new IllegalStateException("Текстура не загружена");Objects.requireNonNull(фон);Objects.requireNonNull(вершины);vertexCount(вершины.length);
        var b=java.nio.ByteBuffer.allocate(вершины.length*36).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for(var v:вершины){vertex(b,v.горизонталь(),v.вертикаль(),v.глубина(),v.цвет());b.putFloat((float)v.текстура_горизонталь()).putFloat((float)v.текстура_вертикаль());}
        long before=presented;windowCommand("present-textured "+Integer.toUnsignedString(фон.rgba8888())+" "+вершины.length,b.array(),true);return presented>before;
    }
    private static byte[] perspectiveVertices(ВершинаПерспективыVulkan[] vertices){
        Objects.requireNonNull(vertices);vertexCount(vertices.length);
        var b=java.nio.ByteBuffer.allocate(vertices.length*40).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for(var v:vertices){vertex(b,v.горизонталь(),v.вертикаль(),v.глубина(),v.цвет());b.putFloat((float)v.текстура_горизонталь()).putFloat((float)v.текстура_вертикаль()).putFloat((float)v.однородная_координата());}
        return b.array();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public synchronized Изображение перспективные_треугольники(int ширина,int высота,Цвет фон,ВершинаПерспективыVulkan... вершины){
        requireOpen();if(!texture)throw new IllegalStateException("Текстура не загружена");Objects.requireNonNull(фон);
        if(ширина<=0||высота<=0||(long)ширина*высота>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер кадра");
        byte[] data=perspectiveVertices(вершины);
        var args=new ArrayList<>(List.of("perspective","0","0",Integer.toString(ширина),Integer.toString(высота),Integer.toUnsignedString(фон.rgba8888()),Integer.toString(вершины.length)));
        return execute(ширина,высота,args,data);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized boolean показать_перспективные_треугольники(Цвет фон,ВершинаПерспективыVulkan... вершины){
        requireWindow();if(!texture)throw new IllegalStateException("Текстура не загружена");Objects.requireNonNull(фон);
        byte[] data=perspectiveVertices(вершины);long before=presented;windowCommand("present-perspective "+Integer.toUnsignedString(фон.rgba8888())+" "+вершины.length,data,true);return presented>before;
    }
    public synchronized long выполнено(){return completed;}
    public synchronized long создано_конвейеров(){return pipelines;}
    public synchronized long создано_буферов(){return buffers;}
    public synchronized long создано_кадровых_целей(){return targets;}
    /** Сумма размеров живых выделений VkDeviceMemory, без внутренней памяти драйвера. */
    public synchronized long память_байт(){return открыт()?memory:0;}
    public synchronized long идентификатор_процесса(){return pid;}
    public synchronized boolean открыт(){if(closed)return false;if(embedded==null&&!process.isAlive()){abort();return false;}return true;}
    public synchronized void закрыть(){close();}
    @Override public synchronized void close(){if(closed)return;try{if(embedded!=null){embedded.close();return;}timed(()->{send("quit");commands.close();if(process.waitFor()!=0)throw new IOException("Ошибка завершения Vulkan");return null;});}catch(IOException e){abort();throw new IllegalStateException("Не удалось штатно закрыть сеанс Vulkan",e);}finally{abort();}}
    private void abort(){closed=true;memory=0;texture=false;activeTexture=-1;residentTextures.clear();textureSizes.clear();resourceSizes.clear();resourceKinds.clear();cleanable.clean();process=null;embedded=null;replies=null;commands=null;dir=null;}
}
