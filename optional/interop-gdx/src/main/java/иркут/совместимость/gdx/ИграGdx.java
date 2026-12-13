package иркут.совместимость.gdx;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import иркут.ввод.Ввод;
import иркут.ввод.ДействияВвода;
import иркут.графика.Холст;
import иркут.игры.ВремяКадра;
import иркут.игры.Игра;
import иркут.игры.ИгровойКонтекст;
import иркут.игры.ИгровойЦикл;
import иркут.игры.ОбластьПросмотра;
import иркут.игры.ПараметрыЦикла;
import иркут.игры.СостояниеИгры;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Адаптер жизненного цикла libGDX ({@link ApplicationListener}) для игр на базе {@link Игра} и {@link ИгровойЦикл}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.gdx")
public final class ИграGdx implements ApplicationListener, AutoCloseable {
    private final ИгровойЦикл loop;
    private final ВводGdx inputAdapter;
    private BiConsumer<ИгровойКонтекст, ВремяКадра> renderHook;
    private Холст canvas;

    public ИграGdx(Игра игра) {
        this(игра, ПараметрыЦикла.по_умолчанию(), ОбластьПросмотра.вписать(800, 600));
    }

    public ИграGdx(Игра игра, ПараметрыЦикла параметры, ОбластьПросмотра область_просмотра) {
        this(игра, параметры, область_просмотра, false);
    }

    public ИграGdx(Игра игра, ПараметрыЦикла параметры, ОбластьПросмотра область_просмотра, boolean поглощать_ввод) {
        Objects.requireNonNull(игра, "игра");
        Objects.requireNonNull(параметры, "параметры");
        Objects.requireNonNull(область_просмотра, "область_просмотра");
        Ввод input = new Ввод();
        this.loop = new ИгровойЦикл(игра, параметры, input, new ДействияВвода(), область_просмотра);
        this.inputAdapter = new ВводGdx(input, поглощать_ввод);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ИгровойЦикл цикл() {
        return loop;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВводGdx ввод() {
        return inputAdapter;
    }

    public void при_отрисовке(BiConsumer<ИгровойКонтекст, ВремяКадра> обработчик) {
        this.renderHook = обработчик;
    }

    public void установить_холст(Холст холст) {
        this.canvas = холст;
        loop.установить_холст(холст);
    }

    @Override
    public void create() {
        if (loop.состояние() == СостояниеИгры.СОЗДАНА) {
            loop.запустить();
        }
        if (Gdx.input != null) {
            Gdx.input.setInputProcessor(inputAdapter);
        }
        if (Gdx.graphics != null && Gdx.graphics.getWidth() > 0 && Gdx.graphics.getHeight() > 0) {
            loop.изменить_размер(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            loop.изменить_размер(width, height);
        }
    }

    @Override
    public void render() {
        double dt = Gdx.graphics != null ? Math.max(0.0, Gdx.graphics.getDeltaTime()) : loop.параметры().фиксированный_шаг();
        шаг(dt);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВремяКадра шаг(double дельта_сек) {
        if (loop.состояние() == СостояниеИгры.СОЗДАНА) {
            create();
        }
        ВремяКадра frame = loop.шаг(дельта_сек, canvas);
        if (renderHook != null && loop.состояние() != СостояниеИгры.ОСТАНОВЛЕНА) {
            renderHook.accept(loop.контекст(), frame);
        }
        if (loop.контекст().выход_запрошен() && Gdx.app != null) {
            Gdx.app.exit();
        }
        return frame;
    }

    @Override
    public void pause() {
        inputAdapter.потеря_фокуса();
        loop.пауза();
    }

    @Override
    public void resume() {
        loop.возобновить();
    }

    @Override
    public void dispose() {
        loop.остановить();
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        dispose();
    }
}
