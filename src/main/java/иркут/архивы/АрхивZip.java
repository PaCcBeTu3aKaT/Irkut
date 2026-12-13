package иркут.архивы;

import иркут.рантайм.IrkutMetadata;
import иркут.безопасность.ПесочницаПутей;
import иркут.безопасность.ПолитикаФайлов;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Безопасная работа с ZIP-архивами (защита от Zip-Slip при распаковке).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.архивы")
public final class АрхивZip {
    private АрхивZip() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void упаковать(Path источник, Path архив) throws IOException {
        упаковать(источник, архив, УровеньСжатия.СТАНДАРТНОЕ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void упаковать(Path источник, Path архив, УровеньСжатия уровень) throws IOException {
        Path src = Objects.requireNonNull(источник, "источник").toAbsolutePath().normalize();
        Path dst = Objects.requireNonNull(архив, "архив").toAbsolutePath().normalize();
        Objects.requireNonNull(уровень, "уровень");
        if (!Files.exists(src)) {
            throw new IOException("Источник для упаковки не найден: " + src);
        }
        Path parent = dst.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(dst))) {
            zos.setLevel(уровень.level());
            if (Files.isRegularFile(src)) {
                addFile(zos, src, src.getFileName().toString());
            } else {
                try (var stream = Files.walk(src)) {
                    List<Path> paths = stream.filter(p -> !p.equals(src)).sorted().toList();
                    for (Path p : paths) {
                        String rel = src.relativize(p).toString().replace('\\', '/');
                        if (Files.isDirectory(p)) {
                            zos.putNextEntry(new ZipEntry(rel.endsWith("/") ? rel : rel + "/"));
                            zos.closeEntry();
                        } else {
                            addFile(zos, p, rel);
                        }
                    }
                }
            }
        }
    }

    private static void addFile(ZipOutputStream zos, Path file, String entryName) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        Files.copy(file, zos);
        zos.closeEntry();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void создать(Path архив, Map<String, byte[]> содержимое) throws IOException {
        Path dst = Objects.requireNonNull(архив, "архив").toAbsolutePath().normalize();
        Objects.requireNonNull(содержимое, "содержимое");
        Path parent = dst.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(dst))) {
            for (Map.Entry<String, byte[]> e : содержимое.entrySet()) {
                String name = normalizeEntryName(e.getKey());
                byte[] data = Objects.requireNonNull(e.getValue(), "байты");
                zos.putNextEntry(new ZipEntry(name));
                zos.write(data);
                zos.closeEntry();
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void создать_из_текстов(Path архив, Map<String, String> содержимое) throws IOException {
        Objects.requireNonNull(содержимое, "содержимое");
        var bytesMap = new java.util.LinkedHashMap<String, byte[]>();
        for (Map.Entry<String, String> e : содержимое.entrySet()) {
            bytesMap.put(e.getKey(), Objects.requireNonNull(e.getValue(), "текст").getBytes(StandardCharsets.UTF_8));
        }
        создать(архив, bytesMap);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void распаковать(Path архив, Path каталог) throws IOException {
        unpack(архив, каталог, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void распаковать_в_доверенный_каталог(Path архив, Path каталог) throws IOException {
        unpack(архив, каталог, true);
    }

    private static void unpack(Path архив, Path каталог, boolean trusted) throws IOException {
        Path src = Objects.requireNonNull(архив, "архив").toAbsolutePath().normalize();
        Path dst = Objects.requireNonNull(каталог, "каталог").toAbsolutePath().normalize();
        var box = trusted ? ПесочницаПутей.открыть_доверенную(dst) : ПесочницаПутей.открыть(dst);
        final long maxBytes = 1L << 30;
        long total = 0; int count = 0;
        var names = new java.util.HashSet<Path>();
        try (ZipFile zip = new ZipFile(src.toFile())) {
            // Preflight all entries before writing any file.
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (++count > 100_000) throw new IOException("Слишком много записей ZIP");
                try {
                    Path target = ПолитикаФайлов.проверить_запись_архива(dst, entry.getName());
                    if (!names.add(target)) throw new IOException("Повторная запись ZIP: " + entry.getName());
                    if (entry.getSize() < 0 || entry.getSize() > maxBytes - total) throw new IOException("Превышен общий бюджет ZIP");
                    ПолитикаФайлов.проверить_распаковку(entry.getCompressedSize(), entry.getSize(), 1000, maxBytes);
                    if (entry.isDirectory() && entry.getSize() != 0) throw new IOException("Непустая запись каталога ZIP");
                    total += entry.getSize();
                } catch (SecurityException | IllegalArgumentException ex) { throw new IOException("Небезопасная запись ZIP: " + entry.getName(), ex); }
            }
            entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (entry.isDirectory()) box.создать_каталог(name);
                else try (InputStream in = zip.getInputStream(entry)) {
                    box.записать_поток(name, in, entry.getSize(), entry.getCrc());
                }
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static List<ЗаписьАрхива> список(Path архив) throws IOException {
        Path src = Objects.requireNonNull(архив, "архив").toAbsolutePath().normalize();
        List<ЗаписьАрхива> entries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(src.toFile())) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                entries.add(new ЗаписьАрхива(e.getName(), e.getSize(), e.getCompressedSize(), e.isDirectory(), e.getTime()));
            }
        }
        return List.copyOf(entries);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] прочитать_байты(Path архив, String запись) throws IOException {
        Path src = Objects.requireNonNull(архив, "архив").toAbsolutePath().normalize();
        String name = normalizeEntryName(запись);
        try (ZipFile zip = new ZipFile(src.toFile())) {
            ZipEntry entry = zip.getEntry(name);
            if (entry == null || entry.isDirectory()) {
                throw new NoSuchElementException("Запись не найдена в архиве: " + name);
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return in.readAllBytes();
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String прочитать_текст(Path архив, String запись) throws IOException {
        return new String(прочитать_байты(архив, запись), StandardCharsets.UTF_8);
    }

    private static String normalizeEntryName(String name) {
        Objects.requireNonNull(name, "имя");
        String norm = name.replace('\\', '/').trim();
        while (norm.startsWith("/")) norm = norm.substring(1);
        if (norm.isEmpty() || norm.contains("..")) {
            throw new IllegalArgumentException("Недопустимое имя записи в архиве: " + name);
        }
        return norm;
    }
}
