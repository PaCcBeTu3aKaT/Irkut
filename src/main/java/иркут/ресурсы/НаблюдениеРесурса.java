package иркут.ресурсы;

import иркут.рантайм.IrkutMetadata;
import java.io.*;
import java.nio.file.NoSuchFileException;
import java.security.*;
import java.util.*;

/** Проверка изменения содержимого ресурса по SHA-256, без привязки к часам файловой системы. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ресурсы")
public final class НаблюдениеРесурса {
    private final ИсточникРесурсов source;
    private final String path;
    private final long limit;
    private byte[] fingerprint;
    private boolean busy;
    public НаблюдениеРесурса(ИсточникРесурсов источник,String путь,long максимум_байтов) throws IOException {source=Objects.requireNonNull(источник);path=ИсточникРесурсов.нормализовать_путь(путь);if(максимум_байтов<1)throw new IllegalArgumentException("Бюджет ресурса");limit=максимум_байтов;fingerprint=read();}
    private byte[] read() throws IOException {try(InputStream in=source.открыть_поток(path)){MessageDigest digest=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[8192];long n=0;for(int k;(k=in.read(buf))!=-1;){if(k==0)continue;if(k>limit-n)throw new IOException("Ресурс превышает бюджет наблюдения");n+=k;digest.update(buf,0,k);}return digest.digest();}catch(FileNotFoundException|NoSuchFileException e){return null;}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    public synchronized boolean проверить(Runnable обновить) throws IOException {Objects.requireNonNull(обновить);if(busy)throw new IllegalStateException("Повторный вход в наблюдение");busy=true;try{byte[] next=read();if(Arrays.equals(next,fingerprint))return false;обновить.run();fingerprint=next;return true;}finally{busy=false;}}
    public synchronized boolean существовал(){return fingerprint!=null;}
}
