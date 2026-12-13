package иркут.ресурсы;

import иркут.данные.ТаблицаCsv;
import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.данные.ФорматXml;
import иркут.данные.ЭлементXml;
import иркут.изображения.Изображение;
import иркут.потоки.АсинхроннаяЗадача;
import иркут.потоки.ИсполнительЗадач;
import иркут.рантайм.IrkutMetadata;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/**
 * Потокобезопасный менеджер ресурсов с кэшированием, подсчётом ссылок, встроенными загрузчиками и асинхронной загрузкой.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public final class МенеджерРесурсов implements AutoCloseable {
    private record Ключ(Class<?> type, String path) {}

    private final ИсточникРесурсов source;
    private final Map<Class<?>, ЗагрузчикРесурса<?>> loaders = new ConcurrentHashMap<>();
    private final Map<Ключ, СсылкаРесурса<?>> cache = new LinkedHashMap<>();
    private boolean closed, reloading;
    private int loading;

    public МенеджерРесурсов(ИсточникРесурсов источник) {
        this.source = Objects.requireNonNull(источник, "источник");
        registerDefaults();
    }

    private void registerDefaults() {
        зарегистрировать(byte[].class, (path, src, mgr) -> src.читать_байты(path));
        зарегистрировать(String.class, (path, src, mgr) -> src.читать_текст(path));
        зарегистрировать(УзелДанных.class, (path, src, mgr) -> ФорматJson.разобрать(src.читать_текст(path)));
        зарегистрировать(ТаблицаCsv.class, (path, src, mgr) -> ТаблицаCsv.разобрать(src.читать_текст(path)));
        зарегистрировать(ЭлементXml.class, (path, src, mgr) -> ФорматXml.разобрать(src.читать_текст(path)));
        зарегистрировать(Изображение.class, (path, src, mgr) -> {
            try (InputStream in = src.открыть_поток(path)) {
                BufferedImage img = ImageIO.read(in);
                if (img == null) {
                    throw new IOException("Неподдерживаемый формат изображения: " + path);
                }
                return Изображение.из_awt(img);
            }
        });
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ИсточникРесурсов источник() {
        return source;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public synchronized <T> void зарегистрировать(Class<T> тип, ЗагрузчикРесурса<T> загрузчик) {
        ensureOpen();
        if (reloading || loading != 0) throw new IllegalStateException("Загрузка ресурса выполняется");
        Objects.requireNonNull(тип, "тип");
        Objects.requireNonNull(загрузчик, "загрузчик");
        loaders.put(тип, загрузчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    @SuppressWarnings("unchecked")
    public synchronized <T> T загрузить(Class<T> тип, String путь) {
        ensureOpen();
        if (reloading) throw new IllegalStateException("Вложенная загрузка при перезагрузке");
        Objects.requireNonNull(тип, "тип");
        String norm = ИсточникРесурсов.нормализовать_путь(путь);
        Ключ key = new Ключ(тип, norm);
        СсылкаРесурса<T> existing = (СсылкаРесурса<T>) cache.get(key);
        if (existing != null && existing.состояние() == СостояниеРесурса.ГОТОВ) {
            existing.incrementRefs();
            return existing.получить();
        }
        if (existing != null && existing.состояние() == СостояниеРесурса.ЗАГРУЖАЕТСЯ) throw new IllegalStateException("Циклическая загрузка: " + norm);
        ЗагрузчикРесурса<T> loader = (ЗагрузчикРесурса<T>) loaders.get(тип);
        if (loader == null) {
            throw new NoSuchElementException("Не зарегистрирован загрузчик для типа: " + тип.getName());
        }
        СсылкаРесурса<T> ref = existing != null ? existing : new СсылкаРесурса<>(тип, norm);
        cache.put(key, ref);
        ref.setLoading();
        loading++;
        try {
            T loaded = Objects.requireNonNull(loader.загрузить(norm, source, this), "Загрузчик вернул null");
            ref.setReady(loaded);
            ref.incrementRefs();
            return loaded;
        } catch (Exception e) {
            ref.setError(e);
            if (e instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException("Ошибка загрузки ресурса '" + norm + "': " + e.getMessage(), e);
        } catch (Error e) { ref.setError(e); throw e; } finally { loading--; }
    }

    /** Замена уже загруженного ресурса без изменения счётчика ссылок; только для объектов без явного закрытия. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    @SuppressWarnings("unchecked")
    public synchronized <T> T перезагрузить(Class<T> тип,String путь) {
        ensureOpen(); if (reloading || loading != 0) throw new IllegalStateException("Загрузка ресурса выполняется");
        var key=new Ключ(Objects.requireNonNull(тип),ИсточникРесурсов.нормализовать_путь(путь));
        var ref=(СсылкаРесурса<T>)cache.get(key);
        if(ref==null||ref.состояние()!=СостояниеРесурса.ГОТОВ)throw new NoSuchElementException("Ресурс не загружен: "+путь);
        if(ref.получить() instanceof AutoCloseable)throw new IllegalStateException("Перезагрузка закрываемого ресурса требует отдельного управления временем жизни");
        var loader=(ЗагрузчикРесурса<T>)loaders.get(тип);
        if(loader==null)throw new NoSuchElementException("Нет загрузчика");
        reloading=true;
        try {
            T value=тип.cast(Objects.requireNonNull(loader.загрузить(key.path(),source,this)));
            if(value instanceof AutoCloseable c){try{c.close();}catch(Exception e){throw new IllegalStateException("Ошибка закрытия нового ресурса",e);}throw new IllegalStateException("Новый ресурс требует закрытия");}
            ref.setReady(value);return value;
        }catch(RuntimeException e){throw e;}catch(Exception e){throw new IllegalStateException("Ошибка перезагрузки: "+путь,e);}finally{reloading=false;}
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> АсинхроннаяЗадача<T> загрузить_асинхронно(
            Class<T> тип,
            String путь,
            ИсполнительЗадач исполнитель) {
        Objects.requireNonNull(исполнитель, "исполнитель");
        return исполнитель.вычислить(() -> загрузить(тип, путь));
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> T найти(Class<T> тип, String путь) {
        Objects.requireNonNull(тип, "тип");
        Ключ key = new Ключ(тип, ИсточникРесурсов.нормализовать_путь(путь));
        СсылкаРесурса<T> ref = (СсылкаРесурса<T>) cache.get(key);
        return ref != null && ref.состояние() == СостояниеРесурса.ГОТОВ ? ref.найти() : null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> T получить(Class<T> тип, String путь) {
        T found = найти(тип, путь);
        if (found == null) {
            throw new NoSuchElementException("Ресурс не загружен: " + путь);
        }
        return found;
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> СсылкаРесурса<T> ссылка(Class<T> тип, String путь) {
        Objects.requireNonNull(тип, "тип");
        Ключ key = new Ключ(тип, ИсточникРесурсов.нормализовать_путь(путь));
        return (СсылкаРесурса<T>) cache.get(key);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public synchronized boolean загружен(Class<?> тип, String путь) {
        Objects.requireNonNull(тип, "тип");
        Ключ key = new Ключ(тип, ИсточникРесурсов.нормализовать_путь(путь));
        СсылкаРесурса<?> ref = cache.get(key);
        return ref != null && ref.состояние() == СостояниеРесурса.ГОТОВ;
    }

    public synchronized int количество_загруженных() {
        int count = 0;
        for (СсылкаРесурса<?> ref : cache.values()) {
            if (ref.состояние() == СостояниеРесурса.ГОТОВ) {
                count++;
            }
        }
        return count;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public synchronized boolean освободить(Class<?> тип, String путь) {
        if (reloading) throw new IllegalStateException("Загрузка ресурса выполняется");
        Objects.requireNonNull(тип, "тип");
        Ключ key = new Ключ(тип, ИсточникРесурсов.нормализовать_путь(путь));
        СсылкаРесурса<?> ref = cache.get(key);
        if (ref != null && ref.состояние() == СостояниеРесурса.ЗАГРУЖАЕТСЯ) throw new IllegalStateException("Ресурс загружается");
        if (ref == null) {
            return false;
        }
        if (ref.decrementRefs() <= 0) {
            unloadRef(key, ref);
            return true;
        }
        return false;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public synchronized boolean выгрузить(Class<?> тип, String путь) {
        if (reloading) throw new IllegalStateException("Загрузка ресурса выполняется");
        Objects.requireNonNull(тип, "тип");
        Ключ key = new Ключ(тип, ИсточникРесурсов.нормализовать_путь(путь));
        СсылкаРесурса<?> ref = cache.get(key);
        if (ref != null && ref.состояние() == СостояниеРесурса.ЗАГРУЖАЕТСЯ) throw new IllegalStateException("Ресурс загружается");
        if (ref == null) {
            return false;
        }
        unloadRef(key, ref);
        return true;
    }

    private void unloadRef(Ключ key, СсылкаРесурса<?> ref) {
        cache.remove(key);
        Object val = ref.найти();
        ref.setUnloaded();
        if (val instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception ignored) {}
        }
    }

    public synchronized void выгрузить_все() {
        if (reloading || loading != 0) throw new IllegalStateException("Загрузка ресурса выполняется");
        for (Map.Entry<Ключ, СсылкаРесурса<?>> e : new ArrayList<>(cache.entrySet())) {
            unloadRef(e.getKey(), e.getValue());
        }
        cache.clear();
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Менеджер ресурсов закрыт");
        }
    }

    public void закрыть() {
        close();
    }

    @Override
    public synchronized void close() {
        if (reloading || loading != 0) throw new IllegalStateException("Загрузка ресурса выполняется");
        if (!closed) {
            closed = true;
            выгрузить_все();
        }
    }
}
