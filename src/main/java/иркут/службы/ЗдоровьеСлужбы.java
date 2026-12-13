package иркут.службы;

import иркут.рантайм.IrkutMetadata;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Снимок состояния работоспособности (health-check) службы приложения. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public final class ЗдоровьеСлужбы {
    private final boolean исправна;
    private final String статус;
    private final String сообщение;
    private final long времяПроверкиМс;
    private final Map<String, String> детали;

    private ЗдоровьеСлужбы(boolean исправна, String статус, String сообщение, long времяПроверкиМс, Map<String, String> детали) {
        this.исправна = исправна;
        this.статус = статус == null || статус.isBlank() ? (исправна ? "НОРМА" : "СБОЙ") : статус;
        this.сообщение = сообщение == null ? "" : сообщение;
        this.времяПроверкиМс = времяПроверкиМс;
        this.детали = детали == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(детали));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ЗдоровьеСлужбы исправна(String сообщение) {
        return new ЗдоровьеСлужбы(true, "НОРМА", сообщение, System.currentTimeMillis(), Map.of());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ЗдоровьеСлужбы предупреждение(String сообщение) {
        return new ЗдоровьеСлужбы(true, "ПРЕДУПРЕЖДЕНИЕ", сообщение, System.currentTimeMillis(), Map.of());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ЗдоровьеСлужбы сбой(String сообщение) {
        return new ЗдоровьеСлужбы(false, "СБОЙ", сообщение, System.currentTimeMillis(), Map.of());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЗдоровьеСлужбы с_деталью(String ключ, String значение) {
        if (ключ == null || ключ.isBlank()) throw new IllegalArgumentException("Ключ детали не может быть пустым");
        var next = new LinkedHashMap<>(детали);
        next.put(ключ, Objects.requireNonNull(значение, "значение"));
        return new ЗдоровьеСлужбы(исправна, статус, сообщение, времяПроверкиМс, next);
    }

    public boolean исправна() { return исправна; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String статус() { return статус; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String сообщение() { return сообщение; }

    public long время_проверки_мс() { return времяПроверкиМс; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> детали() { return детали; }
}
