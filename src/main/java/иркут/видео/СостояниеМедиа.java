package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public enum СостояниеМедиа { СОЗДАНО, БУФЕРИЗАЦИЯ, ВОСПРОИЗВОДИТСЯ, ПАУЗА, ПЕРЕМОТКА, ЗАВЕРШЕНО, ОШИБКА, ЗАКРЫТО }
