package иркут.игры;

import иркут.ввод.Ввод;
import иркут.ввод.ДействияВвода;
import иркут.ввод.КадрВвода;
import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Управляемый игровой цикл с фиксированным шагом логики, масштабом времени и детерминированным пошаговым запуском.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ИгровойЦикл implements AutoCloseable {
    private final Игра game;
    private final ПараметрыЦикла params;
    private final ИгровойКонтекст context;

    private СостояниеИгры state = СостояниеИгры.СОЗДАНА;
    private double timeScale;
    private double accumulator;
    private double elapsed;
    private double realElapsed;
    private long frameNumber;
    private long totalFixedSteps;
    private Холст defaultCanvas;

    public ИгровойЦикл(Игра игра) {
        this(игра, ПараметрыЦикла.по_умолчанию());
    }

    public ИгровойЦикл(Игра игра, ПараметрыЦикла параметры) {
        this(игра, параметры, new Ввод(), new ДействияВвода(), ОбластьПросмотра.вписать(800, 600));
    }

    public ИгровойЦикл(
            Игра игра,
            ПараметрыЦикла параметры,
            Ввод ввод,
            ДействияВвода действия,
            ОбластьПросмотра область_просмотра) {
        this.game = Objects.requireNonNull(игра, "игра");
        this.params = Objects.requireNonNull(параметры, "параметры");
        this.timeScale = параметры.масштаб_времени();
        this.context = new ИгровойКонтекст(ввод, действия, область_просмотра, параметры.фиксированный_шаг());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СостояниеИгры состояние() { return state; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла параметры() { return params; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ИгровойКонтекст контекст() { return context; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВремяКадра время() { return context.время(); }

    public double масштаб_времени() { return timeScale; }

    public void масштаб_времени(double значение) {
        this.timeScale = Прямоугольник.неотрицательное(значение, "масштаб_времени");
    }

    public void установить_холст(Холст холст) {
        this.defaultCanvas = холст;
    }

    public void запустить() {
        if (state != СостояниеИгры.СОЗДАНА) {
            throw new IllegalStateException("Игровой цикл уже запущен или остановлен: " + state);
        }
        state = СостояниеИгры.ЗАПУЩЕНА;
        game.при_запуске(context);
    }

    public void пауза() {
        if (state == СостояниеИгры.ЗАПУЩЕНА) {
            state = СостояниеИгры.НА_ПАУЗЕ;
            game.при_паузе(context);
        }
    }

    public void возобновить() {
        if (state == СостояниеИгры.НА_ПАУЗЕ) {
            state = СостояниеИгры.ЗАПУЩЕНА;
            game.при_возобновлении(context);
        }
    }

    public void изменить_размер(int ширина, int высота) {
        context.область_просмотра().обновить(ширина, высота);
        if (state == СостояниеИгры.ЗАПУЩЕНА || state == СостояниеИгры.НА_ПАУЗЕ) {
            game.при_изменении_размера(context, ширина, высота);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВремяКадра шаг(double дельта_сек) {
        return шаг(дельта_сек, defaultCanvas);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВремяКадра шаг(double дельта_сек, Холст холст) {
        if (state == СостояниеИгры.СОЗДАНА || state == СостояниеИгры.ОСТАНОВЛЕНА) {
            throw new IllegalStateException("Игровой цикл не активен: " + state);
        }
        double raw = Прямоугольник.неотрицательное(дельта_сек, "дельта_сек");
        double clamped = Math.min(raw, params.макс_дельта());
        frameNumber++;

        КадрВвода inputFrame = context.ввод().кадр();
        double fixedStep = params.фиксированный_шаг();
        int fixedStepsInFrame = 0;
        double scaledDelta = 0.0;

        if (state == СостояниеИгры.ЗАПУЩЕНА) {
            realElapsed += clamped;
            scaledDelta = clamped * timeScale;
            elapsed += scaledDelta;
            accumulator += scaledDelta;

            int maxSteps = params.макс_шагов();
            while (accumulator >= fixedStep && fixedStepsInFrame < maxSteps) {
                ВремяКадра preFixed = buildTime(0.0, clamped, fixedStep, 0.0, 0, raw);
                context.updateFrame(inputFrame, preFixed);
                game.при_фиксированном_обновлении(context, fixedStep);
                accumulator -= fixedStep;
                fixedStepsInFrame++;
                totalFixedSteps++;
            }
            if (accumulator >= fixedStep && fixedStepsInFrame == maxSteps) {
                accumulator %= fixedStep;
            }
        }

        double alpha = state == СостояниеИгры.ЗАПУЩЕНА ? Math.min(1.0, accumulator / fixedStep) : 0.0;
        ВремяКадра frameTime = buildTime(scaledDelta, clamped, fixedStep, alpha, fixedStepsInFrame, raw);
        context.updateFrame(inputFrame, frameTime);

        if (state == СостояниеИгры.ЗАПУЩЕНА) {
            game.при_обновлении(context, frameTime);
        }
        if (холст != null) {
            game.при_отрисовке(context, холст);
        }
        if (context.выход_запрошен()) {
            остановить();
        }
        return frameTime;
    }

    private ВремяКадра buildTime(
            double scaledDelta,
            double clamped,
            double fixedStep,
            double alpha,
            int stepsInFrame,
            double rawDelta) {
        double fps = rawDelta > 0.0 ? 1.0 / rawDelta : 0.0;
        return new ВремяКадра(
                scaledDelta,
                clamped,
                fixedStep,
                alpha,
                elapsed,
                realElapsed,
                timeScale,
                frameNumber,
                totalFixedSteps,
                stepsInFrame,
                fps);
    }

    public void выполнить() {
        выполнить(-1L);
    }

    public void выполнить(long макс_кадров) {
        if (макс_кадров == 0) {
            return;
        }
        if (state == СостояниеИгры.СОЗДАНА) {
            запустить();
        }
        long targetNs = params.целевых_кадров_в_секунду() > 0
                ? Math.round(1_000_000_000.0 / params.целевых_кадров_в_секунду())
                : 0L;
        long previous = System.nanoTime();
        long executed = 0;

        try {
            while ((state == СостояниеИгры.ЗАПУЩЕНА || state == СостояниеИгры.НА_ПАУЗЕ)
                    && (макс_кадров < 0 || executed < макс_кадров)) {
                long now = System.nanoTime();
                double dt = Math.max(0.0, (now - previous) / 1_000_000_000.0);
                previous = now;
                шаг(dt, defaultCanvas);
                executed++;

                if (targetNs > 0 && (state == СостояниеИгры.ЗАПУЩЕНА || state == СостояниеИгры.НА_ПАУЗЕ)) {
                    long frameCost = System.nanoTime() - now;
                    long remaining = targetNs - frameCost;
                    if (remaining > 1_000_000L) {
                        try {
                            Thread.sleep(remaining / 1_000_000L, (int) (remaining % 1_000_000L));
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            остановить();
                            break;
                        }
                    }
                }
            }
        } finally {
            if (state != СостояниеИгры.ОСТАНОВЛЕНА) {
                остановить();
            }
        }
    }

    public void остановить() {
        if (state == СостояниеИгры.ОСТАНОВЛЕНА) {
            return;
        }
        boolean wasRunning = state == СостояниеИгры.ЗАПУЩЕНА || state == СостояниеИгры.НА_ПАУЗЕ;
        state = СостояниеИгры.ОСТАНОВЛЕНА;
        if (wasRunning) {
            game.при_завершении(context);
        }
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        остановить();
    }
}
