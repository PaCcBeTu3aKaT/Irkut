package иркут.веб;

import иркут.данные.УзелДанных;
import иркут.диагностика.Журнал;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Промежуточный обработчик (middleware) для перехвата и дополнения HTTP-запросов и ответов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
@FunctionalInterface
public interface ПосредникВеб {
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    void применить(КонтекстЗапроса контекст, ОбработчикВеб дальше) throws Exception;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ПосредникВеб междоменный(String разрешённый_источник) {
        Objects.requireNonNull(разрешённый_источник, "разрешённый_источник");
        return (контекст, дальше) -> {
            контекст.заголовок_ответа("Access-Control-Allow-Origin", разрешённый_источник);
            контекст.заголовок_ответа("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
            контекст.заголовок_ответа("Access-Control-Allow-Headers", "Content-Type, Authorization");
            if ("OPTIONS".equalsIgnoreCase(контекст.метод())) {
                контекст.ответить_байтами(204, new byte[0]);
                return;
            }
            дальше.обработать(контекст);
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    static ПосредникВеб перехват_ошибок(boolean показывать_подробности) {
        return (контекст, дальше) -> {
            try {
                дальше.обработать(контекст);
            } catch (Throwable ошибка) {
                if (!контекст.отправлено()) {
                    String msg = показывать_подробности && ошибка.getMessage() != null
                            ? ошибка.getMessage()
                            : "Внутренняя ошибка сервера";
                    контекст.ответить_json(500, УзелДанных.объект().установить("ошибка", msg));
                }
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ПосредникВеб журналирование(Журнал журнал) {
        Objects.requireNonNull(журнал, "журнал");
        return (контекст, дальше) -> {
            long t0 = System.nanoTime();
            try {
                дальше.обработать(контекст);
            } finally {
                long ms = Math.max(0L, (System.nanoTime() - t0) / 1_000_000L);
                журнал.инфо("{} {} -> {} ({} мс)", контекст.метод(), контекст.путь(), контекст.код_ответа(), ms);
            }
        };
    }
}
