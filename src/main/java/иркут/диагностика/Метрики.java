package иркут.диагностика;

import иркут.рантайм.IrkutMetadata;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

/**
 * Потокобезопасный реестр счётчиков, измерителей (gauges) и таймингов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.диагностика")
public final class Метрики {
    private static final class СводкаТайминга {
        long count;
        double sum;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        synchronized void record(double val) {
            count++;
            sum += val;
            if (val < min) min = val;
            if (val > max) max = val;
        }

        synchronized Map<String, Double> snapshot() {
            Map<String, Double> m = new LinkedHashMap<>();
            m.put("количество", (double) count);
            m.put("сумма", sum);
            m.put("среднее", count == 0 ? 0.0 : sum / count);
            m.put("минимум", count == 0 ? 0.0 : min);
            m.put("максимум", count == 0 ? 0.0 : max);
            return Map.copyOf(m);
        }
    }

    private final Map<String, LongAdder> counters = new ConcurrentHashMap<>();
    private final Map<String, Double> gauges = new ConcurrentHashMap<>();
    private final Map<String, СводкаТайминга> timings = new ConcurrentHashMap<>();

    private static String checkName(String name) {
        Objects.requireNonNull(name, "имя");
        if (name.isBlank()) throw new IllegalArgumentException("Пустое имя метрики");
        return name;
    }

    public void увеличить(String имя) {
        увеличить(имя, 1L);
    }

    public void увеличить(String имя, long дельта) {
        counters.computeIfAbsent(checkName(имя), k -> new LongAdder()).add(дельта);
    }

    public long счётчик(String имя) {
        LongAdder adder = counters.get(checkName(имя));
        return adder == null ? 0L : adder.sum();
    }

    public void установить(String имя, double значение) {
        if (!Double.isFinite(значение)) {
            throw new IllegalArgumentException("Неконечное значение метрики: " + значение);
        }
        gauges.put(checkName(имя), значение);
    }

    public double датчик(String имя) {
        return gauges.getOrDefault(checkName(имя), 0.0);
    }

    public void записать_время_мс(String имя, double миллисекунды) {
        if (!Double.isFinite(миллисекунды) || миллисекунды < 0.0) {
            throw new IllegalArgumentException("Некорректное время для метрики: " + миллисекунды);
        }
        timings.computeIfAbsent(checkName(имя), k -> new СводкаТайминга()).record(миллисекунды);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Map<String, Double> тайминг(String имя) {
        СводкаТайминга t = timings.get(checkName(имя));
        return t == null ? Map.of() : t.snapshot();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, Long> все_счётчики() {
        Map<String, Long> out = new LinkedHashMap<>();
        counters.forEach((k, v) -> out.put(k, v.sum()));
        return Map.copyOf(out);
    }

    public void сбросить() {
        counters.clear();
        gauges.clear();
        timings.clear();
    }
}
