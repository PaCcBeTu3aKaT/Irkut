package иркут.игры.физика;

import иркут.игры.Компонент;
import иркут.игры.Преобразование;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Компонент сущности, связывающий {@link ТвёрдоеТело2D} из {@link МирФизики2D} с {@link Преобразование}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class КомпонентФизики2D extends Компонент {
    private final МирФизики2D физический_мир;
    private final ТвёрдоеТело2D тело;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public КомпонентФизики2D(МирФизики2D физический_мир, ТвёрдоеТело2D тело) {
        this.физический_мир = Objects.requireNonNull(физический_мир, "физический_мир");
        this.тело = Objects.requireNonNull(тело, "тело");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public МирФизики2D физический_мир() {
        return физический_мир;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D тело() {
        return тело;
    }

    @Override
    public void при_добавлении() {
        Преобразование тр = преобразование();
        тело.позиция(тр.координата_х(), тр.координата_у());
        физический_мир.добавить(тело);
    }

    @Override
    public void при_фиксированном_обновлении(double шаг) {
        if (тело.тип() != ТипТела.СТАТИЧЕСКОЕ) {
            преобразование().положение(тело.координата_х(), тело.координата_у());
        } else {
            Преобразование тр = преобразование();
            тело.позиция(тр.координата_х(), тр.координата_у());
        }
    }

    @Override
    public void при_удалении() {
        физический_мир.удалить(тело);
    }

    public void синхронизировать_тело_из_сущности() {
        Преобразование тр = преобразование();
        тело.позиция(тр.координата_х(), тр.координата_у());
    }

    public void синхронизировать_сущность_из_тела() {
        преобразование().положение(тело.координата_х(), тело.координата_у());
    }
}
