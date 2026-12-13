package иркут.изображения.форматы;

import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * Линейное HDR-изображение с вещественными (float32) RGB-каналами, кодеками
 * Radiance RGBE (.hdr) и Portable FloatMap (.pfm), а также тональной компрессией (Reinhard, ACES Filmic).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public final class ИзображениеHdr {
    private final int ширина;
    private final int высота;
    private final float[] rgb;

    private ИзображениеHdr(int ширина, int высота, float[] rgb) {
        if (ширина <= 0 || высота <= 0 || (long) ширина * высота > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IllegalArgumentException("Недопустимый размер HDR-изображения: " + ширина + "x" + высота);
        }
        this.ширина = ширина;
        this.высота = высота;
        this.rgb = rgb;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ИзображениеHdr создать(int ширина, int высота) {
        if (ширина <= 0 || высота <= 0 || (long) ширина * высота > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IllegalArgumentException("Недопустимый размер HDR-изображения");
        }
        return new ИзображениеHdr(ширина, высота, new float[ширина * высота * 3]);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИзображениеHdr из_массива(int ширина, int высота, float[] линейныйRgb) {
        Objects.requireNonNull(линейныйRgb, "линейныйRgb");
        if (ширина <= 0 || высота <= 0 || (long) ширина * высота > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IllegalArgumentException("Недопустимый размер HDR-изображения");
        }
        if (линейныйRgb.length != ширина * высота * 3) {
            throw new IllegalArgumentException("Ожидался массив длины " + (ширина * высота * 3));
        }
        float[] copy = new float[линейныйRgb.length];
        for (int i = 0; i < линейныйRgb.length; i++) {
            float v = линейныйRgb[i];
            if (!Float.isFinite(v) || v < 0.0f) throw new IllegalArgumentException("HDR-компонента должна быть конечной >= 0");
            copy[i] = v;
        }
        return new ИзображениеHdr(ширина, высота, copy);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИзображениеHdr из_изображения(Изображение src) {
        Objects.requireNonNull(src, "src");
        int w = src.ширина(), h = src.высота();
        float[] data = new float[w * h * 3];
        int p = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Цвет c = src.пиксель(x, y);
                data[p++] = (float) srgbToLinear(c.красный() / 255.0);
                data[p++] = (float) srgbToLinear(c.зелёный() / 255.0);
                data[p++] = (float) srgbToLinear(c.синий() / 255.0);
            }
        }
        return new ИзображениеHdr(w, h, data);
    }

    public int ширина() { return ширина; }
    public int высота() { return высота; }

    public void установить(int x, int y, double красный, double зелёный, double синий) {
        checkBounds(x, y);
        if (!(Double.isFinite(красный) && красный >= 0 && Double.isFinite(зелёный) && зелёный >= 0 && Double.isFinite(синий) && синий >= 0)) {
            throw new IllegalArgumentException("Каналы HDR должны быть конечными >= 0");
        }
        int i = (y * ширина + x) * 3;
        rgb[i] = (float) красный;
        rgb[i + 1] = (float) зелёный;
        rgb[i + 2] = (float) синий;
    }

    public float красный(int x, int y) { checkBounds(x, y); return rgb[(y * ширина + x) * 3]; }
    public float зелёный(int x, int y) { checkBounds(x, y); return rgb[(y * ширина + x) * 3 + 1]; }
    public float синий(int x, int y) { checkBounds(x, y); return rgb[(y * ширина + x) * 3 + 2]; }

    public double яркость(int x, int y) {
        checkBounds(x, y);
        int i = (y * ширина + x) * 3;
        return 0.2126 * rgb[i] + 0.7152 * rgb[i + 1] + 0.0722 * rgb[i + 2];
    }

    public double пиковая_яркость() {
        double max = 0.0;
        for (int i = 0; i < rgb.length; i += 3) {
            double l = 0.2126 * rgb[i] + 0.7152 * rgb[i + 1] + 0.0722 * rgb[i + 2];
            if (l > max) max = l;
        }
        return max;
    }

    public double средняя_яркость() {
        double sum = 0.0;
        int n = ширина * высота;
        for (int i = 0; i < rgb.length; i += 3) {
            sum += 0.2126 * rgb[i] + 0.7152 * rgb[i + 1] + 0.0722 * rgb[i + 2];
        }
        return sum / n;
    }

    private void checkBounds(int x, int y) {
        if (x < 0 || x >= ширина || y < 0 || y >= высота) {
            throw new IndexOutOfBoundsException("Пиксель вне границ (" + x + ", " + y + ")");
        }
    }

    /**
     * Преобразует HDR-буфер в 8-битное sRGB Изображение с заданной экспозицией и оператором
     * ("рейнхард", "кино" (ACES Filmic), "линейный").
     */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Изображение проявить(double экспозиция, String оператор) {
        if (!Double.isFinite(экспозиция) || экспозиция <= 0.0) {
            throw new IllegalArgumentException("Экспозиция должна быть > 0");
        }
        String op = Objects.requireNonNull(оператор, "оператор").strip().toLowerCase(Locale.ROOT);
        if (!op.equals("рейнхард") && !op.equals("кино") && !op.equals("линейный")) {
            throw new IllegalArgumentException("Неизвестный оператор тональной компрессии: " + оператор);
        }
        Изображение out = new Изображение(ширина, высота);
        for (int y = 0; y < высота; y++) {
            for (int x = 0; x < ширина; x++) {
                int i = (y * ширина + x) * 3;
                double r = rgb[i] * экспозиция;
                double g = rgb[i + 1] * экспозиция;
                double b = rgb[i + 2] * экспозиция;
                switch (op) {
                    case "рейнхард" -> {
                        double lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
                        if (lum > 1e-12) {
                            double scale = (1.0 / (1.0 + lum));
                            r *= scale;
                            g *= scale;
                            b *= scale;
                        }
                    }
                    case "кино" -> {
                        r = aces(r);
                        g = aces(g);
                        b = aces(b);
                    }
                    default -> {
                        // линейный clamp ниже
                    }
                }
                int sr = (int) Math.round(linearToSrgb(clamp01(r)) * 255.0);
                int sg = (int) Math.round(linearToSrgb(clamp01(g)) * 255.0);
                int sb = (int) Math.round(linearToSrgb(clamp01(b)) * 255.0);
                out.установить_пиксель(x, y, Цвет.из_rgb(sr, sg, sb));
            }
        }
        return out;
    }

    private static double aces(double x) {
        double num = x * (2.51 * x + 0.03);
        double den = x * (2.43 * x + 0.59) + 0.14;
        return clamp01(num / den);
    }

    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }

    private static double srgbToLinear(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double linearToSrgb(double c) {
        return c <= 0.0031308 ? 12.92 * c : 1.055 * Math.pow(c, 1.0 / 2.4) - 0.055;
    }

    /** Кодирует изображение в формат Radiance RGBE (.hdr) с адаптивным RLE-сжатием строк. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] кодировать_излучение() {
        var out = new ByteArrayOutputStream();
        String header = "#?RADIANCE\nFORMAT=32-bit_rle_rgbe\n\n-Y " + высота + " +X " + ширина + "\n";
        out.writeBytes(header.getBytes(StandardCharsets.US_ASCII));

        byte[] scan = new byte[ширина * 4];
        byte[] planar = new byte[ширина * 4];
        for (int y = 0; y < высота; y++) {
            for (int x = 0; x < ширина; x++) {
                int i = (y * ширина + x) * 3;
                encodeRgbePixel(rgb[i], rgb[i + 1], rgb[i + 2], scan, x * 4);
            }
            if (ширина < 8 || ширина > 0x7FFF) {
                out.writeBytes(scan);
            } else {
                out.write(0x02);
                out.write(0x02);
                out.write((ширина >> 8) & 0xFF);
                out.write(ширина & 0xFF);
                for (int c = 0; c < 4; c++) {
                    for (int x = 0; x < ширина; x++) planar[c * ширина + x] = scan[x * 4 + c];
                }
                for (int c = 0; c < 4; c++) {
                    writeRleChannel(out, planar, c * ширина, ширина);
                }
            }
        }
        return out.toByteArray();
    }

    private static void encodeRgbePixel(float r, float g, float b, byte[] dst, int off) {
        double v = Math.max(r, Math.max(g, b));
        if (v < 1e-32) {
            dst[off] = 0; dst[off + 1] = 0; dst[off + 2] = 0; dst[off + 3] = 0;
            return;
        }
        int exp = Math.getExponent(v) + 1;
        double scale = Math.scalb(1.0, -exp) * 256.0;
        dst[off] = (byte) Math.min(255, Math.max(0, (int) (r * scale)));
        dst[off + 1] = (byte) Math.min(255, Math.max(0, (int) (g * scale)));
        dst[off + 2] = (byte) Math.min(255, Math.max(0, (int) (b * scale)));
        dst[off + 3] = (byte) Math.min(255, Math.max(0, exp + 128));
    }

    private static void writeRleChannel(ByteArrayOutputStream out, byte[] buf, int base, int len) {
        int cur = 0;
        while (cur < len) {
            int run = 1;
            while (cur + run < len && run < 127 && buf[base + cur] == buf[base + cur + run]) run++;
            if (run >= 4) {
                out.write(128 + run);
                out.write(buf[base + cur] & 0xFF);
                cur += run;
            } else {
                int lit = 0;
                while (cur + lit < len && lit < 128) {
                    int peek = 1;
                    while (cur + lit + peek < len && peek < 4 && buf[base + cur + lit] == buf[base + cur + lit + peek]) peek++;
                    if (peek >= 4) break;
                    lit++;
                }
                out.write(lit);
                out.write(buf, base + cur, lit);
                cur += lit;
            }
        }
    }

    /** Декодирует изображение в формате Radiance RGBE (.hdr). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИзображениеHdr декодировать_излучение(byte[] data) throws IOException {
        Objects.requireNonNull(data, "data");
        int pos = 0;
        boolean sawFormat = false;
        while (pos < data.length) {
            int nl = indexOfByte(data, pos, (byte) '\n');
            if (nl < 0) throw new IOException("Незавершённый заголовок HDR");
            String line = new String(data, pos, nl - pos, StandardCharsets.US_ASCII).trim();
            pos = nl + 1;
            if (line.isEmpty()) break;
            if (line.startsWith("FORMAT=") && line.contains("32-bit_rle_rgbe")) sawFormat = true;
        }
        if (!sawFormat) throw new IOException("Ожидался формат HDR 32-bit_rle_rgbe");
        int nl = indexOfByte(data, pos, (byte) '\n');
        if (nl < 0) throw new IOException("Отсутствует строка размеров HDR");
        String dimLine = new String(data, pos, nl - pos, StandardCharsets.US_ASCII).trim();
        pos = nl + 1;
        String[] parts = dimLine.split("\\s+");
        if (parts.length != 4 || !"-Y".equals(parts[0]) || !"+X".equals(parts[2])) {
            throw new IOException("Поддерживается только стандартная ориентация -Y H +X W: " + dimLine);
        }
        int h, w;
        try {
            h = Integer.parseInt(parts[1]);
            w = Integer.parseInt(parts[3]);
        } catch (NumberFormatException e) {
            throw new IOException("Некорректные размеры HDR", e);
        }
        if (w <= 0 || h <= 0 || (long) w * h > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IOException("Недопустимый размер HDR: " + w + "x" + h);
        }
        float[] pixels = new float[w * h * 3];
        byte[] scanline = new byte[w * 4];
        for (int y = 0; y < h; y++) {
            if (pos + 4 > data.length) throw new IOException("Усечённая строка RGBE HDR");
            int b0 = data[pos] & 0xFF, b1 = data[pos + 1] & 0xFF, b2 = data[pos + 2] & 0xFF, b3 = data[pos + 3] & 0xFF;
            if (b0 != 2 || b1 != 2 || (b2 & 0x80) != 0 || ((b2 << 8) | b3) != w) {
                int rawLen = w * 4;
                if (pos + rawLen > data.length) throw new IOException("Усечённые несжатые данные HDR");
                System.arraycopy(data, pos, scanline, 0, rawLen);
                pos += rawLen;
            } else {
                pos += 4;
                for (int c = 0; c < 4; c++) {
                    int x = 0;
                    while (x < w) {
                        if (pos >= data.length) throw new IOException("Усечённые RLE-данные HDR");
                        int code = data[pos++] & 0xFF;
                        if (code > 128) {
                            int count = code - 128;
                            if (pos >= data.length || x + count > w) throw new IOException("Переполнение RLE HDR");
                            byte val = data[pos++];
                            for (int k = 0; k < count; k++) scanline[(x++) * 4 + c] = val;
                        } else {
                            int count = code;
                            if (count == 0 || pos + count > data.length || x + count > w) {
                                throw new IOException("Некорректный RLE-блок HDR");
                            }
                            for (int k = 0; k < count; k++) scanline[(x++) * 4 + c] = data[pos++];
                        }
                    }
                }
            }
            int rowBase = y * w * 3;
            for (int x = 0; x < w; x++) {
                int s = x * 4;
                int exp = scanline[s + 3] & 0xFF;
                if (exp != 0) {
                    float f = (float) Math.scalb(1.0, exp - (128 + 8));
                    pixels[rowBase + x * 3] = (scanline[s] & 0xFF) * f;
                    pixels[rowBase + x * 3 + 1] = (scanline[s + 1] & 0xFF) * f;
                    pixels[rowBase + x * 3 + 2] = (scanline[s + 2] & 0xFF) * f;
                }
            }
        }
        return new ИзображениеHdr(w, h, pixels);
    }

    /** Кодирует HDR-буфер в формат Portable FloatMap (.pfm, Little-Endian RGB). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] кодировать_вещественный() {
        byte[] hdr = ("PF\n" + ширина + " " + высота + "\n-1.0\n").getBytes(StandardCharsets.US_ASCII);
        ByteBuffer buf = ByteBuffer.allocate(hdr.length + ширина * высота * 12).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(hdr);
        for (int y = высота - 1; y >= 0; y--) {
            int row = y * ширина * 3;
            for (int x = 0; x < ширина * 3; x++) {
                buf.putFloat(rgb[row + x]);
            }
        }
        return buf.array();
    }

    /** Декодирует HDR-буфер из формата Portable FloatMap (.pfm, цветной режим PF). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИзображениеHdr декодировать_вещественный(byte[] data) throws IOException {
        Objects.requireNonNull(data, "data");
        int pos = 0;
        String[] lines = new String[3];
        for (int i = 0; i < 3; i++) {
            int nl = indexOfByte(data, pos, (byte) '\n');
            if (nl < 0) throw new IOException("Неполный заголовок PFM");
            lines[i] = new String(data, pos, nl - pos, StandardCharsets.US_ASCII).trim();
            pos = nl + 1;
        }
        if (!"PF".equals(lines[0])) throw new IOException("Ожидался цветной заголовок PFM (PF)");
        String[] wh = lines[1].split("\\s+");
        if (wh.length != 2) throw new IOException("Некорректные размеры PFM: " + lines[1]);
        int w, h;
        double scale;
        try {
            w = Integer.parseInt(wh[0]);
            h = Integer.parseInt(wh[1]);
            scale = Double.parseDouble(lines[2]);
        } catch (NumberFormatException e) {
            throw new IOException("Некорректный заголовок PFM", e);
        }
        if (w <= 0 || h <= 0 || (long) w * h > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ || !Double.isFinite(scale) || scale == 0.0) {
            throw new IOException("Недопустимые параметры PFM");
        }
        long need = (long) w * h * 12L;
        if (data.length - pos < need) throw new IOException("Усечённые данные пикселей PFM");
        ByteOrder order = scale < 0 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        float absScale = (float) Math.abs(scale);
        ByteBuffer bb = ByteBuffer.wrap(data, pos, (int) need).order(order);
        float[] pixels = new float[w * h * 3];
        for (int y = h - 1; y >= 0; y--) {
            int row = y * w * 3;
            for (int x = 0; x < w * 3; x++) {
                float v = bb.getFloat() * absScale;
                if (!Float.isFinite(v) || v < 0.0f) v = Math.max(0.0f, Float.isFinite(v) ? v : 0.0f);
                pixels[row + x] = v;
            }
        }
        return new ИзображениеHdr(w, h, pixels);
    }

    private static int indexOfByte(byte[] data, int from, byte target) {
        for (int i = from; i < data.length; i++) {
            if (data[i] == target) return i;
        }
        return -1;
    }

    public boolean равен_по_данным(ИзображениеHdr other) {
        return other != null && ширина == other.ширина && высота == other.высота && Arrays.equals(rgb, other.rgb);
    }
}
