package иркут.приложения;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** Ограниченный MRU-список путей с явным сохранением в снимок сеанса. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public final class НедавниеФайлы {
    private final int limit;
    private final LinkedHashSet<String> paths=new LinkedHashSet<>();
    public НедавниеФайлы(){this(20);}
    public НедавниеФайлы(int максимум){if(максимум<1||максимум>4096)throw new IllegalArgumentException("Размер списка");limit=максимум;}
    private static String normalize(String s){if(Objects.requireNonNull(s).isBlank()||!StandardCharsets.UTF_8.newEncoder().canEncode(s))throw new IllegalArgumentException("Путь");return Path.of(s).toAbsolutePath().normalize().toString();}
    public synchronized void добавить(String путь){String p=normalize(путь);paths.remove(p);paths.addFirst(p);while(paths.size()>limit)paths.removeLast();}
    public synchronized boolean удалить(String путь){return paths.remove(normalize(путь));}
    public synchronized void очистить(){paths.clear();}
    public int максимум(){return limit;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized List<String> список(){return List.copyOf(paths);}
    public synchronized void сохранить(ВосстановлениеСеанса хранилище) throws IOException {Map<String,byte[]> m=new LinkedHashMap<>();int i=0;for(String p:paths)m.put(Integer.toString(i++),p.getBytes(StandardCharsets.UTF_8));хранилище.сохранить(m);}
    public synchronized void загрузить(ВосстановлениеСеанса хранилище) throws IOException {var m=хранилище.прочитать();var next=new LinkedHashSet<String>();for(int i=0;i<m.size();i++){byte[] b=m.get(Integer.toString(i));if(b==null)throw new IOException("Неверный список недавних файлов");String p=normalize(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString());if(!next.add(p))throw new IOException("Дубликат пути");}while(next.size()>limit)next.removeLast();paths.clear();paths.addAll(next);}
}
