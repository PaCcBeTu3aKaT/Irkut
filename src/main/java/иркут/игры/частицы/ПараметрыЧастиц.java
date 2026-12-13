package иркут.игры.частицы;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.util.Objects;

/**
 * Неизменяемые параметры настройки излучателя частиц.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.частицы")
public final class ПараметрыЧастиц {
    private final int maxParticles;
    private final double spawnRate;
    private final double duration;
    private final boolean looping;
    private final double minLife;
    private final double maxLife;
    private final double minSpeed;
    private final double maxSpeed;
    private final double minAngle;
    private final double maxAngle;
    private final double gravityX;
    private final double gravityY;
    private final double startSize;
    private final double endSize;
    private final Цвет startColor;
    private final Цвет endColor;
    private final ФормаИзлучения shape;
    private final double radius;
    private final double areaWidth;
    private final double areaHeight;

    private ПараметрыЧастиц(
            int maxParticles, double spawnRate, double duration, boolean looping,
            double minLife, double maxLife, double minSpeed, double maxSpeed,
            double minAngle, double maxAngle, double gravityX, double gravityY,
            double startSize, double endSize, Цвет startColor, Цвет endColor,
            ФормаИзлучения shape, double radius, double areaWidth, double areaHeight) {
        if (maxParticles < 1) throw new IllegalArgumentException("макс_частиц >= 1");
        if (!Double.isFinite(spawnRate) || spawnRate < 0) throw new IllegalArgumentException("частота_спавна >= 0");
        if (!Double.isFinite(duration) || duration < 0) throw new IllegalArgumentException("длительность >= 0");
        if (!Double.isFinite(minLife) || !Double.isFinite(maxLife) || minLife <= 0 || maxLife < minLife) {
            throw new IllegalArgumentException("Некорректное время жизни частиц");
        }
        if (!Double.isFinite(minSpeed) || !Double.isFinite(maxSpeed) || maxSpeed < minSpeed) {
            throw new IllegalArgumentException("Некорректный диапазон скоростей");
        }
        if (!Double.isFinite(minAngle) || !Double.isFinite(maxAngle) || maxAngle < minAngle) {
            throw new IllegalArgumentException("Некорректный диапазон углов");
        }
        if (!Double.isFinite(gravityX) || !Double.isFinite(gravityY)) {
            throw new IllegalArgumentException("Неконечная гравитация");
        }
        if (!Double.isFinite(startSize) || !Double.isFinite(endSize) || startSize < 0 || endSize < 0) {
            throw new IllegalArgumentException("Размер частицы не может быть отрицательным");
        }
        if (!Double.isFinite(radius) || radius < 0 || !Double.isFinite(areaWidth) || areaWidth < 0 || !Double.isFinite(areaHeight) || areaHeight < 0) {
            throw new IllegalArgumentException("Некорректные параметры формы излучения");
        }
        this.maxParticles = maxParticles;
        this.spawnRate = spawnRate;
        this.duration = duration;
        this.looping = looping;
        this.minLife = minLife;
        this.maxLife = maxLife;
        this.minSpeed = minSpeed;
        this.maxSpeed = maxSpeed;
        this.minAngle = minAngle;
        this.maxAngle = maxAngle;
        this.gravityX = gravityX;
        this.gravityY = gravityY;
        this.startSize = startSize;
        this.endSize = endSize;
        this.startColor = Objects.requireNonNull(startColor, "цвет_начала");
        this.endColor = Objects.requireNonNull(endColor, "цвет_конца");
        this.shape = Objects.requireNonNull(shape, "форма");
        this.radius = radius;
        this.areaWidth = areaWidth;
        this.areaHeight = areaHeight;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПараметрыЧастиц по_умолчанию() {
        return new ПараметрыЧастиц(
                256, 40.0, 0.0, true,
                0.5, 1.2, 30.0, 90.0,
                0.0, 360.0, 0.0, 0.0,
                6.0, 1.0, Цвета.ЗОЛОТОЙ, Цвета.ПРОЗРАЧНЫЙ,
                ФормаИзлучения.ТОЧКА, 0.0, 0.0, 0.0
        );
    }

    public int макс_частиц() { return maxParticles; }
    public double частота() { return spawnRate; }
    public double длительность() { return duration; }
    public boolean циклический() { return looping; }
    public double время_жизни_мин() { return minLife; }
    public double время_жизни_макс() { return maxLife; }
    public double скорость_мин() { return minSpeed; }
    public double скорость_макс() { return maxSpeed; }
    public double угол_мин() { return minAngle; }
    public double угол_макс() { return maxAngle; }
    public double гравитация_х() { return gravityX; }
    public double гравитация_у() { return gravityY; }
    public double размер_начала() { return startSize; }
    public double размер_конца() { return endSize; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет цвет_начала() { return startColor; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет цвет_конца() { return endColor; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ФормаИзлучения форма() { return shape; }

    public double радиус() { return radius; }
    public double ширина_области() { return areaWidth; }
    public double высота_области() { return areaHeight; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_макс_частиц(int макс) {
        return new ПараметрыЧастиц(макс, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_частотой(double частиц_в_сек) {
        return new ПараметрыЧастиц(maxParticles, частиц_в_сек, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_длительностью(double сек, boolean циклически) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, сек, циклически, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_временем_жизни(double мин, double макс) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, мин, макс, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_скоростью(double мин, double макс) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, мин, макс, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_углом(double мин_градусов, double макс_градусов) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, мин_градусов, макс_градусов, gravityX, gravityY, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_гравитацией(double gx, double gy) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gx, gy, startSize, endSize, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц с_размером(double начало, double конец) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, начало, конец, startColor, endColor, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараметрыЧастиц с_цветом(Цвет начало, Цвет конец) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, начало, конец, shape, radius, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц из_окружности(double радиус) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, ФормаИзлучения.ОКРУЖНОСТЬ, радиус, areaWidth, areaHeight);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц из_прямоугольника(double ширина, double высота) {
        return new ПараметрыЧастиц(maxParticles, spawnRate, duration, looping, minLife, maxLife, minSpeed, maxSpeed, minAngle, maxAngle, gravityX, gravityY, startSize, endSize, startColor, endColor, ФормаИзлучения.ПРЯМОУГОЛЬНИК, radius, ширина, высота);
    }
}
