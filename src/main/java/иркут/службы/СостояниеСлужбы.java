package иркут.службы;

import иркут.рантайм.IrkutMetadata;

/** Жизненное состояние управляемой службы приложения. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public enum СостояниеСлужбы {
    СОЗДАНА,
    ЗАПУСК,
    РАБОТАЕТ,
    ОСТАНОВКА,
    ОСТАНОВЛЕНА,
    СБОЙ
}
