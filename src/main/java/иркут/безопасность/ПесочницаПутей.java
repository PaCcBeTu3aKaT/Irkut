package иркут.безопасность;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayInputStream;
import java.nio.channels.Channels;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Контролируемая файловая песочница: пресекает обход каталогов (path traversal, ".."),
 * нулевые байты, альтернативные потоки NTFS и выход символических ссылок за пределы корня.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.безопасность")
public final class ПесочницаПутей {
    private final Path корень;
    private final Path реальныйКорень;
    private final boolean доверенный;

    private ПесочницаПутей(Path корень, boolean доверенный) throws IOException {
        this.доверенный = доверенный;
        Objects.requireNonNull(корень, "корень");
        Path abs = корень.toAbsolutePath().normalize();
        if (Files.exists(abs, LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(abs)) {
            throw new IOException("Корневой каталог песочницы не может быть символической ссылкой");
        }
        // The parent and its ancestors are a trusted administrative boundary.
        Files.createDirectories(abs);
        if (Files.isSymbolicLink(abs)) throw new IOException("Корень является ссылкой");
        this.корень = abs;
        this.реальныйКорень = abs.toRealPath();
        if (abs.getParent() == null || !реальныйКорень.equals(abs.getParent().toRealPath().resolve(abs.getFileName())))
            throw new IOException("Корень не является обычным каталогом доверенного родителя");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПесочницаПутей открыть(Path корень) throws IOException {
        return new ПесочницаПутей(корень, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПесочницаПутей открыть(String путь) throws IOException {
        return открыть(Path.of(Objects.requireNonNull(путь, "путь")));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПесочницаПутей открыть_доверенную(Path корень) throws IOException {
        return new ПесочницаПутей(корень, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПесочницаПутей открыть_доверенную(String путь) throws IOException {
        return открыть_доверенную(Path.of(Objects.requireNonNull(путь, "путь")));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Path корень() { return реальныйКорень; }

    /**
     * Безопасно разрешает относительный путь внутри корня. Бросает SecurityException/IllegalArgumentException
     * при попытке выхода за границы корня, символических ссылках или опасных конструкциях ОС.
     */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Path разрешить(String относительный) throws IOException {
        Objects.requireNonNull(относительный, "относительный");
        if (Files.isSymbolicLink(корень) || !корень.toRealPath().equals(реальныйКорень)) throw new IOException("Корень песочницы изменён");
        if (относительный.indexOf('\0') >= 0) throw new SecurityException("Нулевой байт в пути");
        String normStr = относительный.replace('\\', '/');
        if (normStr.startsWith("/") || (normStr.length() >= 2 && Character.isLetter(normStr.charAt(0)) && normStr.charAt(1) == ':')) {
            throw new SecurityException("Абсолютный путь запрещён в песочнице: " + относительный);
        }
        if (normStr.contains(":")) throw new SecurityException("Потоки/двоеточие запрещены в имени пути: " + относительный);

        for (String segment : normStr.split("/", -1)) ПолитикаФайлов.проверить_сегмент_имени(segment);
        Path candidate = корень.resolve(normStr).normalize();
        if (!candidate.startsWith(корень)) {
            throw new SecurityException("Обход корня песочницы запрещён: " + относительный);
        }
        // Проверяем все существующие сегменты на символические ссылки и реальный корень
        Path check = реальныйКорень;
        Path rel = корень.relativize(candidate);
        for (Path seg : rel) {
            String segName = seg.toString();
            if (segName.isEmpty() || ".".equals(segName)) continue;
            ПолитикаФайлов.проверить_сегмент_имени(segName);
            check = check.resolve(segName);
            if (Files.exists(check, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.isSymbolicLink(check)) {
                    throw new SecurityException("Символическая ссылка запрещена внутри песочницы: " + segName);
                }
                Path realSeg = check.toRealPath();
                if (!realSeg.startsWith(реальныйКорень)) {
                    throw new SecurityException("Выход за пределы реального корня песочницы");
                }
            }
        }
        if (Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
            Path realTarget = candidate.toRealPath();
            if (!realTarget.startsWith(реальныйКорень)) {
                throw new SecurityException("Реальный путь выходит за пределы песочницы");
            }
            return realTarget;
        }
        return candidate;
    }

    private Path relative(String name) {
        return реальныйКорень.relativize(ПолитикаФайлов.проверить_запись_архива(реальныйКорень, name));
    }

    private SecureDirectoryStream<Path> openRoot() throws IOException {
        Path parent = реальныйКорень.getParent();
        if (parent == null) throw new IOException("Корень файловой системы не поддерживается");
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(parent)) {
            if (!(ds instanceof SecureDirectoryStream<Path> secure))
                throw new IOException("Защищённые операции каталогов недоступны на этой файловой системе");
            return secure.newDirectoryStream(реальныйКорень.getFileName(), LinkOption.NOFOLLOW_LINKS);
        }
    }

    private SecureDirectoryStream<Path> openChild(SecureDirectoryStream<Path> dir, Path name, boolean create) throws IOException {
        try { return dir.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS); }
        catch (NoSuchFileException ex) {
            if (!create) throw ex;
            // Java has no mkdirat. Stage an empty directory in the trusted parent on the same filesystem,
            // then move it relative to the already-open destination directory descriptor.
            Path parent = реальныйКорень.getParent();
            Path temp = Files.createTempDirectory(parent, ".irk-dir-");
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(parent)) {
                if (!(ds instanceof SecureDirectoryStream<Path> secure)) throw new IOException("Нет защищённого каталога");
                try { secure.move(temp.getFileName(), dir, name); }
                catch (FileAlreadyExistsException ignored) { }
                return dir.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS);
            } finally { Files.deleteIfExists(temp); }
        }
    }

    private SecureDirectoryStream<Path> openDirectory(Path path, boolean create) throws IOException {
        SecureDirectoryStream<Path> dir = openRoot();
        try {
            if (path != null) for (Path seg : path) {
                SecureDirectoryStream<Path> next = openChild(dir, seg, create);
                dir.close(); dir = next;
            }
            return dir;
        } catch (IOException | RuntimeException e) { dir.close(); throw e; }
    }

    private static void regular(SecureDirectoryStream<Path> dir, Path name, boolean missingOk) throws IOException {
        try {
            BasicFileAttributes a = dir.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).readAttributes();
            if (!a.isRegularFile()) throw new IOException("Ожидался обычный файл без ссылок: " + name);
        } catch (NoSuchFileException e) { if (!missingOk) throw e; }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public byte[] прочитать(String относительный) throws IOException {
        Path rel = relative(относительный);
        if (доверенный) {
            Path file = разрешить(rel.toString());
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Ожидался обычный файл");
            try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) { return in.readAllBytes(); }
        }
        try (var dir = openDirectory(rel.getParent(), false)) {
            regular(dir, rel.getFileName(), false);
            try (var ch = dir.newByteChannel(rel.getFileName(), Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS));
                 var in = Channels.newInputStream(ch)) { return in.readAllBytes(); }
        }
    }

    public void записать(String относительный, byte[] данные) throws IOException {
        Objects.requireNonNull(данные, "данные");
        записать_поток(относительный, new ByteArrayInputStream(данные), данные.length, -1);
    }

    public void создать_каталог(String относительный) throws IOException {
        Path rel = relative(относительный);
        if (доверенный) { Files.createDirectories(разрешить(rel.toString())); разрешить(rel.toString()); return; }
        try (var dir = openDirectory(rel, true)) { }
    }

    // Exact length and optional CRC32 are verified before atomic publication. Caller owns the stream.
    public void записать_поток(String относительный, InputStream данные, long размер, long crc32) throws IOException {
        Objects.requireNonNull(данные, "данные");
        if (размер < 0 || crc32 < -1 || crc32 > 0xffffffffL) throw new IllegalArgumentException("Некорректный размер или CRC32");
        Path rel = relative(относительный);
        if (доверенный) {
            Path file = разрешить(rel.toString());
            Files.createDirectories(file.getParent());
            file = разрешить(rel.toString());
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Ожидался обычный файл");
            Path temp = Files.createTempFile(file.getParent(), ".irk-write-", ".tmp");
            try {
                try (var out = Files.newOutputStream(temp, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) { transfer(данные, out, размер, crc32); }
                Files.move(temp, разрешить(rel.toString()), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
            return;
        }
        try (var dir = openDirectory(rel.getParent(), true)) {
            Path name = rel.getFileName();
            regular(dir, name, true);
            // Stage outside the untrusted tree, in the trusted parent, so the temporary file
            // cannot be replaced by an attacker while it is being written.
            Path parent = реальныйКорень.getParent();
            Path temp = Files.createTempFile(parent, ".irk-write-", ".tmp");
            try {
                try (var out = Files.newOutputStream(temp, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                    transfer(данные, out, размер, crc32);
                }
                regular(dir, name, true);
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(parent)) {
                    if (!(ds instanceof SecureDirectoryStream<Path> secure)) throw new IOException("Нет защищённого каталога");
                    secure.move(temp.getFileName(), dir, name);
                }
            } finally { Files.deleteIfExists(temp); }
        }
    }

    private static void transfer(InputStream данные, OutputStream out, long размер, long crc32) throws IOException {
        CRC32 crc = new CRC32(); long count = 0;
        byte[] buf = new byte[65536]; int n;
        while ((n = данные.read(buf)) != -1) {
            if (n > размер - count) throw new IOException("Превышен размер файла");
            out.write(buf, 0, n); crc.update(buf, 0, n); count += n;
        }
        if (count != размер || (crc32 >= 0 && crc.getValue() != crc32)) throw new IOException("Размер или CRC32 файла не совпадает");
    }

    private static void list(SecureDirectoryStream<Path> dir, String prefix, List<String> out, int depth) throws IOException {
        if (depth > 256) throw new IOException("Превышена глубина каталога");
        for (Path entry : dir) {
            Path name = entry.getFileName();
            try {
                var attr = dir.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).readAttributes();
                String rel = prefix + name;
                if (attr.isRegularFile()) out.add(rel);
                else if (attr.isDirectory()) try (var child = dir.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
                    list(child, rel + "/", out, depth + 1);
                }
            } catch (NoSuchFileException ignored) { }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> список_файлов() throws IOException {
        List<String> out = new ArrayList<>();
        if (!доверенный) {
            try (var dir = openRoot()) { list(dir, "", out, 0); }
            return List.copyOf(out);
        }
        try (var stream = Files.walk(реальныйКорень)) {
            for (Path p : stream.toList()) {
                if (p.equals(реальныйКорень)) continue;
                if (Files.isSymbolicLink(p)) continue;
                if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                    out.add(реальныйКорень.relativize(p).toString().replace('\\', '/'));
                }
            }
        }
        return List.copyOf(out);
    }
}
