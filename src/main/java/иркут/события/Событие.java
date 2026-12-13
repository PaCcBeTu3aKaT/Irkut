package иркут.события;

import иркут.рантайм.IrkutMetadata;

/**
 * Контракт события, публикуемого через {@link ШинаСобытий}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.события")
public interface Событие {
    default boolean отменяемое() { return false; }
    default boolean отменено() { return false; }
    default void отменить() {}
}
