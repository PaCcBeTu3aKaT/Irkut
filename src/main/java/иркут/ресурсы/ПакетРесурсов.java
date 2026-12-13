package иркут.ресурсы;

import иркут.потоки.АсинхроннаяЗадача;
import иркут.потоки.ИсполнительЗадач;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Именованный пакет (манифест) ресурсов для групповой предзагрузки и выгрузки.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public final class ПакетРесурсов {
    private record Запись(Class<?> type, String path) {}

    private final String name;
    private final List<Запись> entries = new ArrayList<>();

    public ПакетРесурсов(String имя) {
        this.name = Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя пакета ресурсов");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    public synchronized int количество() { return entries.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized ПакетРесурсов добавить(Class<?> тип, String путь) {
        Objects.requireNonNull(тип, "тип");
        String norm = ИсточникРесурсов.нормализовать_путь(путь);
        entries.add(new Запись(тип, norm));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void загрузить(МенеджерРесурсов менеджер) {
        Objects.requireNonNull(менеджер, "менеджер");
        load(менеджер, snapshot());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<Void> загрузить_асинхронно(МенеджерРесурсов менеджер, ИсполнительЗадач исполнитель) {
        Objects.requireNonNull(менеджер, "менеджер");
        Objects.requireNonNull(исполнитель, "исполнитель");
        var list=snapshot();
        return исполнитель.запустить(()->load(менеджер,list));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void выгрузить(МенеджерРесурсов менеджер) {
        Objects.requireNonNull(менеджер, "менеджер");
        var list=snapshot();
        synchronized(менеджер){for(int i=list.size()-1;i>=0;i--){var e=list.get(i);менеджер.освободить(e.type,e.path);}}
    }
    private synchronized List<Запись> snapshot(){return List.copyOf(entries);}
    private static void load(МенеджерРесурсов manager,List<Запись> list){
        synchronized(manager){int loaded=0;try{for(var e:list){manager.загрузить(e.type,e.path);loaded++;}}
            catch(RuntimeException|Error failure){for(int i=loaded-1;i>=0;i--){var e=list.get(i);try{manager.освободить(e.type,e.path);}catch(RuntimeException|Error ex){if(ex!=failure)failure.addSuppressed(ex);}}throw failure;}}
    }
}
