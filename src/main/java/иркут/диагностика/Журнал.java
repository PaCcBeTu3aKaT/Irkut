package иркут.диагностика;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Потокобезопасный журнал логирования с уровнями, шаблонами `{}` и подключаемыми обработчиками.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.диагностика")
public final class Журнал {
    private static final Map<String, Журнал> REGISTRY = new ConcurrentHashMap<>();

    private final String name;
    private volatile УровеньЛога level = УровеньЛога.ИНФО;
    private final List<Consumer<ЗаписьЛога>> handlers = new CopyOnWriteArrayList<>();

    private Журнал(String name) {
        this.name = name;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Журнал получить(String имя) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя журнала");
        }
        return REGISTRY.computeIfAbsent(имя, Журнал::new);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Журнал для_класса(Class<?> класс) {
        Objects.requireNonNull(класс, "класс");
        return получить(класс.getName());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УровеньЛога уровень() { return level; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void уровень(УровеньЛога уровень) {
        this.level = Objects.requireNonNull(уровень, "уровень");
    }

    public boolean включён(УровеньЛога уровень) {
        Objects.requireNonNull(уровень, "уровень");
        return this.level != УровеньЛога.ОТКЛЮЧЕНО && уровень.ordinal() >= this.level.ordinal();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void добавить_обработчик(Consumer<ЗаписьЛога> обработчик) {
        handlers.add(Objects.requireNonNull(обработчик, "обработчик"));
    }

    public void очистить_обработчики() {
        handlers.clear();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Consumer<ЗаписьЛога> консольный_обработчик() {
        return запись -> System.out.println(запись.форматировать());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Consumer<ЗаписьЛога> файловый_обработчик(Path файл) {
        Path target = Objects.requireNonNull(файл, "файл").toAbsolutePath().normalize();
        Object lock = new Object();
        return запись -> {
            synchronized (lock) {
                try {
                    Path parent = target.getParent();
                    if (parent != null) Files.createDirectories(parent);
                    Files.writeString(
                            target,
                            запись.форматировать() + System.lineSeparator(),
                            StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                    );
                } catch (IOException e) {
                    throw new UncheckedIOException("Ошибка записи в файл журнала: " + target, e);
                }
            }
        };
    }

    public void трассировка(String шаблон, Object... аргументы) {
        записать(УровеньЛога.ТРАССИРОВКА, null, шаблон, аргументы);
    }

    public void отладка(String шаблон, Object... аргументы) {
        записать(УровеньЛога.ОТЛАДКА, null, шаблон, аргументы);
    }

    public void инфо(String шаблон, Object... аргументы) {
        записать(УровеньЛога.ИНФО, null, шаблон, аргументы);
    }

    public void предупреждение(String шаблон, Object... аргументы) {
        записать(УровеньЛога.ПРЕДУПРЕЖДЕНИЕ, null, шаблон, аргументы);
    }

    public void ошибка(String шаблон, Object... аргументы) {
        записать(УровеньЛога.ОШИБКА, null, шаблон, аргументы);
    }

    public void ошибка(Throwable исключение, String шаблон, Object... аргументы) {
        записать(УровеньЛога.ОШИБКА, исключение, шаблон, аргументы);
    }

    private void записать(УровеньЛога lvl, Throwable err, String template, Object[] args) {
        if (!включён(lvl)) {
            return;
        }
        String text = formatMessage(Objects.requireNonNull(template, "сообщение"), args);
        ЗаписьЛога entry = new ЗаписьЛога(
                System.currentTimeMillis(),
                lvl,
                name,
                Thread.currentThread().getName(),
                text,
                err
        );
        if (handlers.isEmpty()) {
            System.out.println(entry.форматировать());
        } else {
            for (Consumer<ЗаписьЛога> h : handlers) {
                h.accept(entry);
            }
        }
    }

    private static String formatMessage(String template, Object[] args) {
        if (args == null || args.length == 0 || !template.contains("{}")) {
            return template;
        }
        StringBuilder sb = new StringBuilder(template.length() + 16);
        int idx = 0;
        int pos = 0;
        while (pos < template.length()) {
            int brace = template.indexOf("{}", pos);
            if (brace < 0 || idx >= args.length) {
                sb.append(template, pos, template.length());
                break;
            }
            sb.append(template, pos, brace);
            sb.append(args[idx++]);
            pos = brace + 2;
        }
        return sb.toString();
    }
}
