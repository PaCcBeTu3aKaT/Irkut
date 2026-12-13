package иркут.архивы;

import иркут.рантайм.IrkutMetadata;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Сжатие и распаковка байтов, текстов и файлов в формате GZIP.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.архивы")
public final class СжатиеGzip {
    private СжатиеGzip() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] сжать(byte[] данные) throws IOException {
        Objects.requireNonNull(данные, "данные");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(данные);
        }
        return out.toByteArray();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] сжать_текст(String текст) throws IOException {
        Objects.requireNonNull(текст, "текст");
        return сжать(текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] распаковать(byte[] сжатые) throws IOException {
        Objects.requireNonNull(сжатые, "сжатые");
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(сжатые))) {
            return gz.readAllBytes();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String распаковать_текст(byte[] сжатые) throws IOException {
        return new String(распаковать(сжатые), StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void сжать_файл(Path исходный, Path архив) throws IOException {
        Path src = Objects.requireNonNull(исходный, "исходный");
        Path dst = Objects.requireNonNull(архив, "архив");
        Path parent = dst.toAbsolutePath().normalize().getParent();
        if (parent != null) Files.createDirectories(parent);
        try (InputStream in = Files.newInputStream(src);
             GZIPOutputStream out = new GZIPOutputStream(Files.newOutputStream(dst))) {
            in.transferTo(out);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void распаковать_файл(Path архив, Path целевой) throws IOException {
        Path src = Objects.requireNonNull(архив, "архив");
        Path dst = Objects.requireNonNull(целевой, "целевой");
        Path parent = dst.toAbsolutePath().normalize().getParent();
        if (parent != null) Files.createDirectories(parent);
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(src));
             OutputStream out = Files.newOutputStream(dst)) {
            in.transferTo(out);
        }
    }
}
