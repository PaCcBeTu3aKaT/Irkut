package иркут.анимация.скелетная;

import иркут.анимация.ВидПлавности;
import иркут.анимация.Плавность;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Клип ключевой анимации для набора костей скелета. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.анимация.скелетная")
public final class КлипСкелета {
    private record Keyframe(double время, ПозаКости поза, ВидПлавности плавность) {}

    private final String имя;
    private final double длительность;
    private final boolean зациклен;
    private final Map<String, List<Keyframe>> дорожки = new LinkedHashMap<>();

    private КлипСкелета(String имя, double длительность, boolean зациклен) {
        if (имя == null || имя.isBlank()) throw new IllegalArgumentException("Имя клипа не может быть пустым");
        if (!Double.isFinite(длительность) || длительность <= 0.0) {
            throw new IllegalArgumentException("Длительность клипа должна быть > 0");
        }
        this.имя = имя;
        this.длительность = длительность;
        this.зациклен = зациклен;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КлипСкелета создать(String имя, double длительностьСекунды, boolean зациклен) {
        return new КлипСкелета(имя, длительностьСекунды, зациклен);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return имя; }

    public double длительность() { return длительность; }
    public boolean зациклен() { return зациклен; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КлипСкелета добавить_ключ(String кость, double время, ПозаКости поза) {
        return добавить_плавный_ключ(кость, время, поза, ВидПлавности.ЛИНЕЙНАЯ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КлипСкелета добавить_поворот(String кость, double время, double уголГрадусы) {
        return добавить_плавный_ключ(кость, время, ПозаКости.поворот(уголГрадусы), ВидПлавности.ЛИНЕЙНАЯ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КлипСкелета добавить_плавный_ключ(String кость, double время, ПозаКости поза, ВидПлавности плавность) {
        if (кость == null || кость.isBlank()) throw new IllegalArgumentException("Имя кости не может быть пустым");
        if (!Double.isFinite(время) || время < 0.0 || время > длительность) {
            throw new IllegalArgumentException("Время ключа должно быть в [0, длительность]");
        }
        Objects.requireNonNull(поза, "поза");
        Objects.requireNonNull(плавность, "плавность");
        List<Keyframe> track = дорожки.computeIfAbsent(кость, k -> new ArrayList<>());
        track.removeIf(kf -> Math.abs(kf.время - время) < 1e-12);
        track.add(new Keyframe(время, поза, плавность));
        track.sort(Comparator.comparingDouble(Keyframe::время));
        return this;
    }

    public double нормализовать_время(double время) {
        if (!Double.isFinite(время)) throw new IllegalArgumentException("Время должно быть конечным");
        if (зациклен) {
            double mod = время % длительность;
            return mod < 0.0 ? mod + длительность : mod;
        }
        return Math.max(0.0, Math.min(длительность, время));
    }

    /** Вычисляет интерполированные позы всех анимированных костей на заданный момент времени. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, ПозаКости> вычислить(double время) {
        double t = нормализовать_время(время);
        Map<String, ПозаКости> result = new LinkedHashMap<>(дорожки.size());
        for (var e : дорожки.entrySet()) {
            result.put(e.getKey(), sampleTrack(e.getValue(), t));
        }
        return Map.copyOf(result);
    }

    private static ПозаКости sampleTrack(List<Keyframe> list, double t) {
        if (list.isEmpty()) return ПозаКости.покой();
        if (list.size() == 1 || t <= list.get(0).время) return list.get(0).поза;
        Keyframe last = list.get(list.size() - 1);
        if (t >= last.время) return last.поза;
        for (int i = 0; i < list.size() - 1; i++) {
            Keyframe a = list.get(i), b = list.get(i + 1);
            if (t >= a.время && t <= b.время) {
                double span = b.время - a.время;
                double raw = span <= 1e-12 ? 1.0 : Math.max(0.0, Math.min(1.0, (t - a.время) / span));
                double eased = Плавность.применить(a.плавность, raw);
                return ПозаКости.интерполировать(a.поза, b.поза, eased);
            }
        }
        return last.поза;
    }
}
