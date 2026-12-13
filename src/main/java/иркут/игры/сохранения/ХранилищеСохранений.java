package иркут.игры.сохранения;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Каталог управления игровыми сохранениями по именам слотов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сохранения")
public final class ХранилищеСохранений {
    private static final String EXTENSION = ".irksave";
    private final Path directory;

    public ХранилищеСохранений(String каталог) {
        this(Path.of(Objects.requireNonNull(каталог, "каталог")));
    }

    public ХранилищеСохранений(Path каталог) {
        this.directory = Objects.requireNonNull(каталог, "каталог").toAbsolutePath().normalize();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Path каталог() { return directory; }

    private static String validateSlotName(String name) {
        Objects.requireNonNull(name, "имя");
        if (name.isBlank() || name.contains("..") || name.contains("/") || name.contains("\\") || name.contains(":")) {
            throw new IllegalArgumentException("Недопустимое имя слота сохранения: " + name);
        }
        return name;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СлотСохранения слот(String имя) {
        String valid = validateSlotName(имя);
        return new СлотСохранения(valid, directory.resolve(valid + EXTENSION));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean существует(String имя) {
        return слот(имя).существует();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void сохранить(String имя, ДанныеСохранения данные) throws IOException {
        слот(имя).записать(данные);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ДанныеСохранения загрузить(String имя) throws IOException {
        return слот(имя).прочитать();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean удалить(String имя) throws IOException {
        return слот(имя).удалить();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<СведенияСохранения> список() throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<СведенияСохранения> result = new ArrayList<>();
        try (var stream = Files.list(directory)) {
            List<Path> files = stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(EXTENSION))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
            for (Path path : files) {
                String fileName = path.getFileName().toString();
                String slotName = fileName.substring(0, fileName.length() - EXTENSION.length());
                result.add(new СлотСохранения(slotName, path).сведения());
            }
        }
        return List.copyOf(result);
    }
}
