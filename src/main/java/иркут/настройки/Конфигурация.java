package иркут.настройки;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import иркут.события.ПодпискаСобытий;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Многослойная типизированная конфигурация с приоритетами источников, подписками на изменения и экспортом в JSON.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.настройки")
public final class Конфигурация {
    private final List<ИсточникКонфигурации> sources = new ArrayList<>();
    private final Map<String, Object> overrides = new LinkedHashMap<>();
    private final Map<String, CopyOnWriteArrayList<Consumer<ИзменениеНастройки>>> keyListeners = new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Consumer<ИзменениеНастройки>> globalListeners = new CopyOnWriteArrayList<>();

    public synchronized void добавить_источник(ИсточникКонфигурации источник) {
        Objects.requireNonNull(источник, "источник");
        sources.add(источник);
        sources.sort(Comparator.comparingInt(ИсточникКонфигурации::приоритет));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized List<ИсточникКонфигурации> источники() {
        return List.copyOf(sources);
    }

    private static String checkKey(String key) {
        Objects.requireNonNull(key, "ключ");
        if (key.isBlank()) {
            throw new IllegalArgumentException("Пустой ключ конфигурации");
        }
        return key;
    }

    synchronized Object сырое_значение(String key) {
        checkKey(key);
        if (overrides.containsKey(key)) {
            return overrides.get(key);
        }
        for (int i = sources.size() - 1; i >= 0; i--) {
            Map<String, Object> vals = sources.get(i).значения();
            if (vals.containsKey(key)) {
                return vals.get(key);
            }
        }
        return null;
    }

    public synchronized boolean есть(String ключ) {
        return сырое_значение(ключ) != null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized List<String> ключи() {
        Map<String, Object> merged = mergedFlat();
        return List.copyOf(merged.keySet());
    }

    private Map<String, Object> mergedFlat() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (ИсточникКонфигурации src : sources) {
            out.putAll(src.значения());
        }
        out.putAll(overrides);
        return out;
    }

    public void установить(String ключ, int значение) { setAndNotify(ключ, значение); }
    public void установить(String ключ, long значение) { setAndNotify(ключ, значение); }
    public void установить(String ключ, double значение) {
        if (!Double.isFinite(значение)) {
            throw new IllegalArgumentException("Неконечное значение конфигурации: " + значение);
        }
        setAndNotify(ключ, значение);
    }
    public void установить(String ключ, boolean значение) { setAndNotify(ключ, значение); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить(String ключ, String значение) {
        setAndNotify(ключ, Objects.requireNonNull(значение, "значение"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить_список(String ключ, List<String> значения) {
        Objects.requireNonNull(значения, "значения");
        setAndNotify(ключ, List.copyOf(значения));
    }

    public void сбросить(String ключ) {
        checkKey(ключ);
        Object oldVal;
        Object newVal;
        List<Consumer<ИзменениеНастройки>> targets;
        synchronized (this) {
            if (!overrides.containsKey(ключ)) {
                return;
            }
            oldVal = overrides.remove(ключ);
            newVal = сырое_значение(ключ);
            targets = collectListeners(ключ);
        }
        notifyListeners(targets, new ИзменениеНастройки(ключ, oldVal, newVal));
    }

    private void setAndNotify(String key, Object value) {
        checkKey(key);
        Object oldVal;
        List<Consumer<ИзменениеНастройки>> targets;
        synchronized (this) {
            oldVal = сырое_значение(key);
            overrides.put(key, value);
            if (Objects.equals(oldVal, value)) {
                return;
            }
            targets = collectListeners(key);
        }
        notifyListeners(targets, new ИзменениеНастройки(key, oldVal, value));
    }

    private List<Consumer<ИзменениеНастройки>> collectListeners(String key) {
        List<Consumer<ИзменениеНастройки>> result = new ArrayList<>();
        CopyOnWriteArrayList<Consumer<ИзменениеНастройки>> specific = keyListeners.get(key);
        if (specific != null) {
            result.addAll(specific);
        }
        result.addAll(globalListeners);
        return result;
    }

    private static void notifyListeners(List<Consumer<ИзменениеНастройки>> targets, ИзменениеНастройки ev) {
        for (Consumer<ИзменениеНастройки> c : targets) {
            c.accept(ev);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized ПодпискаСобытий при_изменении(String ключ, Consumer<ИзменениеНастройки> обработчик) {
        checkKey(ключ);
        Objects.requireNonNull(обработчик, "обработчик");
        CopyOnWriteArrayList<Consumer<ИзменениеНастройки>> list =
                keyListeners.computeIfAbsent(ключ, k -> new CopyOnWriteArrayList<>());
        list.add(обработчик);
        return new ПодпискаСобытий(() -> list.remove(обработчик));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПодпискаСобытий при_любом_изменении(Consumer<ИзменениеНастройки> обработчик) {
        Objects.requireNonNull(обработчик, "обработчик");
        globalListeners.add(обработчик);
        return new ПодпискаСобытий(() -> globalListeners.remove(обработчик));
    }

    public int целое32(String ключ, int по_умолчанию) {
        Object v = сырое_значение(ключ);
        return v instanceof Number n ? n.intValue() : по_умолчанию;
    }

    public long целое64(String ключ, long по_умолчанию) {
        Object v = сырое_значение(ключ);
        return v instanceof Number n ? n.longValue() : по_умолчанию;
    }

    public double дробное64(String ключ, double по_умолчанию) {
        Object v = сырое_значение(ключ);
        return v instanceof Number n ? n.doubleValue() : по_умолчанию;
    }

    public boolean логическое(String ключ, boolean по_умолчанию) {
        Object v = сырое_значение(ключ);
        if (v instanceof Boolean b) return b;
        if (v instanceof String s) {
            if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("истина")) return true;
            if (s.equalsIgnoreCase("false") || s.equalsIgnoreCase("ложь")) return false;
        }
        return по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String ключ, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        Object v = сырое_значение(ключ);
        return v != null ? String.valueOf(v) : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<String> список_строк(String ключ) {
        Object v = сырое_значение(ключ);
        if (v instanceof List<?> list) {
            List<String> out = new ArrayList<>(list.size());
            for (Object item : list) {
                out.add(String.valueOf(item));
            }
            return List.copyOf(out);
        }
        return List.of();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized УзелДанных в_узел() {
        УзелДанных root = УзелДанных.объект();
        for (Map.Entry<String, Object> e : mergedFlat().entrySet()) {
            putNested(root, e.getKey(), toDataNode(e.getValue()));
        }
        return root;
    }

    private static void putNested(УзелДанных root, String dotKey, УзелДанных value) {
        String[] parts = dotKey.split("\\.");
        УзелДанных cur = root;
        for (int i = 0; i < parts.length - 1; i++) {
            String part = parts[i];
            УзелДанных next = cur.найти(part);
            if (next == null || !next.объект_ли()) {
                next = УзелДанных.объект();
                cur.установить(part, next);
            }
            cur = next;
        }
        cur.установить(parts[parts.length - 1], value);
    }

    private static УзелДанных toDataNode(Object val) {
        if (val == null) return УзелДанных.пусто();
        if (val instanceof Boolean b) return УзелДанных.из(b);
        if (val instanceof Integer || val instanceof Long) return УзелДанных.из(((Number) val).longValue());
        if (val instanceof Number n) return УзелДанных.из(n.doubleValue());
        if (val instanceof List<?> list) {
            УзелДанных arr = УзелДанных.массив();
            for (Object item : list) {
                arr.добавить(toDataNode(item));
            }
            return arr;
        }
        return УзелДанных.из(String.valueOf(val));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String в_json(boolean красиво) {
        УзелДанных node = в_узел();
        return красиво ? ФорматJson.записать_красиво(node) : ФорматJson.записать(node);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void сохранить_json(Path путь, boolean красиво) throws IOException {
        ФорматJson.сохранить(в_узел(), путь, красиво);
    }
}
