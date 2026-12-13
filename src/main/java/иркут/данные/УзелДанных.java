package иркут.данные;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Универсальный узел дерева структурированных данных (JSON и конфигурации).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public final class УзелДанных {
    private static final УзелДанных NULL_NODE = new УзелДанных(ТипДанных.ПУСТО, null, null, null);

    private final ТипДанных type;
    private final Object scalar;
    private final List<УзелДанных> array;
    private final Map<String, УзелДанных> object;

    private УзелДанных(ТипДанных type, Object scalar, List<УзелДанных> array, Map<String, УзелДанных> object) {
        this.type = type;
        this.scalar = scalar;
        this.array = array;
        this.object = object;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных пусто() { return NULL_NODE; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных из(boolean значение) {
        return new УзелДанных(ТипДанных.ЛОГИЧЕСКОЕ, значение, null, null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных из(long значение) {
        return new УзелДанных(ТипДанных.ЦЕЛОЕ, значение, null, null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных из(double значение) {
        if (!Double.isFinite(значение)) {
            throw new IllegalArgumentException("Неконечное дробное число недопустимо: " + значение);
        }
        return new УзелДанных(ТипДанных.ДРОБНОЕ, значение, null, null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных из(String значение) {
        return значение == null ? NULL_NODE : new УзелДанных(ТипДанных.СТРОКА, значение, null, null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных массив() {
        return new УзелДанных(ТипДанных.МАССИВ, null, new ArrayList<>(), null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static УзелДанных объект() {
        return new УзелДанных(ТипДанных.ОБЪЕКТ, null, null, new LinkedHashMap<>());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТипДанных тип() { return type; }

    public boolean пусто_ли() { return type == ТипДанных.ПУСТО; }
    public boolean логическое_ли() { return type == ТипДанных.ЛОГИЧЕСКОЕ; }
    public boolean целое_ли() { return type == ТипДанных.ЦЕЛОЕ; }
    public boolean число_ли() { return type == ТипДанных.ЦЕЛОЕ || type == ТипДанных.ДРОБНОЕ; }
    public boolean строка_ли() { return type == ТипДанных.СТРОКА; }
    public boolean массив_ли() { return type == ТипДанных.МАССИВ; }
    public boolean объект_ли() { return type == ТипДанных.ОБЪЕКТ; }

    public boolean логическое() {
        if (type != ТипДанных.ЛОГИЧЕСКОЕ) {
            throw new IllegalStateException("Ожидалось логическое значение, а не " + type);
        }
        return (Boolean) scalar;
    }

    public boolean логическое(boolean по_умолчанию) {
        return type == ТипДанных.ЛОГИЧЕСКОЕ ? (Boolean) scalar : по_умолчанию;
    }

    public long целое() {
        if (type == ТипДанных.ЦЕЛОЕ) return (Long) scalar;
        if (type == ТипДанных.ДРОБНОЕ) return ((Double) scalar).longValue();
        throw new IllegalStateException("Ожидалось число, а не " + type);
    }

    public long целое(long по_умолчанию) {
        return число_ли() ? целое() : по_умолчанию;
    }

    public double дробное() {
        if (type == ТипДанных.ДРОБНОЕ) return (Double) scalar;
        if (type == ТипДанных.ЦЕЛОЕ) return ((Long) scalar).doubleValue();
        throw new IllegalStateException("Ожидалось число, а не " + type);
    }

    public double дробное(double по_умолчанию) {
        return число_ли() ? дробное() : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String строка() {
        if (type != ТипДанных.СТРОКА) {
            throw new IllegalStateException("Ожидалась строка, а не " + type);
        }
        return (String) scalar;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return type == ТипДанных.СТРОКА ? (String) scalar : по_умолчанию;
    }

    public int размер() {
        return switch (type) {
            case МАССИВ -> array.size();
            case ОБЪЕКТ -> object.size();
            default -> 0;
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных элемент(int индекс) {
        if (type != ТипДанных.МАССИВ) {
            throw new IllegalStateException("Узел не является массивом: " + type);
        }
        return array.get(Objects.checkIndex(индекс, array.size()));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<УзелДанных> элементы() {
        if (type != ТипДанных.МАССИВ) {
            throw new IllegalStateException("Узел не является массивом: " + type);
        }
        return List.copyOf(array);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> ключи() {
        if (type != ТипДанных.ОБЪЕКТ) {
            throw new IllegalStateException("Узел не является объектом: " + type);
        }
        return List.copyOf(object.keySet());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть(String ключ) {
        Objects.requireNonNull(ключ, "ключ");
        return type == ТипДанных.ОБЪЕКТ && object.containsKey(ключ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public УзелДанных найти(String ключ) {
        Objects.requireNonNull(ключ, "ключ");
        return type == ТипДанных.ОБЪЕКТ ? object.get(ключ) : null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных поле(String ключ) {
        УзелДанных node = найти(ключ);
        if (node == null) {
            throw new NoSuchElementException("Поле не найдено: " + ключ);
        }
        return node;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public УзелДанных путь(String путь) {
        Objects.requireNonNull(путь, "путь");
        if (путь.isEmpty()) {
            return this;
        }
        String[] parts = путь.split("\\.");
        УзелДанных cur = this;
        for (String part : parts) {
            if (cur == null) {
                return null;
            }
            if (cur.объект_ли()) {
                cur = cur.найти(part);
            } else if (cur.массив_ли()) {
                try {
                    int idx = Integer.parseInt(part);
                    cur = (idx >= 0 && idx < cur.array.size()) ? cur.array.get(idx) : null;
                } catch (NumberFormatException nfe) {
                    return null;
                }
            } else {
                return null;
            }
        }
        return cur;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных добавить(УзелДанных значение) {
        if (type != ТипДанных.МАССИВ) {
            throw new IllegalStateException("Узел не является массивом: " + type);
        }
        array.add(Objects.requireNonNull(значение, "значение"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных добавить(String значение) { return добавить(из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных добавить(long значение) { return добавить(из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных добавить(double значение) { return добавить(из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных добавить(boolean значение) { return добавить(из(значение)); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных установить(String ключ, УзелДанных значение) {
        if (type != ТипДанных.ОБЪЕКТ) {
            throw new IllegalStateException("Узел не является объектом: " + type);
        }
        Objects.requireNonNull(ключ, "ключ");
        Objects.requireNonNull(значение, "значение");
        object.put(ключ, значение);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных установить(String ключ, String значение) { return установить(ключ, из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных установить(String ключ, long значение) { return установить(ключ, из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных установить(String ключ, double значение) { return установить(ключ, из(значение)); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public УзелДанных установить(String ключ, boolean значение) { return установить(ключ, из(значение)); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean удалить(String ключ) {
        if (type != ТипДанных.ОБЪЕКТ) {
            return false;
        }
        return object.remove(Objects.requireNonNull(ключ, "ключ")) != null;
    }

    Map<String, УзелДанных> rawObject() { return object; }
    List<УзелДанных> rawArray() { return array; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof УзелДанных other) || type != other.type) return false;
        return switch (type) {
            case ПУСТО -> true;
            case ЛОГИЧЕСКОЕ, ЦЕЛОЕ, СТРОКА -> Objects.equals(scalar, other.scalar);
            case ДРОБНОЕ -> Double.compare((Double) scalar, (Double) other.scalar) == 0;
            case МАССИВ -> Objects.equals(array, other.array);
            case ОБЪЕКТ -> Objects.equals(object, other.object);
        };
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, scalar, array, object);
    }

    @Override
    public String toString() {
        return ФорматJson.записать(this);
    }
}
