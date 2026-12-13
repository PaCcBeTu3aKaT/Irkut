package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Неизменяемый результат разбора аргументов командной строки для выбранной команды.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class РезультатКоманды {
    private final КомандаТерминала command;
    private final List<String> commandPath;
    private final Set<String> flags;
    private final Map<String, String> values;
    private final List<String> positionals;
    private final boolean helpRequested;

    РезультатКоманды(
            КомандаТерминала command,
            List<String> commandPath,
            Set<String> flags,
            Map<String, String> values,
            List<String> positionals,
            boolean helpRequested) {
        this.command = command;
        this.commandPath = List.copyOf(commandPath);
        this.flags = Set.copyOf(flags);
        this.values = Map.copyOf(values);
        this.positionals = List.copyOf(positionals);
        this.helpRequested = helpRequested;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public КомандаТерминала команда() { return command; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> путь_команд() { return commandPath; }

    public boolean запрошена_справка() { return helpRequested; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть_флаг(String имя) {
        return flags.contains(Objects.requireNonNull(имя, "имя"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть_значение(String имя) {
        return values.containsKey(Objects.requireNonNull(имя, "имя"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String имя) {
        return строка(имя, "");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String имя, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return values.getOrDefault(Objects.requireNonNull(имя, "имя"), по_умолчанию);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public long целое(String имя, long по_умолчанию) {
        String raw = values.get(Objects.requireNonNull(имя, "имя"));
        if (raw == null || raw.isEmpty()) return по_умолчанию;
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Параметр '--" + имя + "' ожидает целое число: " + raw);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public double дробное(String имя, double по_умолчанию) {
        String raw = values.get(Objects.requireNonNull(имя, "имя"));
        if (raw == null || raw.isEmpty()) return по_умолчанию;
        try {
            double v = Double.parseDouble(raw);
            if (!Double.isFinite(v)) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Параметр '--" + имя + "' ожидает число: " + raw);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> позиционные() { return positionals; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String позиционный(int индекс, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return индекс >= 0 && индекс < positionals.size() ? positionals.get(индекс) : по_умолчанию;
    }
}
