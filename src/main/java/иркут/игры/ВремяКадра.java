package иркут.игры;

import иркут.рантайм.IrkutMetadata;

/**
 * Неизменяемый снимок временных показателей текущего кадра.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ВремяКадра {
    private final double delta;
    private final double unscaledDelta;
    private final double fixedStep;
    private final double alpha;
    private final double elapsed;
    private final double realElapsed;
    private final double timeScale;
    private final long frameNumber;
    private final long totalFixedSteps;
    private final int fixedStepsInFrame;
    private final double fps;

    ВремяКадра(
            double delta,
            double unscaledDelta,
            double fixedStep,
            double alpha,
            double elapsed,
            double realElapsed,
            double timeScale,
            long frameNumber,
            long totalFixedSteps,
            int fixedStepsInFrame,
            double fps) {
        this.delta = delta;
        this.unscaledDelta = unscaledDelta;
        this.fixedStep = fixedStep;
        this.alpha = alpha;
        this.elapsed = elapsed;
        this.realElapsed = realElapsed;
        this.timeScale = timeScale;
        this.frameNumber = frameNumber;
        this.totalFixedSteps = totalFixedSteps;
        this.fixedStepsInFrame = fixedStepsInFrame;
        this.fps = fps;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ВремяКадра начальное(double фиксированный_шаг) {
        double step = Прямоугольник.положительное(фиксированный_шаг, "фиксированный_шаг");
        return new ВремяКадра(0.0, 0.0, step, 0.0, 0.0, 0.0, 1.0, 0L, 0L, 0, 0.0);
    }

    public double дельта() { return delta; }
    public double немасштабированная_дельта() { return unscaledDelta; }
    public double фиксированный_шаг() { return fixedStep; }
    public double доля_кадра() { return alpha; }
    public double прошло() { return elapsed; }
    public double реальное_время() { return realElapsed; }
    public double масштаб_времени() { return timeScale; }
    public long кадр() { return frameNumber; }
    public long всего_фиксированных_шагов() { return totalFixedSteps; }
    public int шагов_в_кадре() { return fixedStepsInFrame; }
    public double кадров_в_секунду() { return fps; }
}
