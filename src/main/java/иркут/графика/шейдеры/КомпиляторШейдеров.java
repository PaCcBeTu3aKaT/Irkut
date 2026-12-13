package иркут.графика.шейдеры;
import иркут.рантайм.IrkutMetadata;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.*;
/** Компиляция доверенного GLSL в SPIR-V для Vulkan 1.1 и независимая валидация. Не исполняет шейдеры. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.шейдеры")
public final class КомпиляторШейдеров {
    private final Path compiler,validator;private final int timeout;
    public КомпиляторШейдеров(String компилятор,String валидатор,int таймаут_мс){compiler=exe(компилятор);validator=exe(валидатор);if(таймаут_мс<100||таймаут_мс>120000)throw new IllegalArgumentException("Таймаут");timeout=таймаут_мс;}
    private static Path exe(String s){Path p=Path.of(s).toAbsolutePath().normalize();if(!Files.isRegularFile(p)||!Files.isExecutable(p))throw new IllegalArgumentException("Исполняемый файл недоступен: "+p);return p;}
    private void run(Path exe,Path dir,String... arguments)throws IOException{ArrayList<String> cmd=new ArrayList<>();cmd.add(exe.toString());cmd.addAll(Arrays.asList(arguments));Path log=dir.resolve("log.txt");Process p=new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();try{p.getOutputStream().close();if(!p.waitFor(timeout,TimeUnit.MILLISECONDS))throw new IOException("Таймаут инструмента шейдеров");if(p.exitValue()!=0)try(InputStream in=Files.newInputStream(log)){throw new IOException(new String(in.readNBytes(65536),StandardCharsets.UTF_8));}}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Прервано",e);}finally{if(p.isAlive()){p.descendants().forEach(ProcessHandle::destroyForcibly);p.destroyForcibly();try{p.waitFor(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}}}
    private static void clean(Path dir)throws IOException{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    private static void header(byte[] code){if(code.length<20||code.length>4_194_304||code.length%4!=0||(code[0]&255)!=3||(code[1]&255)!=2||(code[2]&255)!=35||(code[3]&255)!=7)throw new IllegalArgumentException("Некорректный заголовок SPIR-V");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public byte[] скомпилировать(String исходник,ВидШейдера вид){Objects.requireNonNull(исходник);Objects.requireNonNull(вид);if(исходник.length()>262144)throw new IllegalArgumentException("Исходник слишком велик");String stage=switch(вид){case ВЕРШИННЫЙ->"vert";case ФРАГМЕНТНЫЙ->"frag";case ВЫЧИСЛИТЕЛЬНЫЙ->"comp";};try{Path dir=Files.createTempDirectory("irkut-shader-");try{Files.writeString(dir.resolve("shader."+stage),исходник,StandardCharsets.UTF_8);run(compiler,dir,"-V","--target-env","vulkan1.1","-S",stage,"shader."+stage,"-o","shader.spv");Path out=dir.resolve("shader.spv");if(Files.size(out)>4_194_304)throw new IOException("SPIR-V слишком велик");byte[] code=Files.readAllBytes(out);header(code);run(validator,dir,"--target-env","vulkan1.1","shader.spv");return code;}finally{clean(dir);}}catch(IOException e){throw new IllegalArgumentException("Ошибка компиляции GLSL",e);}}
    public void проверить(byte[] код){Objects.requireNonNull(код);byte[] copy=код.clone();header(copy);try{Path dir=Files.createTempDirectory("irkut-shader-");try{Files.write(dir.resolve("shader.spv"),copy);run(validator,dir,"--target-env","vulkan1.1","shader.spv");}finally{clean(dir);}}catch(IOException e){throw new IllegalArgumentException("Ошибка валидации SPIR-V",e);}}
}
