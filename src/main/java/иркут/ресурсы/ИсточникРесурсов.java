package иркут.ресурсы;

import иркут.рантайм.IrkutMetadata;
import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Абстрактный источник байтовых и текстовых ресурсов (каталог, classpath, память, составной слой).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public interface ИсточникРесурсов {
    boolean существует(String путь);
    InputStream открыть_поток(String путь) throws IOException;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    default byte[] читать_байты(String путь) throws IOException {
        try (InputStream in = открыть_поток(путь)) {
            return in.readAllBytes();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    default String читать_текст(String путь) throws IOException {
        return new String(читать_байты(путь), StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static String нормализовать_путь(String путь) {
        Objects.requireNonNull(путь, "путь");
        String norm = путь.replace('\\', '/').trim();
        while (norm.startsWith("/")) {
            norm = norm.substring(1);
        }
        if (norm.isEmpty()) {
            throw new IllegalArgumentException("Пустой путь ресурса");
        }
        String[] parts = norm.split("/");
        List<String> clean = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..") || part.contains("\0")) {
                throw new IllegalArgumentException("Небезопасный путь ресурса: " + путь);
            }
            clean.add(part);
        }
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Пустой путь ресурса: " + путь);
        }
        return String.join("/", clean);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов из_каталога(Path каталог) {
        Path root = Objects.requireNonNull(каталог, "каталог").toAbsolutePath().normalize();
        return new ИсточникРесурсов() {
            private Path resolve(String path) {
                String clean = нормализовать_путь(path);
                Path resolved = root.resolve(clean).normalize();
                if (!resolved.startsWith(root)) {
                    throw new IllegalArgumentException("Выход за пределы каталога ресурсов: " + path);
                }
                return resolved;
            }

            @Override
            public boolean существует(String путь) {
                return Files.isRegularFile(resolve(путь));
            }

            @Override
            public InputStream открыть_поток(String путь) throws IOException {
                Path target = resolve(путь);
                if (!Files.isRegularFile(target)) {
                    throw new FileNotFoundException("Ресурс не найден: " + путь);
                }
                return Files.newInputStream(target);
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов из_класса(ClassLoader загрузчик, String префикс) {
        Objects.requireNonNull(загрузчик, "загрузчик");
        String rawPrefix = Objects.requireNonNull(префикс, "префикс").replace('\\', '/').trim();
        while (rawPrefix.startsWith("/")) rawPrefix = rawPrefix.substring(1);
        while (rawPrefix.endsWith("/")) rawPrefix = rawPrefix.substring(0, rawPrefix.length() - 1);
        String prefix = rawPrefix;
        return new ИсточникРесурсов() {
            private String fullName(String path) {
                String clean = нормализовать_путь(path);
                return prefix.isEmpty() ? clean : prefix + "/" + clean;
            }

            @Override
            public boolean существует(String путь) {
                return загрузчик.getResource(fullName(путь)) != null;
            }

            @Override
            public InputStream открыть_поток(String путь) throws IOException {
                String resName = fullName(путь);
                InputStream in = загрузчик.getResourceAsStream(resName);
                if (in == null) {
                    throw new FileNotFoundException("Ресурс classpath не найден: " + resName);
                }
                return in;
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов один_текст(String путь, String текст) {
        Objects.requireNonNull(текст, "текст");
        return из_памяти(Map.of(нормализовать_путь(путь), текст.getBytes(StandardCharsets.UTF_8)));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов из_текстов(Map<String, String> ресурсы) {
        Objects.requireNonNull(ресурсы, "ресурсы");
        Map<String, byte[]> store = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : ресурсы.entrySet()) {
            String key = нормализовать_путь(e.getKey());
            store.put(key, Objects.requireNonNull(e.getValue(), "текст").getBytes(StandardCharsets.UTF_8));
        }
        return из_памяти(store);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов из_памяти(Map<String, byte[]> ресурсы) {
        Objects.requireNonNull(ресурсы, "ресурсы");
        Map<String, byte[]> store = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> e : ресурсы.entrySet()) {
            String key = нормализовать_путь(e.getKey());
            store.put(key, Objects.requireNonNull(e.getValue(), "байты").clone());
        }
        return new ИсточникРесурсов() {
            @Override
            public boolean существует(String путь) {
                return store.containsKey(нормализовать_путь(путь));
            }

            @Override
            public InputStream открыть_поток(String путь) throws IOException {
                String key = нормализовать_путь(путь);
                byte[] data = store.get(key);
                if (data == null) {
                    throw new FileNotFoundException("Ресурс в памяти не найден: " + key);
                }
                return new ByteArrayInputStream(data);
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static ИсточникРесурсов составной(List<? extends ИсточникРесурсов> источники) {
        Objects.requireNonNull(источники, "источники");
        List<ИсточникРесурсов> layers = List.copyOf(источники);
        return new ИсточникРесурсов() {
            @Override
            public boolean существует(String путь) {
                String clean = нормализовать_путь(путь);
                for (ИсточникРесурсов src : layers) {
                    if (src.существует(clean)) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public InputStream открыть_поток(String путь) throws IOException {
                String clean = нормализовать_путь(путь);
                for (ИсточникРесурсов src : layers) {
                    if (src.существует(clean)) {
                        return src.открыть_поток(clean);
                    }
                }
                throw new FileNotFoundException("Ресурс не найден ни в одном источнике: " + clean);
            }
        };
    }
}
