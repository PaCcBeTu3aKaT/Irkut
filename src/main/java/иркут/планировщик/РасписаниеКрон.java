package иркут.планировщик;

import иркут.рантайм.IrkutMetadata;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.BitSet;
import java.util.Objects;

/**
 * Разбор и расчёт 5-полевых cron-выражений ({@code минуты часы день месяц день_недели}).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.планировщик")
public final class РасписаниеКрон {
    private final String expr;
    private final BitSet minutes;
    private final BitSet hours;
    private final BitSet daysOfMonth;
    private final BitSet months;
    private final BitSet daysOfWeek;
    private final boolean domWildcard;
    private final boolean dowWildcard;

    private РасписаниеКрон(
            String expr,
            BitSet minutes, BitSet hours,
            BitSet daysOfMonth, boolean domWildcard,
            BitSet months,
            BitSet daysOfWeek, boolean dowWildcard) {
        this.expr = expr;
        this.minutes = minutes;
        this.hours = hours;
        this.daysOfMonth = daysOfMonth;
        this.domWildcard = domWildcard;
        this.months = months;
        this.daysOfWeek = daysOfWeek;
        this.dowWildcard = dowWildcard;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РасписаниеКрон разобрать(String выражение) {
        Objects.requireNonNull(выражение, "выражение");
        String norm = выражение.trim().replaceAll("\\s+", " ");
        String[] parts = norm.split(" ");
        if (parts.length != 5) {
            throw new IllegalArgumentException("Cron-выражение должно содержать 5 полей: " + выражение);
        }
        BitSet min = parseField(parts[0], 0, 59, false);
        BitSet hr = parseField(parts[1], 0, 23, false);
        BitSet dom = parseField(parts[2], 1, 31, false);
        BitSet mon = parseField(parts[3], 1, 12, false);
        BitSet dow = parseField(parts[4], 0, 7, true);
        return new РасписаниеКрон(norm, min, hr, dom, "*".equals(parts[2]), mon, dow, "*".equals(parts[4]));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String выражение() {
        return expr;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean соответствует(LocalDateTime время) {
        Objects.requireNonNull(время, "время");
        if (!minutes.get(время.getMinute()) || !hours.get(время.getHour()) || !months.get(время.getMonthValue())) {
            return false;
        }
        int dom = время.getDayOfMonth();
        int dow = время.getDayOfWeek().getValue() % 7; // Вс=0, Пн=1..Сб=6
        if (domWildcard && dowWildcard) return true;
        if (domWildcard) return daysOfWeek.get(dow);
        if (dowWildcard) return daysOfMonth.get(dom);
        return daysOfMonth.get(dom) || daysOfWeek.get(dow);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public LocalDateTime следующий_запуск(LocalDateTime после) {
        Objects.requireNonNull(после, "после");
        if (!после.isBefore(LocalDateTime.MAX.truncatedTo(ChronoUnit.MINUTES)))
            throw new IllegalStateException("Достигнут предел диапазона дат");
        LocalDateTime cursor = после.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);
        LocalDateTime limit = cursor.getYear() > LocalDateTime.MAX.getYear() - 400
                ? LocalDateTime.MAX : cursor.plusYears(400);
        while (cursor.isBefore(limit)) {
            if (!months.get(cursor.getMonthValue())) {
                if (cursor.getYear() == LocalDateTime.MAX.getYear() && cursor.getMonthValue() == 12) break;
                cursor = cursor.withDayOfMonth(1).withHour(0).withMinute(0).plusMonths(1);
                continue;
            }
            int dom = cursor.getDayOfMonth();
            int dow = cursor.getDayOfWeek().getValue() % 7;
            boolean dayOk = (domWildcard && dowWildcard)
                    || (domWildcard && daysOfWeek.get(dow))
                    || (dowWildcard && daysOfMonth.get(dom))
                    || (!domWildcard && !dowWildcard && (daysOfMonth.get(dom) || daysOfWeek.get(dow)));
            if (!dayOk) {
                if (cursor.toLocalDate().equals(java.time.LocalDate.MAX)) break;
                cursor = cursor.plusDays(1).withHour(0).withMinute(0);
                continue;
            }
            if (!hours.get(cursor.getHour())) {
                if (cursor.toLocalDate().equals(java.time.LocalDate.MAX) && cursor.getHour() == 23) break;
                cursor = cursor.plusHours(1).withMinute(0);
                continue;
            }
            if (!minutes.get(cursor.getMinute())) {
                if (cursor.toLocalDate().equals(java.time.LocalDate.MAX) && cursor.getHour() == 23 && cursor.getMinute() == 59) break;
                cursor = cursor.plusMinutes(1);
                continue;
            }
            return cursor;
        }
        throw new IllegalStateException("Для выражения '" + expr + "' не найдено срабатывания в пределах полного 400-летнего григорианского цикла или диапазона дат");
    }

    private static BitSet parseField(String spec, int min, int max, boolean mapSevenToZero) {
        BitSet bits = new BitSet(max + 1);
        for (String token : spec.split(",", -1)) {
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Пустой элемент поля cron: " + spec);
            }
            String[] stepParts = token.split("/", -1);
            if (stepParts.length > 2) {
                throw new IllegalArgumentException("Некорректный шаг cron: " + token);
            }
            int step = stepParts.length == 2 ? Integer.parseInt(stepParts[1]) : 1;
            if (step < 1) {
                throw new IllegalArgumentException("Шаг cron >= 1: " + token);
            }
            String rangePart = stepParts[0];
            int start;
            int end;
            if ("*".equals(rangePart)) {
                start = min;
                end = mapSevenToZero ? 6 : max;
            } else if (rangePart.contains("-")) {
                String[] bounds = rangePart.split("-", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("Некорректный диапазон cron: " + token);
                }
                start = Integer.parseInt(bounds[0]);
                end = Integer.parseInt(bounds[1]);
                if (start < min || end > max || start > end) {
                    throw new IllegalArgumentException("Диапазон вне границ [" + min + "," + max + "]: " + token);
                }
            } else {
                start = Integer.parseInt(rangePart);
                if (start < min || start > max) {
                    throw new IllegalArgumentException("Значение вне границ [" + min + "," + max + "]: " + token);
                }
                end = stepParts.length == 2 ? max : start;
            }
            for (int v = start; v <= end;) {
                bits.set(mapSevenToZero && v == 7 ? 0 : v);
                if (step > end - v) break;
                v += step;
            }
        }
        return bits;
    }
}
