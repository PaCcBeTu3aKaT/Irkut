package иркут.игры.частицы;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;

/**
 * Состояние отдельной частицы из предвыделенного пула {@link СистемаЧастиц}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.частицы")
public final class Частица {
    double x;
    double y;
    double vx;
    double vy;
    double life;
    double maxLife;
    double startSize;
    double endSize;
    Цвет startColor;
    Цвет endColor;

    Частица() {}

    public double координата_х() { return x; }
    public double координата_у() { return y; }
    public double скорость_х() { return vx; }
    public double скорость_у() { return vy; }
    public double возраст() { return life; }
    public double время_жизни() { return maxLife; }

    public double доля_жизни() {
        return maxLife <= 0.0 ? 1.0 : Math.max(0.0, Math.min(1.0, life / maxLife));
    }

    public double текущий_размер() {
        double t = доля_жизни();
        return startSize + (endSize - startSize) * t;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет текущий_цвет() {
        return startColor.смешать(endColor, доля_жизни());
    }
}
