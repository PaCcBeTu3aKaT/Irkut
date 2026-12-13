package иркут.игры.частицы;

import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.Random;

/**
 * Система двумерных частиц с предвыделенным пулом без лишних аллокаций при симуляции.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.частицы")
public final class СистемаЧастиц {
    private final ПараметрыЧастиц params;
    private final Частица[] pool;
    private final Random random;
    private int activeCount;
    private double emitterX;
    private double emitterY;
    private boolean running = true;
    private double emitterElapsed;
    private double spawnAccumulator;

    public СистемаЧастиц(ПараметрыЧастиц параметры) {
        this(параметры, 0x5041525449434C45L);
    }

    public СистемаЧастиц(ПараметрыЧастиц параметры, long зерно) {
        this.params = Objects.requireNonNull(параметры, "параметры");
        this.pool = new Частица[параметры.макс_частиц()];
        for (int i = 0; i < pool.length; i++) {
            pool[i] = new Частица();
        }
        this.random = new Random(зерно);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЧастиц параметры() { return params; }

    public int активных() { return activeCount; }
    public boolean работает() { return running; }
    public boolean завершена() { return !running && activeCount == 0; }

    public void положение(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Неконечные координаты излучателя");
        }
        this.emitterX = x;
        this.emitterY = y;
    }

    public double координата_х() { return emitterX; }
    public double координата_у() { return emitterY; }

    public void запустить() {
        running = true;
        emitterElapsed = 0.0;
    }

    public void остановить() {
        running = false;
    }

    public void очистить() {
        activeCount = 0;
        spawnAccumulator = 0.0;
        emitterElapsed = 0.0;
    }

    public int выпустить(int количество) {
        if (количество < 0) {
            throw new IllegalArgumentException("Количество частиц не может быть отрицательным: " + количество);
        }
        int spawned = 0;
        for (int i = 0; i < количество && activeCount < pool.length; i++) {
            initParticle(pool[activeCount++]);
            spawned++;
        }
        return spawned;
    }

    private void initParticle(Частица p) {
        double ox = 0.0;
        double oy = 0.0;
        switch (params.форма()) {
            case ТОЧКА -> {}
            case ОКРУЖНОСТЬ -> {
                double theta = random.nextDouble() * Math.PI * 2.0;
                double r = Math.sqrt(random.nextDouble()) * params.радиус();
                ox = Math.cos(theta) * r;
                oy = Math.sin(theta) * r;
            }
            case ПРЯМОУГОЛЬНИК -> {
                ox = (random.nextDouble() - 0.5) * params.ширина_области();
                oy = (random.nextDouble() - 0.5) * params.высота_области();
            }
        }
        double angleDeg = lerp(params.угол_мин(), params.угол_макс(), random.nextDouble());
        double angleRad = Math.toRadians(angleDeg);
        double speed = lerp(params.скорость_мин(), params.скорость_макс(), random.nextDouble());
        p.x = emitterX + ox;
        p.y = emitterY + oy;
        p.vx = Math.cos(angleRad) * speed;
        p.vy = Math.sin(angleRad) * speed;
        p.life = 0.0;
        p.maxLife = lerp(params.время_жизни_мин(), params.время_жизни_макс(), random.nextDouble());
        p.startSize = params.размер_начала();
        p.endSize = params.размер_конца();
        p.startColor = params.цвет_начала();
        p.endColor = params.цвет_конца();
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public void обновить(double дельта) {
        if (!Double.isFinite(дельта) || дельта < 0.0) {
            throw new IllegalArgumentException("Некорректная дельта времени: " + дельта);
        }
        if (running) {
            emitterElapsed += дельта;
            double dur = params.длительность();
            if (!params.циклический() && dur > 0.0 && emitterElapsed >= dur) {
                running = false;
            } else if (params.частота() > 0.0) {
                spawnAccumulator += params.частота() * дельта;
                int toSpawn = (int) Math.floor(spawnAccumulator);
                if (toSpawn > 0) {
                    spawnAccumulator -= toSpawn;
                    выпустить(toSpawn);
                }
            }
        }

        double gx = params.гравитация_х();
        double gy = params.гравитация_у();
        int i = 0;
        while (i < activeCount) {
            Частица p = pool[i];
            p.life += дельта;
            if (p.life >= p.maxLife) {
                pool[i] = pool[activeCount - 1];
                pool[activeCount - 1] = p;
                activeCount--;
                continue;
            }
            p.vx += gx * дельта;
            p.vy += gy * дельта;
            p.x += p.vx * дельта;
            p.y += p.vy * дельта;
            i++;
        }
    }

    public Частица частица(int индекс) {
        if (индекс < 0 || индекс >= activeCount) {
            throw new IndexOutOfBoundsException("Индекс частицы вне активных: " + индекс);
        }
        return pool[индекс];
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        for (int i = 0; i < activeCount; i++) {
            Частица p = pool[i];
            double radius = p.текущий_размер() * 0.5;
            if (radius > 0.0) {
                var color = p.текущий_цвет();
                if (color.альфа() > 0) {
                    холст.заливка_окружности(p.x, p.y, radius, color);
                }
            }
        }
    }
}
