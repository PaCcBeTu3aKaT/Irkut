package иркут.игры.физика;

import иркут.игры.Прямоугольник;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Двумерное твёрдое тело с формой коллизии, скоростью, силами и физическими свойствами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class ТвёрдоеТело2D {
    private static final AtomicLong IDS = new AtomicLong(1L);

    private final long id = IDS.getAndIncrement();
    private ТипТела тип;
    private ФормаКоллизии форма;
    private String метка = "";

    private double posX;
    private double posY;
    private double velX;
    private double velY;
    private double forceX;
    private double forceY;

    private double масса = 1.0;
    private double invMass = 1.0;
    private double упругость = 0.2;
    private double трение = 0.1;
    private double линейное_затухание = 0.0;
    private double множитель_гравитации = 1.0;

    private boolean триггер = false;
    private boolean активно = true;
    private int слой = 1;
    private int маска_слоёв = -1;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ТвёрдоеТело2D(ТипТела тип, ФормаКоллизии форма) {
        this.тип = Objects.requireNonNull(тип, "тип");
        this.форма = Objects.requireNonNull(форма, "форма");
        обновить_обратную_массу();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТвёрдоеТело2D создать(ТипТела тип, ФормаКоллизии форма) {
        return new ТвёрдоеТело2D(тип, форма);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТвёрдоеТело2D динамическое(ФормаКоллизии форма) {
        return new ТвёрдоеТело2D(ТипТела.ДИНАМИЧЕСКОЕ, форма);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТвёрдоеТело2D статическое(ФормаКоллизии форма) {
        return new ТвёрдоеТело2D(ТипТела.СТАТИЧЕСКОЕ, форма);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТвёрдоеТело2D кинематическое(ФормаКоллизии форма) {
        return new ТвёрдоеТело2D(ТипТела.КИНЕМАТИЧЕСКОЕ, форма);
    }

    public long идентификатор() {
        return id;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТипТела тип() {
        return тип;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D тип(ТипТела тип) {
        this.тип = Objects.requireNonNull(тип, "тип");
        обновить_обратную_массу();
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ФормаКоллизии форма() {
        return форма;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D форма(ФормаКоллизии форма) {
        this.форма = Objects.requireNonNull(форма, "форма");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String метка() {
        return метка;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D метка(String метка) {
        this.метка = Objects.requireNonNull(метка, "метка");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 позиция() {
        return new Вектор2((float) posX, (float) posY);
    }

    public double координата_х() {
        return posX;
    }

    public double координата_у() {
        return posY;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D позиция(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Неконечная позиция: " + x + ", " + y);
        }
        this.posX = x;
        this.posY = y;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D позиция(Вектор2 позиция) {
        Objects.requireNonNull(позиция, "позиция");
        return позиция(позиция.getX(), позиция.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 скорость() {
        return new Вектор2((float) velX, (float) velY);
    }

    public double скорость_х() {
        return velX;
    }

    public double скорость_у() {
        return velY;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D скорость(double vx, double vy) {
        if (!Double.isFinite(vx) || !Double.isFinite(vy)) {
            throw new IllegalArgumentException("Неконечная скорость: " + vx + ", " + vy);
        }
        this.velX = vx;
        this.velY = vy;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D скорость(Вектор2 скорость) {
        Objects.requireNonNull(скорость, "скорость");
        return скорость(скорость.getX(), скорость.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 накопленная_сила() {
        return new Вектор2((float) forceX, (float) forceY);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D приложить_силу(double fx, double fy) {
        if (!Double.isFinite(fx) || !Double.isFinite(fy)) {
            throw new IllegalArgumentException("Неконечная сила: " + fx + ", " + fy);
        }
        if (тип == ТипТела.ДИНАМИЧЕСКОЕ) {
            this.forceX += fx;
            this.forceY += fy;
        }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D приложить_силу(Вектор2 сила) {
        Objects.requireNonNull(сила, "сила");
        return приложить_силу(сила.getX(), сила.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D приложить_импульс(double ix, double iy) {
        if (!Double.isFinite(ix) || !Double.isFinite(iy)) {
            throw new IllegalArgumentException("Неконечный импульс: " + ix + ", " + iy);
        }
        if (тип == ТипТела.ДИНАМИЧЕСКОЕ) {
            this.velX += ix * invMass;
            this.velY += iy * invMass;
        }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D приложить_импульс(Вектор2 импульс) {
        Objects.requireNonNull(импульс, "импульс");
        return приложить_импульс(импульс.getX(), импульс.getY());
    }

    public void очистить_силы() {
        this.forceX = 0.0;
        this.forceY = 0.0;
    }

    public double масса() {
        return тип == ТипТела.ДИНАМИЧЕСКОЕ ? масса : 0.0;
    }

    public double обратная_масса() {
        return invMass;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D масса(double масса) {
        if (!Double.isFinite(масса) || масса <= 0.0) {
            throw new IllegalArgumentException("Масса должна быть > 0: " + масса);
        }
        this.масса = масса;
        обновить_обратную_массу();
        return this;
    }

    public double упругость() {
        return упругость;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D упругость(double упругость) {
        if (!Double.isFinite(упругость) || упругость < 0.0 || упругость > 1.0) {
            throw new IllegalArgumentException("Упругость должна быть в диапазоне [0, 1]: " + упругость);
        }
        this.упругость = упругость;
        return this;
    }

    public double трение() {
        return трение;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D трение(double трение) {
        if (!Double.isFinite(трение) || трение < 0.0 || трение > 1.0) {
            throw new IllegalArgumentException("Трение должно быть в диапазоне [0, 1]: " + трение);
        }
        this.трение = трение;
        return this;
    }

    public double линейное_затухание() {
        return линейное_затухание;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D линейное_затухание(double затухание) {
        if (!Double.isFinite(затухание) || затухание < 0.0) {
            throw new IllegalArgumentException("Линейное затухание должно быть >= 0: " + затухание);
        }
        this.линейное_затухание = затухание;
        return this;
    }

    public double множитель_гравитации() {
        return множитель_гравитации;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D множитель_гравитации(double множитель) {
        if (!Double.isFinite(множитель)) {
            throw new IllegalArgumentException("Неконечный множитель гравитации: " + множитель);
        }
        this.множитель_гравитации = множитель;
        return this;
    }

    public boolean триггер() {
        return триггер;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D триггер(boolean триггер) {
        this.триггер = триггер;
        return this;
    }

    public boolean активно() {
        return активно;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D активно(boolean активно) {
        this.активно = активно;
        return this;
    }

    public int слой() {
        return слой;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D слой(int слой) {
        this.слой = слой;
        return this;
    }

    public int маска_слоёв() {
        return маска_слоёв;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D маска_слоёв(int маска_слоёв) {
        this.маска_слоёв = маска_слоёв;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник границы() {
        return форма.границы(posX, posY);
    }

    public boolean содержит_точку(double x, double y) {
        return форма.содержит_точку(posX, posY, x, y);
    }

    void интегрировать(double dt, double gravX, double gravY) {
        if (!активно) {
            return;
        }
        if (тип == ТипТела.ДИНАМИЧЕСКОЕ) {
            double ax = gravX * множитель_гравитации + forceX * invMass;
            double ay = gravY * множитель_гравитации + forceY * invMass;
            velX += ax * dt;
            velY += ay * dt;
            if (линейное_затухание > 0.0) {
                double factor = Math.max(0.0, 1.0 - линейное_затухание * dt);
                velX *= factor;
                velY *= factor;
            }
            posX += velX * dt;
            posY += velY * dt;
        } else if (тип == ТипТела.КИНЕМАТИЧЕСКОЕ) {
            posX += velX * dt;
            posY += velY * dt;
        }
        forceX = 0.0;
        forceY = 0.0;
    }

    void сместить_позицию(double dx, double dy) {
        this.posX += dx;
        this.posY += dy;
    }

    void изменить_скорость(double dvx, double dvy) {
        this.velX += dvx;
        this.velY += dvy;
    }

    private void обновить_обратную_массу() {
        this.invMass = (тип == ТипТела.ДИНАМИЧЕСКОЕ) ? (1.0 / масса) : 0.0;
    }
}
