package иркут.сеть;

import иркут.рантайм.IrkutMetadata;

/**
 * HTTP-метод запроса.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public enum МетодHttp {
    GET,
    POST,
    PUT,
    DELETE,
    PATCH,
    HEAD,
    OPTIONS
}
