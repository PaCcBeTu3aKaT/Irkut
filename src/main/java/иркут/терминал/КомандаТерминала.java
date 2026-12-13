package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Описание CLI-команды, её параметров, подкоманд, обработчика и генерации справки.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class КомандаТерминала {
    private final String name;
    private final String description;
    private final List<ПараметрКоманды> params = new ArrayList<>();
    private final Map<String, ПараметрКоманды> byLong = new LinkedHashMap<>();
    private final Map<String, ПараметрКоманды> byShort = new LinkedHashMap<>();
    private final Map<String, КомандаТерминала> subcommands = new LinkedHashMap<>();
    private Consumer<РезультатКоманды> action;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public КомандаТерминала(String имя, String описание) {
        this.name = Objects.requireNonNull(имя, "имя").trim();
        if (this.name.isEmpty()) throw new IllegalArgumentException("Имя команды не может быть пустым");
        this.description = Objects.requireNonNull(описание, "описание");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КомандаТерминала создать(String имя, String описание) {
        return new КомандаТерминала(имя, описание);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String описание() { return description; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КомандаТерминала параметр(ПараметрКоманды параметр) {
        Objects.requireNonNull(параметр, "параметр");
        if (byLong.containsKey(параметр.длинное_имя())) {
            throw new IllegalArgumentException("Дублирующийся параметр --" + параметр.длинное_имя());
        }
        if (!параметр.короткое_имя().isEmpty() && byShort.containsKey(параметр.короткое_имя())) {
            throw new IllegalArgumentException("Дублирующийся короткий флаг -" + параметр.короткое_имя());
        }
        params.add(параметр);
        byLong.put(параметр.длинное_имя(), параметр);
        if (!параметр.короткое_имя().isEmpty()) {
            byShort.put(параметр.короткое_имя(), параметр);
        }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КомандаТерминала флаг(String короткое_имя, String длинное_имя, String описание) {
        return параметр(ПараметрКоманды.флаг(короткое_имя, длинное_имя, описание));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КомандаТерминала опция(String короткое_имя, String длинное_имя, String описание, boolean обязательный, String по_умолчанию) {
        return параметр(ПараметрКоманды.опция(короткое_имя, длинное_имя, описание)
                .обязательный(обязательный)
                .по_умолчанию(по_умолчанию));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КомандаТерминала подкоманда(КомандаТерминала подкоманда) {
        Objects.requireNonNull(подкоманда, "подкоманда");
        subcommands.put(подкоманда.имя(), подкоманда);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КомандаТерминала действие(Consumer<РезультатКоманды> обработчик) {
        this.action = Objects.requireNonNull(обработчик, "обработчик");
        return this;
    }

    Consumer<РезультатКоманды> обработчик() { return action; }
    ПараметрКоманды найти_длинный(String name) { return byLong.get(name); }
    ПараметрКоманды найти_короткий(String s) { return byShort.get(s); }
    КомандаТерминала найти_подкоманду(String name) { return subcommands.get(name); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ПараметрКоманды> параметры() { return List.copyOf(params); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<КомандаТерминала> подкоманды() { return List.copyOf(subcommands.values()); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String справка() {
        StringBuilder sb = new StringBuilder();
        sb.append(name);
        if (!description.isEmpty()) sb.append(" — ").append(description);
        sb.append('\n');
        if (!subcommands.isEmpty()) {
            sb.append("\nПодкоманды:\n");
            for (КомандаТерминала sub : subcommands.values()) {
                sb.append("  ").append(sub.имя());
                if (!sub.описание().isEmpty()) sb.append(" — ").append(sub.описание());
                sb.append('\n');
            }
        }
        sb.append("\nПараметры:\n");
        for (ПараметрКоманды p : params) {
            sb.append("  ");
            if (!p.короткое_имя().isEmpty()) sb.append('-').append(p.короткое_имя()).append(", ");
            sb.append("--").append(p.длинное_имя());
            if (!p.это_флаг()) sb.append(" <значение>");
            if (!p.описание().isEmpty()) sb.append("  ").append(p.описание());
            if (p.обязательный()) sb.append(" [обязательный]");
            else if (!p.по_умолчанию().isEmpty()) sb.append(" [по умолчанию: ").append(p.по_умолчанию()).append(']');
            sb.append('\n');
        }
        sb.append("  -h, --помощь  Показать эту справку\n");
        return sb.toString();
    }
}
