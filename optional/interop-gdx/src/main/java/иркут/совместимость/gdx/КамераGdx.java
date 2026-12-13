package иркут.совместимость.gdx;

import com.badlogic.gdx.graphics.OrthographicCamera;
import иркут.игры.Камера;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Преобразование и синхронизация между {@link Камера} Иркута и {@link OrthographicCamera} libGDX.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.gdx")
public final class КамераGdx {
    private КамераGdx() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static OrthographicCamera в_gdx(Камера src) {
        return в_gdx(src, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static OrthographicCamera в_gdx(Камера src, boolean ось_у_вниз) {
        Objects.requireNonNull(src, "камера");
        OrthographicCamera dst = new OrthographicCamera();
        синхронизировать(src, dst, ось_у_вниз);
        return dst;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void синхронизировать(Камера src, OrthographicCamera dst) {
        синхронизировать(src, dst, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void синхронизировать(Камера src, OrthographicCamera dst, boolean ось_у_вниз) {
        синхронизировать(src, dst, ось_у_вниз, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void синхронизировать(
            Камера src,
            OrthographicCamera dst,
            boolean ось_у_вниз,
            boolean обновить_пирамиду) {
        Objects.requireNonNull(src, "src");
        Objects.requireNonNull(dst, "dst");
        double rad = Math.toRadians(src.поворот());
        if (ось_у_вниз) {
            dst.up.set((float) -Math.sin(rad), (float) -Math.cos(rad), 0.0f);
            dst.direction.set(0.0f, 0.0f, 1.0f);
        } else {
            dst.up.set((float) Math.sin(rad), (float) Math.cos(rad), 0.0f);
            dst.direction.set(0.0f, 0.0f, -1.0f);
        }
        dst.viewportWidth = (float) src.ширина();
        dst.viewportHeight = (float) src.высота();
        dst.position.set((float) src.координата_х(), (float) src.координата_у(), 0.0f);
        dst.zoom = (float) (1.0 / src.приближение());
        if (обновить_пирамиду) {
            try {
                dst.update(true);
            } catch (UnsatisfiedLinkError noNatives) {
                dst.update(false);
            }
        } else {
            dst.update(false);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Камера из_gdx(OrthographicCamera src) {
        Objects.requireNonNull(src, "src");
        double w = src.viewportWidth > 0 ? src.viewportWidth : 800.0;
        double h = src.viewportHeight > 0 ? src.viewportHeight : 600.0;
        Камера dst = new Камера(w, h);
        dst.положение(src.position.x, src.position.y);
        if (src.zoom > 0.0f) {
            dst.приближение(1.0 / src.zoom);
        }
        double angle = src.up.y < 0
                ? Math.toDegrees(Math.atan2(-src.up.x, -src.up.y))
                : Math.toDegrees(Math.atan2(src.up.x, src.up.y));
        dst.поворот(angle);
        return dst;
    }
}
