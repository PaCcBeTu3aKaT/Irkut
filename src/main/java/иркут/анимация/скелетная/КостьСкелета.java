package иркут.анимация.скелетная;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/** Неизменяемое описание кости в иерархии скелета (связь с родителем, базовые координаты и длина). */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.анимация.скелетная")
public final class КостьСкелета {
    private final String имя;
    private final String родитель;
    private final double базовоеX;
    private final double базовоеY;
    private final double базовыйУгол;
    private final double масштабX;
    private final double масштабY;
    private final double длина;

    private КостьСкелета(
            String имя,
            String родитель,
            double базовоеX,
            double базовоеY,
            double базовыйУгол,
            double масштабX,
            double масштабY,
            double длина) {
        if (имя == null || имя.isBlank()) throw new IllegalArgumentException("Имя кости не может быть пустым");
        this.имя = имя;
        this.родитель = родитель == null ? "" : родитель;
        if (this.имя.equals(this.родитель)) throw new IllegalArgumentException("Кость не может быть родителем самой себя");
        this.базовоеX = finite(базовоеX, "базовое X");
        this.базовоеY = finite(базовоеY, "базовое Y");
        this.базовыйУгол = finite(базовыйУгол, "базовый угол");
        this.масштабX = finite(масштабX, "масштаб X");
        this.масштабY = finite(масштабY, "масштаб Y");
        if (!Double.isFinite(длина) || длина < 0.0) throw new IllegalArgumentException("Длина кости должна быть >= 0");
        this.длина = длина == 0.0 ? 0.0 : длина;
    }

    private static double finite(double v, String field) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException("Неконечное значение: " + field);
        return v == 0.0 ? 0.0 : v;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КостьСкелета корневая(String имя, double x, double y, double уголГрадусы, double длина) {
        return new КостьСкелета(имя, "", x, y, уголГрадусы, 1.0, 1.0, длина);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КостьСкелета дочерняя(String имя, String родитель, double x, double y, double уголГрадусы, double длина) {
        if (родитель == null || родитель.isBlank()) {
            throw new IllegalArgumentException("Имя родителя дочерней кости не может быть пустым");
        }
        return new КостьСкелета(имя, родитель, x, y, уголГрадусы, 1.0, 1.0, длина);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public КостьСкелета с_масштабом(double новыйМасштабX, double новыйМасштабY) {
        return new КостьСкелета(имя, родитель, базовоеX, базовоеY, базовыйУгол, новыйМасштабX, новыйМасштабY, длина);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return имя; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String родитель() { return родитель; }

    public boolean есть_родитель() { return !родитель.isEmpty(); }
    public double базовая_горизонталь() { return базовоеX; }
    public double базовая_вертикаль() { return базовоеY; }
    public double базовый_угол() { return базовыйУгол; }
    public double горизонтальный_масштаб() { return масштабX; }
    public double вертикальный_масштаб() { return масштабY; }
    public double длина() { return длина; }
}
