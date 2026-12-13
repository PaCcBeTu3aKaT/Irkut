package иркут.криптография;

import иркут.рантайм.IrkutMetadata;

/**
 * Криптографически стойкие алгоритмы хеширования.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public enum АлгоритмХеша {
    SHA256("SHA-256"),
    SHA512("SHA-512"),
    SHA3_256("SHA3-256");

    private final String jcaName;

    АлгоритмХеша(String jcaName) {
        this.jcaName = jcaName;
    }

    String jca() {
        return jcaName;
    }
}
