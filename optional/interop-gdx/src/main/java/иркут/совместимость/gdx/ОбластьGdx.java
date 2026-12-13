package иркут.совместимость.gdx;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.FillViewport;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.StretchViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import иркут.игры.ОбластьПросмотра;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Построение libGDX {@link Viewport} из {@link ОбластьПросмотра} Иркута.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.gdx")
public final class ОбластьGdx {
    private ОбластьGdx() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Viewport в_gdx(ОбластьПросмотра src, OrthographicCamera camera) {
        Objects.requireNonNull(src, "область_просмотра");
        Objects.requireNonNull(camera, "камера");
        float vw = (float) src.виртуальная_ширина();
        float vh = (float) src.виртуальная_высота();
        Viewport vp = switch (src.режим()) {
            case РАСТЯНУТЬ -> new StretchViewport(vw, vh, camera);
            case ВПИСАТЬ, ПИКСЕЛЬНЫЙ -> new FitViewport(vw, vh, camera);
            case ЗАПОЛНИТЬ -> new FillViewport(vw, vh, camera);
            case РАСШИРИТЬ -> new ExtendViewport(vw, vh, camera);
        };
        var area = src.область_экрана();
        vp.setWorldSize((float) src.мировая_ширина(), (float) src.мировая_высота());
        vp.setScreenBounds(
                (int) Math.round(area.лево()),
                (int) Math.round(area.верх()),
                (int) Math.round(area.ширина()),
                (int) Math.round(area.высота())
        );
        return vp;
    }
}
