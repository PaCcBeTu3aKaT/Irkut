package иркут.игры;

import иркут.ввод.Ввод;
import иркут.ввод.ДействияВвода;
import иркут.ввод.КадрВвода;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Контекст выполнения игры, доступный на каждом этапе жизненного цикла.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ИгровойКонтекст {
    private final Ввод input;
    private final ДействияВвода actions;
    private final ОбластьПросмотра viewport;
    private КадрВвода inputFrame;
    private ВремяКадра time;
    private boolean exitRequested;

    ИгровойКонтекст(Ввод input, ДействияВвода actions, ОбластьПросмотра viewport, double fixedStep) {
        this.input = Objects.requireNonNull(input, "ввод");
        this.actions = Objects.requireNonNull(actions, "действия");
        this.viewport = Objects.requireNonNull(viewport, "область_просмотра");
        this.inputFrame = input.кадр();
        this.actions.обновить(this.inputFrame);
        this.time = ВремяКадра.начальное(fixedStep);
    }

    void updateFrame(КадрВвода frame, ВремяКадра time) {
        this.inputFrame = Objects.requireNonNull(frame, "кадр_ввода");
        this.actions.обновить(frame);
        this.time = Objects.requireNonNull(time, "время");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Ввод ввод() { return input; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public КадрВвода кадр_ввода() { return inputFrame; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ДействияВвода действия() { return actions; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьПросмотра область_просмотра() { return viewport; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВремяКадра время() { return time; }

    public double ширина() { return viewport.мировая_ширина(); }
    public double высота() { return viewport.мировая_высота(); }
    public int ширина_окна() { return viewport.ширина_окна(); }
    public int высота_окна() { return viewport.высота_окна(); }

    public void запросить_выход() { this.exitRequested = true; }
    public boolean выход_запрошен() { return exitRequested; }
}
