package иркут.изображения.форматы;

import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/** Один кадр многокадровой растровой анимации (например, GIF89a). */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public final class КадрАнимацииИзображения {
    private final Изображение изображение;
    private final int длительностьМс;
    private final int смещениеX;
    private final int смещениеY;
    private final СпособОчисткиКадра очистка;
    private final boolean замена;

    private КадрАнимацииИзображения(
            Изображение изображение, int длительностьМс, int смещениеX, int смещениеY, СпособОчисткиКадра очистка, boolean замена) {
        this.замена = замена;
        this.изображение = Objects.requireNonNull(изображение, "изображение").копия();
        if (длительностьМс < 0) throw new IllegalArgumentException("Длительность кадра не может быть отрицательной");
        if (смещениеX < 0 || смещениеY < 0) throw new IllegalArgumentException("Смещение кадра не может быть отрицательным");
        this.длительностьМс = длительностьМс;
        this.смещениеX = смещениеX;
        this.смещениеY = смещениеY;
        this.очистка = Objects.requireNonNull(очистка, "очистка");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КадрАнимацииИзображения создать(Изображение изображение, int длительностьМс) {
        return new КадрАнимацииИзображения(изображение, длительностьМс, 0, 0, СпособОчисткиКадра.ОСТАВИТЬ, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КадрАнимацииИзображения подробный(
            Изображение изображение, int длительностьМс, int смещениеX, int смещениеY, СпособОчисткиКадра очистка) {
        return new КадрАнимацииИзображения(изображение, длительностьМс, смещениеX, смещениеY, очистка, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Изображение изображение() {
        return изображение.копия();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КадрАнимацииИзображения подробный(Изображение изображение, int длительностьМс, int смещениеX, int смещениеY, СпособОчисткиКадра очистка, boolean замена) {
        return new КадрАнимацииИзображения(изображение, длительностьМс, смещениеX, смещениеY, очистка, замена);
    }

    public boolean замена() { return замена; }

    public int длительность_мс() {
        return длительностьМс;
    }

    public int отступ_слева() {
        return смещениеX;
    }

    public int отступ_сверху() {
        return смещениеY;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СпособОчисткиКадра очистка() {
        return очистка;
    }
}
