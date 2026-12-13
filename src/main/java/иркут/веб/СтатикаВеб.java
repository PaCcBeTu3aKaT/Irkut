package иркут.веб;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.channels.Channels;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;

/**
 * Раздача статических файлов из локального каталога с защитой от выхода за пределы корня (path traversal).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
public final class СтатикаВеб {
    private final Path root;
    private final Map<Path, byte[]> snapshot;
    private volatile String indexFile = "index.html";
    private static final int MAX_BYTES = 64 * 1024 * 1024;

    private СтатикаВеб(Path root) {
        this(root, null);
    }

    private СтатикаВеб(Path root, Map<Path, byte[]> snapshot) {
        this.root = root.toAbsolutePath().normalize();
        this.snapshot = snapshot;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СтатикаВеб из_каталога(Path каталог) {
        Objects.requireNonNull(каталог, "каталог");
        Path abs = каталог.toAbsolutePath().normalize();
        if (!Files.isDirectory(abs)) {
            throw new IllegalArgumentException("Каталог статики не найден: " + abs);
        }
        try { return new СтатикаВеб(abs.toRealPath()); }
        catch (IOException e) { throw new IllegalArgumentException("Невозможно разрешить каталог статики", e); }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СтатикаВеб из_снимка(Path доверенный_каталог) throws IOException {
        Path base = Objects.requireNonNull(доверенный_каталог, "каталог").toRealPath();
        if (!Files.isDirectory(base)) throw new IllegalArgumentException("Нужен каталог");
        Map<Path, byte[]> data = new HashMap<>();
        long size = 0;
        try (var walk = Files.walk(base, 64)) {
            var paths = walk.iterator();
            while (paths.hasNext()) {
                Path file = paths.next();
                BasicFileAttributes attr = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (!file.toRealPath().equals(file.toAbsolutePath().normalize()) || attr.isSymbolicLink())
                    throw new IOException("Ссылки и перенаправления в снимке запрещены: " + file);
                if (attr.isDirectory()) {
                    if (!file.equals(base) && base.relativize(file).getNameCount()>=64) throw new IOException("Слишком глубокий каталог");
                    continue;
                }
                if (!attr.isRegularFile()) throw new IOException("Неподдерживаемый файл в снимке: " + file);
                if (data.size() >= 10000 || attr.size() > MAX_BYTES-size) throw new IOException("Превышен бюджет снимка");
                byte[] bytes;
                try (var in=Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    bytes=in.readNBytes((int)(MAX_BYTES-size)+1);
                }
                if (bytes.length > MAX_BYTES-size) throw new IOException("Превышен бюджет снимка");
                if (!file.toRealPath().equals(file.toAbsolutePath().normalize())) throw new IOException("Каталог снимка изменился");
                size+=bytes.length;data.put(base.relativize(file),bytes);
            }
        }
        return new СтатикаВеб(base, Map.copyOf(data));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СтатикаВеб индексный_файл(String имя) {
        Objects.requireNonNull(имя, "имя");
        if (!имя.isEmpty() && (имя.equals(".") || имя.equals("..") || имя.contains("/") || имя.contains("\\") || имя.contains(":")))
            throw new IllegalArgumentException("Индекс должен быть именем файла");
        if (!имя.isEmpty()) { Path p = root.getFileSystem().getPath(имя); if (p.isAbsolute() || p.getNameCount()!=1) throw new IllegalArgumentException("Некорректный индекс"); }
        this.indexFile = имя;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбработчикВеб обработчик() {
        return контекст -> {
            String rel = контекст.есть_параметр("путь") ? контекст.параметр("путь") : контекст.путь();
            отдать(контекст, rel);
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean отдать(КонтекстЗапроса контекст, String относительный_путь) throws IOException {
        Objects.requireNonNull(контекст, "контекст");
        Objects.requireNonNull(относительный_путь, "относительный_путь");
        String clean = относительный_путь.replace('\\', '/');
        while (clean.startsWith("/")) clean = clean.substring(1);
        Path rel;
        try {
            if (clean.indexOf(':') >= 0 || clean.length()>8192) return forbidden(контекст);
            rel = root.getFileSystem().getPath(clean);
            for (Path part : rel) if (part.toString().equals("..")) return forbidden(контекст);
            rel = rel.normalize();
            if (rel.isAbsolute() || rel.getNameCount()>64) return forbidden(контекст);
        } catch (InvalidPathException e) { return forbidden(контекст); }
        if (snapshot != null) {
            Path name = rel;
            byte[] data = snapshot.get(name);
            String idx = indexFile;
            if (data == null && !idx.isEmpty()) { name=rel.resolve(idx); data=snapshot.get(name); }
            if (data == null) return false;
            контекст.заголовок_ответа("Content-Type", определить_тип(name.getFileName().toString()));
            контекст.ответить_байтами(200, data.clone());
            return true;
        }
        try (DirectoryStream<Path> start = Files.newDirectoryStream(root.getRoot())) {
            if (!(start instanceof SecureDirectoryStream<Path> secure)) {
                контекст.ответить(503, "Файловая система не поддерживает безопасную раздачу статики");
                return true;
            }
            return openRoot(secure, 0, rel, контекст);
        } catch (NoSuchFileException e) { return false; }
        catch (FileSystemException e) { return forbidden(контекст); }
    }

    private boolean openRoot(SecureDirectoryStream<Path> dir, int i, Path rel, КонтекстЗапроса ctx) throws IOException {
        if (i == root.getNameCount()) return serve(dir, rel, 0, ctx);
        try (SecureDirectoryStream<Path> next = dir.newDirectoryStream(root.getName(i), LinkOption.NOFOLLOW_LINKS)) {
            return openRoot(next, i + 1, rel, ctx);
        }
    }

    private boolean serve(SecureDirectoryStream<Path> dir, Path rel, int i, КонтекстЗапроса ctx) throws IOException {
        if (rel.toString().isEmpty()) return index(dir, ctx);
        Path name = rel.getName(i);
        BasicFileAttributes attr = attributes(dir, name);
        if (attr.isSymbolicLink()) return forbidden(ctx);
        if (attr.isDirectory()) {
            try (SecureDirectoryStream<Path> next = dir.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
                return i + 1 == rel.getNameCount() ? index(next, ctx) : serve(next, rel, i + 1, ctx);
            }
        }
        if (i + 1 != rel.getNameCount()) return false;
        return file(dir, name, attr, ctx);
    }

    private boolean index(SecureDirectoryStream<Path> dir, КонтекстЗапроса ctx) throws IOException {
        String current = indexFile;
        if (current.isEmpty()) return false;
        Path name = root.getFileSystem().getPath(current);
        return file(dir, name, attributes(dir, name), ctx);
    }

    private static BasicFileAttributes attributes(SecureDirectoryStream<Path> dir, Path name) throws IOException {
        return dir.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).readAttributes();
    }

    private boolean file(SecureDirectoryStream<Path> dir, Path name, BasicFileAttributes attr, КонтекстЗапроса ctx) throws IOException {
        if (attr.isSymbolicLink()) return forbidden(ctx);
        if (!attr.isRegularFile()) return false;
        if (attr.size() > MAX_BYTES) { ctx.ответить(413, "Файл слишком большой"); return true; }
        byte[] bytes;
        java.nio.channels.SeekableByteChannel opened;
        try { opened = dir.newByteChannel(name, Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)); }
        catch (NoSuchFileException e) { return false; }
        catch (IOException e) { return forbidden(ctx); }
        try (var channel = opened; var in = Channels.newInputStream(channel)) {
            bytes = in.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length > MAX_BYTES) { ctx.ответить(413, "Файл слишком большой"); return true; }
        ctx.заголовок_ответа("Content-Type", определить_тип(name.toString()));
        ctx.ответить_байтами(200, bytes);
        return true;
    }

    private static boolean forbidden(КонтекстЗапроса ctx) throws IOException {
        ctx.ответить(403, "Доступ запрещён");
        return true;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String определить_тип(String имя_файла) {
        String lower = Objects.requireNonNull(имя_файла, "имя_файла").toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return "text/html; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".txt") || lower.endsWith(".md")) return "text/plain; charset=utf-8";
        if (lower.endsWith(".wasm")) return "application/wasm";
        return "application/octet-stream";
    }
}
