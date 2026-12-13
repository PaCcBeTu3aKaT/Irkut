package иркут.изображения.форматы;

import иркут.изображения.Изображение;
import иркут.изображения.ФорматыИзображений;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.zip.CRC32;

/**
 * Кодирование, декодирование и покадровая композиция полноцветной 32-битной анимации в формате APNG
 * (чанки acTL, fcTL, fdAT поверх стандартного PNG с проверкой CRC32).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public final class АнимацияPng {
    private static final byte[] PNG_SIG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private final int ширина;
    private final int высота;
    private final int повторы;
    private final List<КадрАнимацииИзображения> кадры;

    private АнимацияPng(int ширина, int высота, int повторы, List<КадрАнимацииИзображения> кадры) {
        if (ширина <= 0 || высота <= 0 || (long) ширина * высота > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IllegalArgumentException("Недопустимый размер холста APNG: " + ширина + "x" + высота);
        }
        if (повторы < 0) throw new IllegalArgumentException("Число повторов APNG не может быть отрицательным");
        if (кадры == null || кадры.isEmpty()) throw new IllegalArgumentException("Список кадров APNG пуст");
        this.ширина = ширина;
        this.высота = высота;
        this.повторы = повторы;
        this.кадры = List.copyOf(кадры);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияPng создать(List<КадрАнимацииИзображения> кадры, int повторы) {
        Objects.requireNonNull(кадры, "кадры");
        if (кадры.isEmpty()) throw new IllegalArgumentException("Список кадров APNG пуст");
        int w = 1, h = 1;
        for (КадрАнимацииИзображения f : кадры) {
            Изображение img = f.изображение();
            w = Math.max(w, Math.addExact(f.отступ_слева(), img.ширина()));
            h = Math.max(h, Math.addExact(f.отступ_сверху(), img.высота()));
        }
        return new АнимацияPng(w, h, повторы, кадры);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияPng из_кадров(int повторы, КадрАнимацииИзображения... кадры) {
        return создать(List.of(Objects.requireNonNull(кадры, "кадры")), повторы);
    }

    public int ширина() { return ширина; }
    public int высота() { return высота; }
    public int повторы() { return повторы; }
    public int количество_кадров() { return кадры.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<КадрАнимацииИзображения> кадры() { return кадры; }

    public int общая_длительность_мс() {
        int total = 0;
        for (КадрАнимацииИзображения f : кадры) total += f.длительность_мс();
        return total;
    }

    /** Собирает полные холсты анимации APNG с альфа-смешением и способами очистки кадров. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Изображение> собрать_кадры() {
        List<Изображение> result = new ArrayList<>(кадры.size());
        Изображение canvas = new Изображение(ширина, высота, Цвета.ПРОЗРАЧНЫЙ);
        for (КадрАнимацииИзображения f : кадры) {
            Изображение prev = f.очистка() == СпособОчисткиКадра.ПРЕДЫДУЩИЙ ? canvas.копия() : null;
            Изображение img = f.изображение();
            if (f.замена()) canvas.вставить(img, f.отступ_слева(), f.отступ_сверху());
            else canvas.наложить(img, f.отступ_слева(), f.отступ_сверху());
            result.add(canvas.копия());
            if (f.очистка() == СпособОчисткиКадра.ФОН) {
                int x0 = Math.max(0, f.отступ_слева()), y0 = Math.max(0, f.отступ_сверху());
                int x1 = Math.min(ширина, Math.addExact(f.отступ_слева(), img.ширина()));
                int y1 = Math.min(высота, Math.addExact(f.отступ_сверху(), img.высота()));
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        canvas.установить_пиксель(x, y, Цвета.ПРОЗРАЧНЫЙ);
                    }
                }
            } else if (f.очистка() == СпособОчисткиКадра.ПРЕДЫДУЩИЙ && prev != null) {
                canvas = prev;
            }
        }
        return List.copyOf(result);
    }

    /** Кодирует анимацию в байты формата APNG. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] кодировать() throws IOException {
        var out = new ByteArrayOutputStream();
        out.writeBytes(PNG_SIG);

        // Кадр 0 в APNG должен иметь размеры главного IHDR для IDAT
        КадрАнимацииИзображения f0 = кадры.get(0);
        Изображение f0Img = f0.изображение();
        Изображение base0;
        if (f0Img.ширина() == ширина && f0Img.высота() == высота && f0.отступ_слева() == 0 && f0.отступ_сверху() == 0) {
            base0 = f0Img;
        } else {
            base0 = new Изображение(ширина, высота, Цвета.ПРОЗРАЧНЫЙ);
            base0.вставить(f0Img, f0.отступ_слева(), f0.отступ_сверху());
        }
        List<Chunk> png0 = readChunks(ФорматыИзображений.кодировать(base0, "png"));
        Chunk ihdr = findChunk(png0, "IHDR");
        if (ihdr == null) throw new IOException("Отсутствует IHDR при кодировании APNG");
        writeChunk(out, "IHDR", ihdr.data);

        // acTL: num_frames, num_plays
        byte[] actl = new byte[8];
        write32Be(actl, 0, кадры.size());
        write32Be(actl, 4, повторы);
        writeChunk(out, "acTL", actl);

        int seq = 0;
        writeChunk(out, "fcTL", buildFctl(seq++, ширина, высота, 0, 0, f0.длительность_мс(), toApngDispose(f0.очистка()), f0.замена() ? 0 : 1));
        for (Chunk c : png0) {
            if ("IDAT".equals(c.type)) writeChunk(out, "IDAT", c.data);
        }

        for (int i = 1; i < кадры.size(); i++) {
            КадрАнимацииИзображения fk = кадры.get(i);
            Изображение fkImg = fk.изображение();
            if (fk.отступ_слева() + fkImg.ширина() > ширина || fk.отступ_сверху() + fkImg.высота() > высота) {
                throw new IOException("Кадр APNG #" + i + " выходит за границы холста");
            }
            writeChunk(out, "fcTL", buildFctl(
                    seq++, fkImg.ширина(), fkImg.высота(), fk.отступ_слева(), fk.отступ_сверху(),
                    fk.длительность_мс(), toApngDispose(fk.очистка()), fk.замена() ? 0 : 1));
            List<Chunk> pngK = readChunks(ФорматыИзображений.кодировать(fkImg, "png"));
            for (Chunk c : pngK) {
                if ("IDAT".equals(c.type)) {
                    byte[] fdat = new byte[4 + c.data.length];
                    write32Be(fdat, 0, seq++);
                    System.arraycopy(c.data, 0, fdat, 4, c.data.length);
                    writeChunk(out, "fdAT", fdat);
                }
            }
        }
        writeChunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    /** Декодирует анимацию APNG (или одиночный PNG) из массива байтов с проверкой CRC32. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияPng декодировать(byte[] data) throws IOException {
        Objects.requireNonNull(data, "data");
        List<Chunk> chunks = readChunks(data);
        Chunk ihdr = findChunk(chunks, "IHDR");
        if (ihdr == null || ihdr.data.length < 13) throw new IOException("Некорректный PNG/APNG: отсутствует IHDR");
        int w = read32Be(ihdr.data, 0);
        int h = read32Be(ihdr.data, 4);
        if (w <= 0 || h <= 0 || (long) w * h > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IOException("Недопустимый размер APNG: " + w + "x" + h);
        }

        Chunk actl = findChunk(chunks, "acTL");
        if (actl == null) {
            Изображение single = ФорматыИзображений.декодировать(data);
            return new АнимацияPng(w, h, 1, List.of(КадрАнимацииИзображения.создать(single, 100)));
        }
        if (actl.data.length < 8) throw new IOException("Некорректный чанк acTL");
        int expectedFrames = read32Be(actl.data, 0);
        int loops = read32Be(actl.data, 4);
        if (expectedFrames <= 0 || expectedFrames > 100_000) throw new IOException("Некорректное число кадров APNG: " + expectedFrames);

        List<Chunk> shared = new ArrayList<>();
        for (Chunk c : chunks) {
            if ("PLTE".equals(c.type) || "tRNS".equals(c.type) || "gAMA".equals(c.type) || "sRGB".equals(c.type) || "cHRM".equals(c.type)) {
                shared.add(c);
            }
        }

        List<КадрАнимацииИзображения> frames = new ArrayList<>(expectedFrames);
        int curFw = w, curFh = h, curX = 0, curY = 0, curDelay = 100;
        СпособОчисткиКадра curDispose = СпособОчисткиКадра.НЕТ;
        boolean hasCurrentFctl = false;
        boolean replace = false;
        int seqExpected = 0;
        long totalPixels = 0;
        var currentPayloads = new ArrayList<byte[]>();

        for (Chunk c : chunks) {
            switch (c.type) {
                case "fcTL" -> {
                    if (c.data.length != 26 || read32Be(c.data, 0) != seqExpected++) throw new IOException("Некорректный чанк fcTL");
                    if (hasCurrentFctl && currentPayloads.isEmpty()) throw new IOException("Пустой кадр APNG");
                    if (hasCurrentFctl && !currentPayloads.isEmpty()) {
                        frames.add(decodeFrame(ihdr.data, shared, currentPayloads, curFw, curFh, curX, curY, curDelay, curDispose, replace));
                        currentPayloads.clear();
                    }
                    curFw = read32Be(c.data, 4);
                    curFh = read32Be(c.data, 8);
                    curX = read32Be(c.data, 12);
                    curY = read32Be(c.data, 16);
                    if (curFw <= 0 || curFh <= 0 || curX < 0 || curY < 0 || (long) curX + curFw > w || (long) curY + curFh > h)
                        throw new IOException("Кадр APNG вне холста");
                    totalPixels += (long)curFw * curFh;
                    if (totalPixels > 64_000_000L || (long) expectedFrames * w * h > 64_000_000L) throw new IOException("Превышен бюджет пикселей APNG");
                    if ((c.data[24] & 255) > 2 || (c.data[25] & 255) > 1) throw new IOException("Неизвестный режим кадра APNG");
                    replace = c.data[25] == 0;
                    int dNum = ((c.data[20] & 0xFF) << 8) | (c.data[21] & 0xFF);
                    int dDen = ((c.data[22] & 0xFF) << 8) | (c.data[23] & 0xFF);
                    curDelay = dDen == 0 ? dNum * 10 : (int) Math.round(dNum * 1000.0 / dDen);
                    curDispose = fromApngDispose(c.data[24] & 0xFF);
                    hasCurrentFctl = true;
                }
                case "IDAT" -> { if (hasCurrentFctl) currentPayloads.add(c.data); }
                case "fdAT" -> {
                    if (!hasCurrentFctl || c.data.length < 5 || read32Be(c.data, 0) != seqExpected++) throw new IOException("Некорректный чанк fdAT");
                    currentPayloads.add(Arrays.copyOfRange(c.data, 4, c.data.length));
                }
                default -> {}
            }
        }
        if (hasCurrentFctl && !currentPayloads.isEmpty()) {
            frames.add(decodeFrame(ihdr.data, shared, currentPayloads, curFw, curFh, curX, curY, curDelay, curDispose, replace));
        }
        if (frames.size() != expectedFrames || loops < 0) throw new IOException("Неверное число кадров или повторов APNG");
        return new АнимацияPng(w, h, loops, frames);
    }

    private static КадрАнимацииИзображения decodeFrame(
            byte[] masterIhdr, List<Chunk> shared, List<byte[]> idatPayloads,
            int fw, int fh, int x, int y, int delayMs, СпособОчисткиКадра dispose, boolean replace) throws IOException {
        if (fw <= 0 || fh <= 0 || (long) fw * fh > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IOException("Некорректный размер кадра APNG: " + fw + "x" + fh);
        }
        byte[] ihdr = Arrays.copyOf(masterIhdr, masterIhdr.length);
        write32Be(ihdr, 0, fw);
        write32Be(ihdr, 4, fh);
        var png = new ByteArrayOutputStream();
        png.writeBytes(PNG_SIG);
        writeChunk(png, "IHDR", ihdr);
        for (Chunk s : shared) writeChunk(png, s.type, s.data);
        for (byte[] payload : idatPayloads) writeChunk(png, "IDAT", payload);
        writeChunk(png, "IEND", new byte[0]);
        Изображение img = ФорматыИзображений.декодировать(png.toByteArray());
        return КадрАнимацииИзображения.подробный(img, Math.max(0, delayMs), x, y, dispose, replace);
    }

    public void записать(String path) throws IOException { записать(Path.of(Objects.requireNonNull(path, "path"))); }

    public void записать(Path path) throws IOException {
        Path abs = Objects.requireNonNull(path, "path").toAbsolutePath();
        if (abs.getParent() != null) Files.createDirectories(abs.getParent());
        Path tmp = Files.createTempFile(abs.getParent(), ".irk-apng-", ".tmp");
        try {
            Files.write(tmp, кодировать());
            try {
                Files.move(tmp, abs, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, abs, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияPng читать(String path) throws IOException { return читать(Path.of(Objects.requireNonNull(path, "path"))); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияPng читать(Path path) throws IOException { return декодировать(Files.readAllBytes(Objects.requireNonNull(path, "path"))); }

    private record Chunk(String type, byte[] data) {}

    private static List<Chunk> readChunks(byte[] png) throws IOException {
        if (png.length < 8 + 12 || !Arrays.equals(png, 0, 8, PNG_SIG, 0, 8)) {
            throw new IOException("Ожидалась сигнатура PNG/APNG");
        }
        List<Chunk> chunks = new ArrayList<>();
        int pos = 8;
        while (pos < png.length) {
            if (pos + 12 > png.length) throw new IOException("Усечённый чанк PNG");
            int len = read32Be(png, pos);
            if (len < 0 || pos + 12L + len > png.length) throw new IOException("Некорректная длина чанка PNG");
            String type = new String(png, pos + 4, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            byte[] payload = Arrays.copyOfRange(png, pos + 8, pos + 8 + len);
            int expectedCrc = read32Be(png, pos + 8 + len);
            CRC32 crc = new CRC32();
            crc.update(png, pos + 4, 4 + len);
            if ((int) crc.getValue() != expectedCrc) {
                throw new IOException("Ошибка контрольной суммы CRC32 в чанке " + type);
            }
            chunks.add(new Chunk(type, payload));
            pos += 12 + len;
            if ("IEND".equals(type)) break;
        }
        return chunks;
    }

    private static Chunk findChunk(List<Chunk> chunks, String type) {
        for (Chunk c : chunks) if (type.equals(c.type)) return c;
        return null;
    }

    private static byte[] buildFctl(int seq, int w, int h, int x, int y, int delayMs, int disposeOp, int blendOp) {
        byte[] d = new byte[26];
        write32Be(d, 0, seq);
        write32Be(d, 4, w);
        write32Be(d, 8, h);
        write32Be(d, 12, x);
        write32Be(d, 16, y);
        int ms = Math.min(65535, Math.max(0, delayMs));
        d[20] = (byte) ((ms >> 8) & 0xFF);
        d[21] = (byte) (ms & 0xFF);
        d[22] = (byte) ((1000 >> 8) & 0xFF);
        d[23] = (byte) (1000 & 0xFF);
        d[24] = (byte) disposeOp;
        d[25] = (byte) blendOp;
        return d;
    }

    private static int toApngDispose(СпособОчисткиКадра d) {
        return switch (d) {
            case ФОН -> 1;
            case ПРЕДЫДУЩИЙ -> 2;
            default -> 0;
        };
    }

    private static СпособОчисткиКадра fromApngDispose(int code) {
        return switch (code) {
            case 1 -> СпособОчисткиКадра.ФОН;
            case 2 -> СпособОчисткиКадра.ПРЕДЫДУЩИЙ;
            default -> СпособОчисткиКадра.НЕТ;
        };
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] lenBuf = new byte[4];
        write32Be(lenBuf, 0, data.length);
        out.writeBytes(lenBuf);
        byte[] typeBytes = type.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        write32Be(lenBuf, 0, (int) crc.getValue());
        out.writeBytes(lenBuf);
    }

    private static int read32Be(byte[] b, int o) {
        return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF);
    }

    private static void write32Be(byte[] b, int o, int v) {
        b[o] = (byte) ((v >>> 24) & 0xFF);
        b[o + 1] = (byte) ((v >>> 16) & 0xFF);
        b[o + 2] = (byte) ((v >>> 8) & 0xFF);
        b[o + 3] = (byte) (v & 0xFF);
    }
}
