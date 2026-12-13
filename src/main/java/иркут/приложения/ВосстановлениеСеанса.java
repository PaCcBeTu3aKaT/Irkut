package иркут.приложения;

import иркут.рантайм.IrkutMetadata;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Атомарный снимок сеанса в приватном каталоге приложения. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class ВосстановлениеСеанса {
    public static final int МАКСИМУМ_БАЙТОВ=64*1024*1024;
    private static final int MAGIC=0x49524B53;
    private final Path path;
    public ВосстановлениеСеанса(String путь) {
        path=Path.of(Objects.requireNonNull(путь)).toAbsolutePath().normalize();
        if(path.getFileName()==null) throw new IllegalArgumentException("Путь снимка");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String путь(){return path.toString();}
    public synchronized boolean существует(){return Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS);}
    public synchronized void удалить() throws IOException {Files.deleteIfExists(path);}
    private static byte[] hash(byte[] data){try{return MessageDigest.getInstance("SHA-256").digest(data);}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    private static byte[] key(String s){Objects.requireNonNull(s);if(s.isEmpty()||!StandardCharsets.UTF_8.newEncoder().canEncode(s))throw new IllegalArgumentException("Ключ снимка");byte[] b=s.getBytes(StandardCharsets.UTF_8);if(b.length>4096)throw new IllegalArgumentException("Длина ключа");return b;}
    public synchronized void сохранить(Map<String,byte[]> данные) throws IOException {
        Objects.requireNonNull(данные);if(данные.size()>4096)throw new IllegalArgumentException("Слишком много записей");
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(buf)){
            out.writeInt(MAGIC);out.writeInt(1);out.writeInt(данные.size());
            for(var e:new TreeMap<>(данные).entrySet()){
                byte[] k=key(e.getKey()), v=Objects.requireNonNull(e.getValue());
                if((long)buf.size()+8+k.length+v.length+32>МАКСИМУМ_БАЙТОВ)throw new IOException("Снимок слишком велик");
                out.writeInt(k.length);out.write(k);out.writeInt(v.length);out.write(v);
            }
        }
        byte[] bytes=buf.toByteArray();Path dir=path.getParent();Files.createDirectories(dir);Path tmp=Files.createTempFile(dir,".irkut-session-",".tmp");
        try{
            try(FileChannel ch=FileChannel.open(tmp,StandardOpenOption.WRITE)){
                for(byte[] b:new byte[][]{bytes,hash(bytes)}){ByteBuffer bb=ByteBuffer.wrap(b);while(bb.hasRemaining())ch.write(bb);}ch.force(true);
            }
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Map<String,byte[]> прочитать() throws IOException {
        byte[] data;try(InputStream in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){data=in.readNBytes(МАКСИМУМ_БАЙТОВ+1);}
        if(data.length<44||data.length>МАКСИМУМ_БАЙТОВ)throw new IOException("Размер снимка");
        byte[] payload=Arrays.copyOf(data,data.length-32);
        if(!MessageDigest.isEqual(hash(payload),Arrays.copyOfRange(data,data.length-32,data.length)))throw new IOException("Контрольная сумма снимка");
        Map<String,byte[]> result=new LinkedHashMap<>();
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(payload))){
            if(in.readInt()!=MAGIC||in.readInt()!=1)throw new IOException("Формат снимка");int n=in.readInt();if(n<0||n>4096)throw new IOException("Число записей");
            for(int i=0;i<n;i++){
                int k=in.readInt();if(k<1||k>4096||k>in.available())throw new IOException("Размер ключа");
                String name=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(k))).toString();
                int v=in.readInt();if(v<0||v>in.available()||result.containsKey(name))throw new IOException("Размер или дубликат записи");result.put(name,in.readNBytes(v));
            }
            if(in.available()!=0)throw new IOException("Лишние данные снимка");
        }
        return Collections.unmodifiableMap(result);
    }
}
