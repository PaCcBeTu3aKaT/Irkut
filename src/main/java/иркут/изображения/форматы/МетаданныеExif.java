package иркут.изображения.форматы;

import иркут.изображения.Изображение;
import иркут.изображения.ПреобразованияИзображений;
import иркут.рантайм.IrkutMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Чтение, редактирование и удаление метаданных EXIF (TIFF IFD0 / ExifIFD) в JPEG и сырых сегментах TIFF.
 * Работает без внешних зависимостей и поддерживает порядок байтов Little-Endian (II) и Big-Endian (MM).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public final class МетаданныеExif {
    public static final int ТЕГ_ОПИСАНИЕ = 0x010E;
    public static final int ТЕГ_ПРОИЗВОДИТЕЛЬ = 0x010F;
    public static final int ТЕГ_МОДЕЛЬ = 0x0110;
    public static final int ТЕГ_ОРИЕНТАЦИЯ = 0x0112;
    public static final int ТЕГ_ПРОГРАММА = 0x0131;
    public static final int ТЕГ_АВТОР = 0x8298;
    public static final int ТЕГ_EXIF_IFD = 0x8769;
    public static final int ТЕГ_ISO = 0x8827;
    public static final int ТЕГ_ДАТА_СЪЁМКИ = 0x9003;

    private static final int TYPE_ASCII = 2;
    private static final int TYPE_SHORT = 3;
    private static final int TYPE_LONG = 4;

    private static final byte[] EXIF_HEADER = {'E', 'x', 'i', 'f', 0, 0};

    private final Map<Integer, String> текстовые;
    private final Map<Integer, Integer> числовые;

    private МетаданныеExif(Map<Integer, String> текстовые, Map<Integer, Integer> числовые) {
        this.текстовые = new LinkedHashMap<>(текстовые);
        this.числовые = new LinkedHashMap<>(числовые);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static МетаданныеExif пустые() {
        return new МетаданныеExif(Map.of(), Map.of());
    }

    public boolean пусто() {
        return текстовые.isEmpty() && числовые.isEmpty();
    }

    public int ориентация() {
        return числовые.getOrDefault(ТЕГ_ОРИЕНТАЦИЯ, 1);
    }

    public String производитель() { return текстовые.getOrDefault(ТЕГ_ПРОИЗВОДИТЕЛЬ, ""); }
    public String модель() { return текстовые.getOrDefault(ТЕГ_МОДЕЛЬ, ""); }
    public String описание() { return текстовые.getOrDefault(ТЕГ_ОПИСАНИЕ, ""); }
    public String программа() { return текстовые.getOrDefault(ТЕГ_ПРОГРАММА, ""); }
    public String автор() { return текстовые.getOrDefault(ТЕГ_АВТОР, ""); }
    public String дата_съёмки() { return текстовые.getOrDefault(ТЕГ_ДАТА_СЪЁМКИ, ""); }
    public int светочувствительность() { return числовые.getOrDefault(ТЕГ_ISO, 0); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст_тега(int тег) {
        return текстовые.getOrDefault(тег, "");
    }

    public int число_тега(int тег) {
        return числовые.getOrDefault(тег, 0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<Integer, String> все_текстовые() { return Map.copyOf(текстовые); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<Integer, Integer> все_числовые() { return Map.copyOf(числовые); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public МетаданныеExif с_ориентацией(int ориентация) {
        if (ориентация < 1 || ориентация > 8) {
            throw new IllegalArgumentException("Ориентация EXIF должна быть 1..8");
        }
        return с_числовым_тегом(ТЕГ_ОРИЕНТАЦИЯ, ориентация);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МетаданныеExif с_текстовым_тегом(int тег, String значение) {
        Objects.requireNonNull(значение, "значение");
        var nextStr = new LinkedHashMap<>(текстовые);
        nextStr.put(тег, значение);
        return new МетаданныеExif(nextStr, числовые);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public МетаданныеExif с_числовым_тегом(int тег, int значение) {
        if (значение < 0) throw new IllegalArgumentException("Отрицательное значение EXIF-тега");
        var nextInt = new LinkedHashMap<>(числовые);
        nextInt.put(тег, значение);
        return new МетаданныеExif(текстовые, nextInt);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МетаданныеExif с_камерой(String производитель, String модель) {
        return с_текстовым_тегом(ТЕГ_ПРОИЗВОДИТЕЛЬ, производитель).с_текстовым_тегом(ТЕГ_МОДЕЛЬ, модель);
    }

    /** Применяет трансформацию EXIF-ориентации (1..8) к пикселям изображения. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Изображение применить_ориентацию(Изображение src, int ориентация) {
        Objects.requireNonNull(src, "src");
        return switch (ориентация) {
            case 1 -> src.копия();
            case 2 -> src.отразить(true, false);
            case 3 -> ПреобразованияИзображений.повернуть_четверть(src, 2);
            case 4 -> src.отразить(false, true);
            case 5 -> ПреобразованияИзображений.повернуть_четверть(src.отразить(true, false), 3);
            case 6 -> ПреобразованияИзображений.повернуть_четверть(src, 1);
            case 7 -> ПреобразованияИзображений.повернуть_четверть(src.отразить(true, false), 1);
            case 8 -> ПреобразованияИзображений.повернуть_четверть(src, 3);
            default -> throw new IllegalArgumentException("Недопустимая ориентация EXIF: " + ориентация);
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Изображение исправить_ориентацию(Изображение src) {
        return применить_ориентацию(src, ориентация());
    }

    /** Разбирает сырой блок TIFF (начинающийся с II или MM). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static МетаданныеExif разобрать_таблицу(byte[] tiff) throws IOException {
        Objects.requireNonNull(tiff, "tiff");
        if (tiff.length < 8) throw new IOException("Слишком короткий заголовок TIFF EXIF");
        boolean le;
        if (tiff[0] == 'I' && tiff[1] == 'I') le = true;
        else if (tiff[0] == 'M' && tiff[1] == 'M') le = false;
        else throw new IOException("Неизвестный порядок байтов TIFF EXIF");
        if (u16(tiff, 2, le) != 42) throw new IOException("Неверная сигнатура TIFF (42)");
        int ifd0Offset = u32Bounded(tiff, 4, le);
        var strs = new LinkedHashMap<Integer, String>();
        var nums = new LinkedHashMap<Integer, Integer>();
        int exifIfdOffset = readIfd(tiff, ifd0Offset, le, strs, nums);
        if (exifIfdOffset > 0 && exifIfdOffset + 2 <= tiff.length) {
            readIfd(tiff, exifIfdOffset, le, strs, nums);
        }
        return new МетаданныеExif(strs, nums);
    }

    private static int readIfd(byte[] tiff, int offset, boolean le, Map<Integer, String> strs, Map<Integer, Integer> nums)
            throws IOException {
        if (offset < 8 || offset + 2 > tiff.length) throw new IOException("Выход смещения IFD за пределы EXIF");
        int count = u16(tiff, offset, le);
        int entriesEnd = offset + 2 + count * 12;
        if (count > 4096 || entriesEnd > tiff.length) throw new IOException("Некорректное число записей IFD");
        int exifSubIfd = -1;
        for (int i = 0; i < count; i++) {
            int pos = offset + 2 + i * 12;
            int tag = u16(tiff, pos, le);
            int type = u16(tiff, pos + 2, le);
            int numValues = u32Bounded(tiff, pos + 4, le);
            int valueOrOffset = u32Bounded(tiff, pos + 8, le);
            if (tag == ТЕГ_EXIF_IFD && (type == TYPE_LONG || type == TYPE_SHORT) && numValues == 1) {
                exifSubIfd = valueOrOffset;
                continue;
            }
            if (type == TYPE_ASCII && numValues > 0 && numValues <= 65536) {
                byte[] raw = readTagBytes(tiff, pos + 8, valueOrOffset, numValues);
                int end = raw.length;
                while (end > 0 && raw[end - 1] == 0) end--;
                strs.put(tag, new String(raw, 0, end, StandardCharsets.UTF_8));
            } else if (type == TYPE_SHORT && numValues >= 1) {
                int v = numValues <= 2 ? u16(tiff, pos + 8, le) : u16(tiff, safeOffset(tiff, valueOrOffset, 2), le);
                nums.put(tag, v);
            } else if (type == TYPE_LONG && numValues >= 1) {
                int v = numValues == 1 ? valueOrOffset : u32Bounded(tiff, safeOffset(tiff, valueOrOffset, 4), le);
                nums.put(tag, v);
            }
        }
        return exifSubIfd;
    }

    private static byte[] readTagBytes(byte[] tiff, int inlinePos, int offset, int len) throws IOException {
        int src = len <= 4 ? inlinePos : safeOffset(tiff, offset, len);
        byte[] out = new byte[len];
        System.arraycopy(tiff, src, out, 0, len);
        return out;
    }

    private static int safeOffset(byte[] buf, int off, int len) throws IOException {
        if (off < 0 || len < 0 || off + (long) len > buf.length) {
            throw new IOException("Смещение значения EXIF выходит за пределы блока");
        }
        return off;
    }

    /** Сериализует метаданные EXIF в сырой блок TIFF (Little-Endian). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] в_таблицу() {
        var ifd0Tags = new LinkedHashMap<Integer, EntryValue>();
        var exifTags = new LinkedHashMap<Integer, EntryValue>();
        for (var e : числовые.entrySet()) {
            int val = e.getValue();
            int type = val <= 0xFFFF ? TYPE_SHORT : TYPE_LONG;
            var target = isExifSubTag(e.getKey()) ? exifTags : ifd0Tags;
            target.put(e.getKey(), new EntryValue(type, 1, null, val));
        }
        for (var e : текстовые.entrySet()) {
            byte[] utf8 = e.getValue().getBytes(StandardCharsets.UTF_8);
            byte[] z = new byte[utf8.length + 1];
            System.arraycopy(utf8, 0, z, 0, utf8.length);
            var target = isExifSubTag(e.getKey()) ? exifTags : ifd0Tags;
            target.put(e.getKey(), new EntryValue(TYPE_ASCII, z.length, z, 0));
        }
        if (!exifTags.isEmpty()) {
            ifd0Tags.put(ТЕГ_EXIF_IFD, new EntryValue(TYPE_LONG, 1, null, 0));
        }

        var out = new ByteArrayOutputStream();
        // TIFF header: II, 42, IFD0 at offset 8
        out.write('I'); out.write('I');
        write16Le(out, 42);
        write32Le(out, 8);

        int ifd0Start = 8;
        int ifd0Size = 2 + ifd0Tags.size() * 12 + 4;
        var dataPool = new ByteArrayOutputStream();
        int dataBase = ifd0Start + ifd0Size;

        // First reserve space for IFD0 entries + next IFD pointer, we'll compute ExifIFD after ifd0 data
        var ifd0Encoded = encodeIfd(ifd0Tags, dataBase, dataPool);
        int exifIfdOffset = 0;
        byte[] exifEncoded = new byte[0];
        if (!exifTags.isEmpty()) {
            exifIfdOffset = dataBase + dataPool.size();
            int exifIfdSize = 2 + exifTags.size() * 12 + 4;
            var exifPool = new ByteArrayOutputStream();
            exifEncoded = encodeIfd(exifTags, exifIfdOffset + exifIfdSize, exifPool);
            // patch ExifIFD pointer inside ifd0Encoded
            int idx = 0;
            for (Integer k : ifd0Tags.keySet()) {
                if (k == ТЕГ_EXIF_IFD) {
                    int patchPos = 2 + idx * 12 + 8;
                    ifd0Encoded[patchPos] = (byte) (exifIfdOffset & 0xFF);
                    ifd0Encoded[patchPos + 1] = (byte) ((exifIfdOffset >> 8) & 0xFF);
                    ifd0Encoded[patchPos + 2] = (byte) ((exifIfdOffset >> 16) & 0xFF);
                    ifd0Encoded[patchPos + 3] = (byte) ((exifIfdOffset >> 24) & 0xFF);
                    break;
                }
                idx++;
            }
            out.writeBytes(ifd0Encoded);
            out.writeBytes(dataPool.toByteArray());
            out.writeBytes(exifEncoded);
            out.writeBytes(exifPool.toByteArray());
        } else {
            out.writeBytes(ifd0Encoded);
            out.writeBytes(dataPool.toByteArray());
        }
        return out.toByteArray();
    }

    private record EntryValue(int type, int count, byte[] bytes, int intVal) {}

    private static boolean isExifSubTag(int tag) {
        return tag == ТЕГ_ISO || tag == ТЕГ_ДАТА_СЪЁМКИ;
    }

    private static byte[] encodeIfd(Map<Integer, EntryValue> tags, int poolBase, ByteArrayOutputStream pool) {
        var buf = new ByteArrayOutputStream();
        write16Le(buf, tags.size());
        for (var e : tags.entrySet()) {
            EntryValue v = e.getValue();
            write16Le(buf, e.getKey());
            write16Le(buf, v.type);
            write32Le(buf, v.count);
            if (v.type == TYPE_ASCII) {
                if (v.bytes.length <= 4) {
                    byte[] padded = new byte[4];
                    System.arraycopy(v.bytes, 0, padded, 0, v.bytes.length);
                    buf.writeBytes(padded);
                } else {
                    int off = poolBase + pool.size();
                    pool.writeBytes(v.bytes);
                    if ((v.bytes.length & 1) == 1) pool.write(0);
                    write32Le(buf, off);
                }
            } else if (v.type == TYPE_SHORT) {
                write16Le(buf, v.intVal);
                write16Le(buf, 0);
            } else {
                write32Le(buf, v.intVal);
            }
        }
        write32Le(buf, 0); // next IFD offset = 0
        return buf.toByteArray();
    }

    /** Извлекает EXIF из сегмента APP1 файла JPEG. Если EXIF отсутствует, возвращает пустые метаданные. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static МетаданныеExif из_снимка(byte[] jpeg) throws IOException {
        Objects.requireNonNull(jpeg, "jpeg");
        validateJpegHeader(jpeg);
        int pos = 2;
        while (pos + 4 <= jpeg.length) {
            if ((jpeg[pos] & 0xFF) != 0xFF) throw new IOException("Повреждённый маркер JPEG");
            while (pos < jpeg.length && (jpeg[pos] & 0xFF) == 0xFF) pos++;
            if (pos >= jpeg.length) break;
            int marker = jpeg[pos++] & 0xFF;
            if (marker == 0xD9 || marker == 0xDA) break; // EOI or SOS
            if (marker == 0 || (marker >= 0xD0 && marker <= 0xD7)) continue;
            if (pos + 2 > jpeg.length) throw new IOException("Усечённый сегмент JPEG");
            int len = ((jpeg[pos] & 0xFF) << 8) | (jpeg[pos + 1] & 0xFF);
            if (len < 2 || pos + len > jpeg.length) throw new IOException("Некорректная длина сегмента JPEG");
            if (marker == 0xE1 && len >= 2 + EXIF_HEADER.length && startsWith(jpeg, pos + 2, EXIF_HEADER)) {
                byte[] tiff = new byte[len - 2 - EXIF_HEADER.length];
                System.arraycopy(jpeg, pos + 2 + EXIF_HEADER.length, tiff, 0, tiff.length);
                return разобрать_таблицу(tiff);
            }
            pos += len;
        }
        return пустые();
    }

    /** Заменяет существующий или вставляет новый сегмент EXIF APP1 в байты JPEG без перекодирования пикселей. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public byte[] встроить_в_снимок(byte[] jpeg) throws IOException {
        byte[] stripped = удалить_из_снимка(jpeg);
        byte[] tiff = в_таблицу();
        int segLen = 2 + EXIF_HEADER.length + tiff.length;
        if (segLen > 65535) throw new IOException("Размер EXIF превышает лимит сегмента JPEG (64 КиБ)");
        var out = new ByteArrayOutputStream(stripped.length + segLen + 2);
        out.write(stripped, 0, 2); // FFD8
        out.write(0xFF);
        out.write(0xE1);
        out.write((segLen >> 8) & 0xFF);
        out.write(segLen & 0xFF);
        out.writeBytes(EXIF_HEADER);
        out.writeBytes(tiff);
        out.write(stripped, 2, stripped.length - 2);
        return out.toByteArray();
    }

    /** Удаляет все EXIF-сегменты APP1 из байтов JPEG. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] удалить_из_снимка(byte[] jpeg) throws IOException {
        Objects.requireNonNull(jpeg, "jpeg");
        validateJpegHeader(jpeg);
        var out = new ByteArrayOutputStream(jpeg.length);
        out.write(jpeg, 0, 2);
        int pos = 2;
        while (pos < jpeg.length) {
            if ((jpeg[pos] & 0xFF) != 0xFF) throw new IOException("Повреждённый маркер JPEG");
            int markerStart = pos;
            while (pos < jpeg.length && (jpeg[pos] & 0xFF) == 0xFF) pos++;
            if (pos >= jpeg.length) {
                out.write(jpeg, markerStart, jpeg.length - markerStart);
                break;
            }
            int marker = jpeg[pos++] & 0xFF;
            if (marker == 0xD9 || marker == 0xDA) {
                out.write(jpeg, markerStart, jpeg.length - markerStart);
                break;
            }
            if (marker == 0 || (marker >= 0xD0 && marker <= 0xD7)) {
                out.write(jpeg, markerStart, pos - markerStart);
                continue;
            }
            if (pos + 2 > jpeg.length) throw new IOException("Усечённый сегмент JPEG");
            int len = ((jpeg[pos] & 0xFF) << 8) | (jpeg[pos + 1] & 0xFF);
            if (len < 2 || pos + len > jpeg.length) throw new IOException("Некорректная длина сегмента JPEG");
            boolean isExifApp1 = marker == 0xE1 && len >= 2 + EXIF_HEADER.length && startsWith(jpeg, pos + 2, EXIF_HEADER);
            if (!isExifApp1) {
                out.write(jpeg, markerStart, (pos - markerStart) + len);
            }
            pos += len;
        }
        return out.toByteArray();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static МетаданныеExif читать_из_файла(String path) throws IOException {
        return из_снимка(Files.readAllBytes(Path.of(Objects.requireNonNull(path, "path"))));
    }

    public void записать_в_файл(String path) throws IOException {
        Path p = Path.of(Objects.requireNonNull(path, "path")).toAbsolutePath();
        byte[] updated = встроить_в_снимок(Files.readAllBytes(p));
        Path tmp = Files.createTempFile(p.getParent(), ".irk-exif-", ".tmp");
        try {
            Files.write(tmp, updated);
            try {
                Files.move(tmp, p, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void validateJpegHeader(byte[] jpeg) throws IOException {
        if (jpeg.length < 4 || (jpeg[0] & 0xFF) != 0xFF || (jpeg[1] & 0xFF) != 0xD8) {
            throw new IOException("Ожидался файл JPEG (маркер SOI FFD8)");
        }
    }

    private static boolean startsWith(byte[] arr, int off, byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if (arr[off + i] != prefix[i]) return false;
        }
        return true;
    }

    private static int u16(byte[] b, int o, boolean le) {
        return le ? ((b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8)) : (((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF));
    }

    private static int u32Bounded(byte[] b, int o, boolean le) throws IOException {
        long v = le
                ? ((b[o] & 0xFFL) | ((b[o + 1] & 0xFFL) << 8) | ((b[o + 2] & 0xFFL) << 16) | ((b[o + 3] & 0xFFL) << 24))
                : (((b[o] & 0xFFL) << 24) | ((b[o + 1] & 0xFFL) << 16) | ((b[o + 2] & 0xFFL) << 8) | (b[o + 3] & 0xFFL));
        if (v > Integer.MAX_VALUE) throw new IOException("Смещение EXIF превышает допустимый предел");
        return (int) v;
    }

    private static void write16Le(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    private static void write32Le(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
        out.write((v >> 16) & 0xFF);
        out.write((v >> 24) & 0xFF);
    }
}
