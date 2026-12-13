package иркут.игры;

import иркут.рантайм.IrkutMetadata;

/**
 * Настройки шага и частоты обновления игрового цикла.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ПараметрыЦикла {
    private final double fixedStep;
    private final double maxDelta;
    private final int maxFixedSteps;
    private final int targetFps;
    private final double timeScale;

    private ПараметрыЦикла(double fixedStep, double maxDelta, int maxFixedSteps, int targetFps, double timeScale) {
        this.fixedStep = Прямоугольник.положительное(fixedStep, "фиксированный_шаг");
        this.maxDelta = Прямоугольник.положительное(maxDelta, "макс_дельта");
        if (maxFixedSteps < 1) {
            throw new IllegalArgumentException("Ожидается макс_шагов >= 1: " + maxFixedSteps);
        }
        if (targetFps < 0) {
            throw new IllegalArgumentException("Ожидается целевой_fps >= 0: " + targetFps);
        }
        this.maxFixedSteps = maxFixedSteps;
        this.targetFps = targetFps;
        this.timeScale = Прямоугольник.неотрицательное(timeScale, "масштаб_времени");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПараметрыЦикла по_умолчанию() {
        return new ПараметрыЦикла(1.0 / 60.0, 0.25, 8, 60, 1.0);
    }

    public double фиксированный_шаг() { return fixedStep; }
    public double макс_дельта() { return maxDelta; }
    public int макс_шагов() { return maxFixedSteps; }
    public int целевых_кадров_в_секунду() { return targetFps; }
    public double масштаб_времени() { return timeScale; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла с_фиксированным_шагом(double шаг) {
        return new ПараметрыЦикла(шаг, maxDelta, maxFixedSteps, targetFps, timeScale);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла с_макс_дельтой(double предел) {
        return new ПараметрыЦикла(fixedStep, предел, maxFixedSteps, targetFps, timeScale);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла с_макс_шагами(int количество) {
        return new ПараметрыЦикла(fixedStep, maxDelta, количество, targetFps, timeScale);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла с_целевой_частотой(int кадров_в_секунду) {
        return new ПараметрыЦикла(fixedStep, maxDelta, maxFixedSteps, кадров_в_секунду, timeScale);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЦикла с_масштабом_времени(double масштаб) {
        return new ПараметрыЦикла(fixedStep, maxDelta, maxFixedSteps, targetFps, масштаб);
    }
}
