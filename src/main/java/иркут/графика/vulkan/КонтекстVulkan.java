package иркут.графика.vulkan;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.изображения.Изображение;
import java.io.*;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Vulkan-бэкенд для внеэкранного рисования и вычислений. Каждый вызов создаёт отдельное нативное устройство. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public final class КонтекстVulkan {
    public static final int МАКСИМУМ_ПИКСЕЛЕЙ=4_194_304;
    private final Path executable;private final int index,timeout;private final boolean gpu;private final СеансVulkan session;
    public КонтекстVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс){this(путь,индекс,требовать_графическое,таймаут_мс,null);}
    КонтекстVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,СеансVulkan session){if(индекс<0||индекс>=64||таймаут_мс<100||таймаут_мс>120000)throw new IllegalArgumentException("Индекс или таймаут вне диапазона");executable=НативныйПроцесс.executable(путь);index=индекс;gpu=требовать_графическое;timeout=таймаут_мс;this.session=session;}
    /** Список совместимых устройств с очередью graphics+compute. Отсутствие устройств возвращает пустой массив. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static УстройствоVulkan[] устройства(String путь,int таймаут_мс){
        if(таймаут_мс<100||таймаут_мс>120000)throw new IllegalArgumentException("Таймаут вне диапазона");Path exe=НативныйПроцесс.executable(путь);
        try{String result;if(ВстроенныйVulkan.enabled(exe,false))result=ВстроенныйVulkan.list(exe,таймаут_мс);else{Path dir=Files.createTempDirectory("irkut-vk-");try{result=НативныйПроцесс.run(exe,List.of("list"),dir,таймаут_мс);}finally{НативныйПроцесс.clean(dir);}}ArrayList<УстройствоVulkan> devices=new ArrayList<>();for(String line:result.split("\\R")){if(line.isBlank())continue;String[] f=line.split("\\t",-1);if(f.length!=6||devices.size()>=64)throw new IOException("Неверный ответ Vulkan");devices.add(new УстройствоVulkan(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseUnsignedInt(f[2]),Integer.parseUnsignedInt(f[3]),Integer.parseUnsignedInt(f[4]),new String(HexFormat.of().parseHex(f[5]),StandardCharsets.UTF_8)));}return devices.toArray(УстройствоVulkan[]::new);}catch(IOException|IllegalArgumentException e){throw new IllegalStateException("Не удалось получить устройства Vulkan",e);}
    }
    private static void size(int w,int h){if(w<=0||h<=0||(long)w*h>МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер Vulkan-изображения вне диапазона");}
    private ArrayList<String> args(String mode){return new ArrayList<>(List.of(mode,Integer.toString(index),gpu?"1":"0"));}
    private Изображение execute(int w,int h,ArrayList<String> args,byte[] input){if(session!=null)return session.execute(w,h,args,input);if(ВстроенныйVulkan.enabled(executable,false)){try(var embeddedSession=new СеансVulkan(executable.toString(),index,gpu,timeout)){return embeddedSession.execute(w,h,args,input);}}try{Path dir=Files.createTempDirectory("irkut-vk-");try{if(input!=null){Path f=dir.resolve("input.rgba");Files.write(f,input);args.add(f.toString());}Path out=dir.resolve("output.rgba");args.add(out.toString());НативныйПроцесс.run(executable,args,dir,timeout);int n=w*h*4;if(Files.size(out)!=n)throw new IOException("Неверный размер результата Vulkan");return Изображение.из_rgba(w,h,Files.readAllBytes(out));}finally{НативныйПроцесс.clean(dir);}}catch(IOException e){throw new IllegalStateException("Операция Vulkan не выполнена",e);}}
    /** Вычислительный шейдер: фильтр над RGBA8 в кодированных (не линейных) цветах. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение обработать(Изображение изображение,ОперацияVulkan операция){Objects.requireNonNull(изображение);Objects.requireNonNull(операция);int w=изображение.ширина(),h=изображение.высота();size(w,h);var args=args("compute");args.add(Integer.toString(w*h));args.add(операция==ОперацияVulkan.ИНВЕРСИЯ?"0":"1");return execute(w,h,args,изображение.в_rgba());}
    /** Внеэкранный графический конвейер Vulkan. Цвета интерполируются в RGBA8 UNORM без смешивания. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение треугольник(int ширина,int высота,Цвет фон,ВершинаVulkan первая,ВершинаVulkan вторая,ВершинаVulkan третья){return треугольники(ширина,высота,фон,первая,вторая,третья);}
    /** Пакет независимых треугольников с буфером глубины. Меньшая глубина ближе, при равенстве побеждает последняя грань. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение треугольники(int ширина,int высота,Цвет фон,ВершинаVulkan... вершины){size(ширина,высота);Objects.requireNonNull(фон);Objects.requireNonNull(вершины);if(вершины.length==0||вершины.length>300000||вершины.length%3!=0)throw new IllegalArgumentException("Количество вершин вне диапазона");var args=args("triangle");args.add(Integer.toString(ширина));args.add(Integer.toString(высота));args.add(Integer.toUnsignedString(фон.rgba8888()));args.add(Integer.toString(вершины.length));ByteBuffer b=ByteBuffer.allocate(вершины.length*28).order(ByteOrder.LITTLE_ENDIAN);for(ВершинаVulkan v:вершины){b.putFloat((float)v.горизонталь()).putFloat((float)v.вертикаль()).putFloat((float)v.глубина());Цвет c=v.цвет();b.putFloat(c.красный()/255f).putFloat(c.зелёный()/255f).putFloat(c.синий()/255f).putFloat(c.альфа()/255f);}return execute(ширина,высота,args,b.array());}
}
