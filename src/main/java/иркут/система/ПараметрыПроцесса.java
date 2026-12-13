package иркут.система;

import иркут.рантайм.IrkutMetadata;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Настройка запуска внешнего системного процесса.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.система")
public final class ПараметрыПроцесса {
    private final List<String> command;
    private Path workingDir;
    private final Map<String, String> env = new LinkedHashMap<>();
    private String stdinText;
    private long timeoutMillis = 30_000L;

    public ПараметрыПроцесса(List<String> команда) {
        Objects.requireNonNull(команда, "команда");
        if (команда.isEmpty()) {
            throw new IllegalArgumentException("Команда запуска пуста");
        }
        List<String> copy = new ArrayList<>(команда.size());
        for (String arg : команда) {
            copy.add(Objects.requireNonNull(arg, "аргумент"));
        }
        this.command = List.copyOf(copy);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПараметрыПроцесса команда(String... части) {
        Objects.requireNonNull(части, "части");
        return new ПараметрыПроцесса(List.of(части));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> команда() { return command; }

    public Path рабочий_каталог() { return workingDir; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараметрыПроцесса рабочий_каталог(Path каталог) {
        this.workingDir = Objects.requireNonNull(каталог, "каталог");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> переменные() { return Map.copyOf(env); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараметрыПроцесса переменная(String имя, String значение) {
        env.put(Objects.requireNonNull(имя, "имя"), Objects.requireNonNull(значение, "значение"));
        return this;
    }

    public String ввод() { return stdinText; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараметрыПроцесса ввод(String текст) {
        this.stdinText = Objects.requireNonNull(текст, "текст");
        return this;
    }

    public long таймаут_мс() { return timeoutMillis; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыПроцесса таймаут(long миллисекунд) {
        if (миллисекунд < 1) {
            throw new IllegalArgumentException("Таймаут процесса должен быть >= 1 мс: " + миллисекунд);
        }
        this.timeoutMillis = миллисекунд;
        return this;
    }
}
