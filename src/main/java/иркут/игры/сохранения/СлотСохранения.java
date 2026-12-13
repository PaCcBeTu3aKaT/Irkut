package иркут.игры.сохранения;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Именованный слот сохранения с атомарной записью и резервной копией.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сохранения")
public final class СлотСохранения {
    private final String name;
    private final Path file;

    public СлотСохранения(String имя, Path файл) {
        this.name = Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя слота сохранения");
        }
        this.file = Objects.requireNonNull(файл, "файл").toAbsolutePath().normalize();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Path путь() { return file; }

    public boolean существует() {
        return Files.isRegularFile(file);
    }

    public boolean есть_резервная_копия() {
        return Files.isRegularFile(backupPath());
    }

    private Path backupPath() {
        return file.resolveSibling(file.getFileName().toString() + ".bak");
    }

    private Path tempPath() {
        return file.resolveSibling(file.getFileName().toString() + ".tmp");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void записать(ДанныеСохранения данные) throws IOException {
        Objects.requireNonNull(данные, "данные");
        byte[] bytes = данные.в_байты();
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = tempPath();
        Files.write(tmp, bytes);
        if (Files.isRegularFile(file)) {
            byte[] existing = Files.readAllBytes(file);
            if (ДанныеСохранения.проверить_целостность(existing)) {
                Files.copy(file, backupPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException fallback) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ДанныеСохранения прочитать() throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("Файл сохранения не найден: " + file);
        }
        return ДанныеСохранения.из_байтов(Files.readAllBytes(file));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ДанныеСохранения прочитать_или_резервную() throws IOException {
        try {
            return прочитать();
        } catch (IOException primaryError) {
            Path bak = backupPath();
            if (!Files.isRegularFile(bak)) {
                throw primaryError;
            }
            return ДанныеСохранения.из_байтов(Files.readAllBytes(bak));
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СведенияСохранения сведения() throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("Файл сохранения не найден: " + file);
        }
        byte[] bytes = Files.readAllBytes(file);
        try {
            ДанныеСохранения data = ДанныеСохранения.из_байтов(bytes);
            return new СведенияСохранения(name, data.название(), data.версия(), data.метка_времени(), bytes.length, true);
        } catch (IOException invalid) {
            return new СведенияСохранения(name, "", 0, 0L, bytes.length, false);
        }
    }

    public boolean удалить() throws IOException {
        boolean removedMain = Files.deleteIfExists(file);
        boolean removedBak = Files.deleteIfExists(backupPath());
        Files.deleteIfExists(tempPath());
        return removedMain || removedBak;
    }
}
