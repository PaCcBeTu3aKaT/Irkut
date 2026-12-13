package иркут.анимация.скелетная;

import иркут.рантайм.IrkutMetadata;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Проигрыватель скелетной анимации с поддержкой скорости, перемотки и плавных переходов (cross-fade). */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.анимация.скелетная")
public final class АниматорСкелета {
    private КлипСкелета текущий;
    private double время;
    private double скорость = 1.0;
    private boolean пауза;

    private КлипСкелета следующий;
    private double следующееВремя;
    private double длительностьПерехода;
    private double прогрессПерехода;

    private АниматорСкелета(КлипСкелета клип) {
        this.текущий = Objects.requireNonNull(клип, "клип");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АниматорСкелета создать(КлипСкелета начальныйКлип) {
        return new АниматорСкелета(начальныйКлип);
    }

    public double время() { return время; }
    public double скорость() { return скорость; }
    public boolean на_паузе() { return пауза; }
    public boolean в_переходе() { return следующий != null; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public КлипСкелета текущий_клип() { return текущий; }

    public void скорость(double новаяСкорость) {
        if (!Double.isFinite(новаяСкорость) || новаяСкорость < 0.0) {
            throw new IllegalArgumentException("Скорость воспроизведения должна быть >= 0");
        }
        this.скорость = новаяСкорость;
    }

    public void пауза() { this.пауза = true; }
    public void продолжить() { this.пауза = false; }

    public void перемотать(double новоеВремя) {
        this.время = текущий.нормализовать_время(новоеВремя);
    }

    /** Мгновенно или плавно переходит к новому клипу за заданное время смешивания. */
    public void перейти_к(КлипСкелета новыйКлип, double времяПерехода) {
        Objects.requireNonNull(новыйКлип, "новыйКлип");
        if (!Double.isFinite(времяПерехода) || времяПерехода < 0.0) {
            throw new IllegalArgumentException("Время перехода должно быть >= 0");
        }
        if (времяПерехода <= 1e-9) {
            this.текущий = новыйКлип;
            this.время = 0.0;
            this.следующий = null;
            this.длительностьПерехода = 0.0;
            this.прогрессПерехода = 0.0;
        } else {
            this.следующий = новыйКлип;
            this.следующееВремя = 0.0;
            this.длительностьПерехода = времяПерехода;
            this.прогрессПерехода = 0.0;
        }
    }

    /** Продвигает таймер на дтСекунды и применяет вычисленную позу к скелету. */
    public void обновить(double дтСекунды, Скелет скелет) {
        if (!Double.isFinite(дтСекунды) || дтСекунды < 0.0) {
            throw new IllegalArgumentException("Шаг времени должен быть >= 0");
        }
        Objects.requireNonNull(скелет, "скелет");
        if (!пауза && дтСекунды > 0.0) {
            double scaledDt = дтСекунды * скорость;
            время = текущий.нормализовать_время(время + scaledDt);
            if (следующий != null) {
                следующееВремя = следующий.нормализовать_время(следующееВремя + scaledDt);
                прогрессПерехода += дтСекунды;
                if (прогрессПерехода >= длительностьПерехода) {
                    текущий = следующий;
                    время = следующееВремя;
                    следующий = null;
                    длительностьПерехода = 0.0;
                    прогрессПерехода = 0.0;
                }
            }
        }
        применить_к(скелет);
    }

    public void применить_к(Скелет скелет) {
        Objects.requireNonNull(скелет, "скелет");
        Map<String, ПозаКости> a = текущий.вычислить(время);
        if (следующий == null) {
            скелет.применить_позы(a);
            return;
        }
        double blend = Math.max(0.0, Math.min(1.0, прогрессПерехода / длительностьПерехода));
        Map<String, ПозаКости> b = следующий.вычислить(следующееВремя);
        Map<String, ПозаКости> mixed = new LinkedHashMap<>();
        for (String name : скелет.имена_костей()) {
            ПозаКости pa = a.getOrDefault(name, ПозаКости.покой());
            ПозаКости pb = b.getOrDefault(name, ПозаКости.покой());
            mixed.put(name, ПозаКости.интерполировать(pa, pb, blend));
        }
        скелет.применить_позы(mixed);
    }
}
