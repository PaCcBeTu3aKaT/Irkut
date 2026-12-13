package иркут.приложения;

import иркут.рантайм.IrkutMetadata;
/** Состояние фоновой задачи; запрос отмены не равен завершению потока. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public enum СостояниеФоновойЗадачи { РАБОТАЕТ, ОТМЕНЯЕТСЯ, ЗАВЕРШЕНА, ОТМЕНЕНА, ОШИБКА }
