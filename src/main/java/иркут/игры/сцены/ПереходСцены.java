package иркут.игры.сцены;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import java.util.Objects;

/**
 * Параметры визуального перехода между сценами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сцены")
public final class ПереходСцены {
    private final ВидПерехода kind;
    private final double duration;
    private final Цвет color;

    private ПереходСцены(ВидПерехода kind, double duration, Цвет color) {
        this.kind = Objects.requireNonNull(kind, "вид");
        if (!Double.isFinite(duration) || duration < 0.0) {
            throw new IllegalArgumentException("Длительность перехода не может быть отрицательной: " + duration);
        }
        this.duration = duration;
        this.color = Objects.requireNonNull(color, "цвет");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПереходСцены мгновенный() {
        return new ПереходСцены(ВидПерехода.МГНОВЕННЫЙ, 0.0, Цвет.из_rgb(0, 0, 0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПереходСцены затемнение(double длительность) {
        return затемнение(длительность, Цвет.из_rgb(0, 0, 0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПереходСцены затемнение(double длительность, Цвет цвет) {
        if (длительность <= 0.0) {
            return мгновенный();
        }
        return new ПереходСцены(ВидПерехода.ЗАТЕМНЕНИЕ, длительность, цвет);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПереходСцены сдвиг(ВидПерехода вид, double длительность) {
        Objects.requireNonNull(вид, "вид");
        if (вид == ВидПерехода.МГНОВЕННЫЙ || вид == ВидПерехода.ЗАТЕМНЕНИЕ) {
            throw new IllegalArgumentException("Ожидается направление сдвига: " + вид);
        }
        if (длительность <= 0.0) {
            return мгновенный();
        }
        return new ПереходСцены(вид, длительность, Цвет.из_rgb(0, 0, 0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВидПерехода вид() { return kind; }

    public double длительность() { return duration; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет цвет() { return color; }

    public double прогресс(double время) {
        if (duration <= 0.0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, время / duration));
    }
}
