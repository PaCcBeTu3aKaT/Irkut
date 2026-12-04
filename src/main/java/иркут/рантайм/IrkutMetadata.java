package иркут.рантайм;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Компактные метаданные компилятора Иркут 2.0, сохраняемые в .class
 * для раздельной компиляции библиотек без запуска инициализаторов.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
public @interface IrkutMetadata {
    int schemaVersion() default 1;
    String compilerVersion() default "2.0.0";
    String module() default "";
    boolean moduleInternal() default false;
    String nullability() default "";
    String properties() default "";
    String defaultParameters() default "";
    String layout() default "auto";
}
