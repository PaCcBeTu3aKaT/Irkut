package иркут.графика.vulkan;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import иркут.рантайм.IrkutMetadata;
/** Внутренняя реализация ограниченного нативного вызова. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
final class НативныйПроцесс {
    static Path executable(String path){Path p=Path.of(path).toAbsolutePath().normalize();if(!Files.isRegularFile(p)||!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))throw new IllegalArgumentException("Требуется JAR-бэкенд Vulkan: "+p);return p;}
    static int protocol(Path path)throws IOException {try(var j=new JarFile(path.toFile())){var m=j.getManifest();String v=m==null?null:m.getMainAttributes().getValue("Irkut-Vulkan-Protocol");if("3".equals(v))return 3;if("2".equals(v))return 2;throw new IOException("Требуется бинарный протокол Vulkan 2 или 3");}}
    static List<String> command(Path executable,List<String> args)throws IOException {
        ArrayList<String> cmd=new ArrayList<>();
        String mode=args.getFirst();
        boolean windows=System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
        if(!Set.of("list","compute","triangle","serve-binary","window-binary","serve-shared","window-shared").contains(mode))throw new IOException("Неизвестный режим Vulkan: "+mode);
        cmd.add(Path.of(System.getProperty("java.home"),"bin",windows?"java.exe":"java").toString());
        cmd.add("--enable-native-access=ALL-UNNAMED");
        cmd.add("-Dirkut.vulkan.parent.pid="+ProcessHandle.current().pid());
        ProcessHandle.current().info().startInstant().ifPresent(t->cmd.add("-Dirkut.vulkan.parent.start="+t.toEpochMilli()));
        cmd.add("-XX:-CreateCoredumpOnCrash");
        cmd.add("-jar");cmd.add(executable.toString());
        cmd.addAll(args);return cmd;
    }
    static String run(Path executable,List<String> args,Path dir,int timeout)throws IOException {
        List<String> cmd=command(executable,args);
        Path log=dir.resolve("process.log"),err=dir.resolve("process.err");Process p=new ProcessBuilder(cmd).directory(dir.toFile()).redirectOutput(log.toFile()).redirectError(err.toFile()).start();
        try{p.getOutputStream().close();if(!p.waitFor(timeout,TimeUnit.MILLISECONDS))throw new IOException("Истекло время выполнения Vulkan");
            String result;try(InputStream in=Files.newInputStream(log)){result=new String(in.readNBytes(65536),StandardCharsets.UTF_8);}
            if(p.exitValue()!=0){String detail;try(InputStream in=Files.newInputStream(err)){detail=new String(in.readNBytes(65536),StandardCharsets.UTF_8);}throw new IOException("Нативный процесс: код "+p.exitValue()+": "+result+"\n"+detail);}return result;
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Нативный процесс прерван",e);}
        finally{terminate(p);}
    }
    static void terminate(Process p){
        boolean interrupted=Thread.interrupted();
        try{if(p.isAlive()){try(var descendants=p.descendants()){descendants.forEach(ProcessHandle::destroyForcibly);}p.destroyForcibly();long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);while(p.isAlive()&&System.nanoTime()<deadline){try{p.waitFor(50,TimeUnit.MILLISECONDS);}catch(InterruptedException e){interrupted=true;}}}}
        finally{if(interrupted)Thread.currentThread().interrupt();}
    }
    static void clean(Path dir)throws IOException {try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}catch(NoSuchFileException e){if(Files.exists(dir))throw e;}}
}
