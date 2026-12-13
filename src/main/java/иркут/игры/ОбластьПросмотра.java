package иркут.игры;

import иркут.графика.Фигуры;
import иркут.графика.Холст;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Область просмотра: отображение виртуального игрового экрана на физическое окно.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ОбластьПросмотра {
    private final double virtualWidth;
    private final double virtualHeight;
    private final РежимЭкрана mode;
    private int screenWidth;
    private int screenHeight;
    private double worldWidth;
    private double worldHeight;
    private double scaleX = 1.0;
    private double scaleY = 1.0;
    private Прямоугольник screenArea;

    public ОбластьПросмотра(double виртуальная_ширина, double виртуальная_высота, РежимЭкрана режим) {
        this.virtualWidth = Прямоугольник.положительное(виртуальная_ширина, "виртуальная_ширина");
        this.virtualHeight = Прямоугольник.положительное(виртуальная_высота, "виртуальная_высота");
        this.mode = Objects.requireNonNull(режим, "режим");
        обновить((int) Math.max(1, Math.round(virtualWidth)), (int) Math.max(1, Math.round(virtualHeight)));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ОбластьПросмотра вписать(double ширина, double высота) {
        return new ОбластьПросмотра(ширина, высота, РежимЭкрана.ВПИСАТЬ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ОбластьПросмотра растянуть(double ширина, double высота) {
        return new ОбластьПросмотра(ширина, высота, РежимЭкрана.РАСТЯНУТЬ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ОбластьПросмотра расширить(double ширина, double высота) {
        return new ОбластьПросмотра(ширина, высота, РежимЭкрана.РАСШИРИТЬ);
    }

    public void обновить(int ширина_окна, int высота_окна) {
        if (ширина_окна <= 0 || высота_окна <= 0) {
            throw new IllegalArgumentException("Размеры окна должны быть положительными: " + ширина_окна + "x" + высота_окна);
        }
        this.screenWidth = ширина_окна;
        this.screenHeight = высота_окна;

        double sw = ширина_окна;
        double sh = высота_окна;
        double rx = sw / virtualWidth;
        double ry = sh / virtualHeight;

        switch (mode) {
            case РАСТЯНУТЬ -> {
                worldWidth = virtualWidth;
                worldHeight = virtualHeight;
                scaleX = rx;
                scaleY = ry;
                screenArea = new Прямоугольник(0, 0, sw, sh);
            }
            case ВПИСАТЬ -> {
                double s = Math.min(rx, ry);
                setCenteredUniform(sw, sh, s, virtualWidth, virtualHeight);
            }
            case ЗАПОЛНИТЬ -> {
                double s = Math.max(rx, ry);
                setCenteredUniform(sw, sh, s, virtualWidth, virtualHeight);
            }
            case РАСШИРИТЬ -> {
                double s = Math.min(rx, ry);
                scaleX = s;
                scaleY = s;
                worldWidth = sw / s;
                worldHeight = sh / s;
                screenArea = new Прямоугольник(0, 0, sw, sh);
            }
            case ПИКСЕЛЬНЫЙ -> {
                double factor = Math.max(1.0, Math.floor(Math.min(rx, ry)));
                setCenteredUniform(sw, sh, factor, virtualWidth, virtualHeight);
            }
        }
    }

    private void setCenteredUniform(double sw, double sh, double s, double vw, double vh) {
        scaleX = s;
        scaleY = s;
        worldWidth = vw;
        worldHeight = vh;
        double aw = vw * s;
        double ah = vh * s;
        screenArea = new Прямоугольник((sw - aw) * 0.5, (sh - ah) * 0.5, aw, ah);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public РежимЭкрана режим() { return mode; }

    public double виртуальная_ширина() { return virtualWidth; }
    public double виртуальная_высота() { return virtualHeight; }
    public double мировая_ширина() { return worldWidth; }
    public double мировая_высота() { return worldHeight; }
    public int ширина_окна() { return screenWidth; }
    public int высота_окна() { return screenHeight; }
    public double масштаб_х() { return scaleX; }
    public double масштаб_у() { return scaleY; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник область_экрана() { return screenArea; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 экран_в_область(double экран_x, double экран_y) {
        Прямоугольник.конечное(экран_x, "экран_x");
        Прямоугольник.конечное(экран_y, "экран_y");
        return new Вектор2(
                (float) ((экран_x - screenArea.лево()) / scaleX),
                (float) ((экран_y - screenArea.верх()) / scaleY)
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор2 экран_в_область(Вектор2 экранная_точка) {
        Objects.requireNonNull(экранная_точка, "экранная_точка");
        return экран_в_область(экранная_точка.getX(), экранная_точка.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 область_в_экран(double мир_x, double мир_y) {
        Прямоугольник.конечное(мир_x, "мир_x");
        Прямоугольник.конечное(мир_y, "мир_y");
        return new Вектор2(
                (float) (screenArea.лево() + мир_x * scaleX),
                (float) (screenArea.верх() + мир_y * scaleY)
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор2 область_в_экран(Вектор2 точка_области) {
        Objects.requireNonNull(точка_области, "точка_области");
        return область_в_экран(точка_области.getX(), точка_области.getY());
    }

    public boolean содержит_экранную_точку(double экран_x, double экран_y) {
        return screenArea.содержит(экран_x, экран_y);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void применить(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        double clipX = Math.max(0.0, screenArea.лево());
        double clipY = Math.max(0.0, screenArea.верх());
        double clipR = Math.min(screenWidth, screenArea.право());
        double clipB = Math.min(screenHeight, screenArea.низ());
        if (clipR > clipX && clipB > clipY) {
            холст.отсечение(Фигуры.прямоугольник(clipX, clipY, clipR - clipX, clipB - clipY));
        } else {
            холст.отсечение(Фигуры.прямоугольник(0, 0, 0, 0));
        }
        холст.перенос(screenArea.лево(), screenArea.верх());
        холст.масштаб(scaleX, scaleY);
    }
}
