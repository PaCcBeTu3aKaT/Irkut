package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class НастройкиПриложения {
    public static final int МАКСИМУМ_БАЙТОВ=8*1024*1024;
    private final Path path;private final TreeMap<String,String> values=new TreeMap<>();private boolean dirty;
    public НастройкиПриложения(String path){this.path=Path.of(Objects.requireNonNull(path)).toAbsolutePath().normalize();if(this.path.getFileName()==null)throw new IllegalArgumentException("Путь файла");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static НастройкиПриложения для_приложения(String id){return new НастройкиПриложения(Path.of(КаталогиПриложения.настройки(id),"settings.properties").toString());}
    private static String validate(String s){Objects.requireNonNull(s);if(!StandardCharsets.UTF_8.newEncoder().canEncode(s))throw new IllegalArgumentException("Некорректный Unicode");return s;}
    private static String key(String s){if(validate(s).isEmpty())throw new IllegalArgumentException("Пустой ключ");return s;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String путь(){return path.toString();}
    public synchronized boolean изменены(){return dirty;}
    public synchronized boolean содержит(String k){return values.containsKey(key(k));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized List<String> ключи(){return List.copyOf(values.keySet());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized String текст(String k,String fallback){return values.getOrDefault(key(k),Objects.requireNonNull(fallback));}
    public synchronized long целое(String k,long fallback){String v=values.get(key(k));if(v==null)return fallback;return Long.parseLong(v);}
    public synchronized double дробное(String k,double fallback){String v=values.get(key(k));if(v==null)return fallback;double q=Double.parseDouble(v);if(!Double.isFinite(q))throw new IllegalArgumentException("Неконечное число в настройках");return q;}
    public synchronized boolean логическое(String k,boolean fallback){String v=values.get(key(k));if(v==null)return fallback;if(v.equals("истина"))return true;if(v.equals("ложь"))return false;throw new IllegalArgumentException("Логическое значение настройки: "+k);}
    public synchronized void установить(String k,String v){k=key(k);v=validate(v);String old=values.put(k,v);if(!v.equals(old))dirty=true;}
    public synchronized void установить(String k,long v){установить(k,Long.toString(v));}
    public synchronized void установить(String k,double v){if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечное число");установить(k,Double.toString(v));}
    public synchronized void установить(String k,boolean v){установить(k,v?"истина":"ложь");}
    public synchronized void удалить(String k){if(values.remove(key(k))!=null)dirty=true;}
    public synchronized void очистить(){if(!values.isEmpty()){values.clear();dirty=true;}}
    public synchronized boolean загрузить(){try{byte[] bytes;try(InputStream in=Files.newInputStream(path)){bytes=in.readNBytes(МАКСИМУМ_БАЙТОВ+1);}catch(NoSuchFileException e){return false;}if(bytes.length>МАКСИМУМ_БАЙТОВ)throw new IOException("Слишком большой файл настроек");String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();Properties p=new Properties();p.load(new StringReader(text));TreeMap<String,String> loaded=new TreeMap<>();for(String k:p.stringPropertyNames())loaded.put(key(k),validate(p.getProperty(k)));values.clear();values.putAll(loaded);dirty=false;return true;}catch(IOException e){throw new UncheckedIOException("Чтение настроек",e);}}
    public synchronized void сохранить(){Path tmp=null;try{Properties p=new Properties();p.putAll(values);StringWriter w=new StringWriter();p.store(w,"Irkut settings");byte[] bytes=w.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>МАКСИМУМ_БАЙТОВ)throw new IOException("Слишком большой файл настроек");Path dir=path.getParent();Files.createDirectories(dir);tmp=Files.createTempFile(dir,".irkut-settings-",".tmp");try(FileChannel ch=FileChannel.open(tmp,StandardOpenOption.WRITE)){ByteBuffer b=ByteBuffer.wrap(bytes);while(b.hasRemaining())ch.write(b);ch.force(true);}try{Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}tmp=null;dirty=false;}catch(IOException e){throw new UncheckedIOException("Запись настроек",e);}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}}
}
