package иркут.цвета;

import иркут.рантайм.IrkutMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Профиль управления цветом ICC (Matrix-TRC, v2/v4): чтение и запись двоичных профилей ICC,
 * встроенные калиброванные пространства sRGB, Display P3 и Adobe RGB (1998), хроматическая адаптация Брэдфорда.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.цвета")
public final class ПрофильIcc {
    private static final double[] D50_WHITE = {0.9642, 1.0, 0.8249};
    private static final double[] D65_WHITE = {0.95047, 1.0, 1.08883};

    // Матрица Брэдфорда XYZ -> LMS и обратная LMS -> XYZ
    private static final double[][] BRADFORD = {
            {0.8951000, 0.2664000, -0.1614000},
            {-0.7502000, 1.7135000, 0.0367000},
            {0.0389000, -0.0685000, 1.0296000}
    };
    private static final double[][] BRADFORD_INV = {
            {0.9869929, -0.1470543, 0.1599627},
            {0.4323053, 0.5183603, 0.0492912},
            {-0.0085287, 0.0400428, 0.9684867}
    };

    private interface ToneCurve {
        double toLinear(double v);
        double fromLinear(double v);
        byte[] encodeCurvTag();
    }

    private static final class GammaCurve implements ToneCurve {
        final double gamma;
        GammaCurve(double gamma) { this.gamma = gamma; }

        @Override public double toLinear(double v) {
            return Math.pow(clamp01(v), gamma);
        }

        @Override public double fromLinear(double v) {
            return Math.pow(clamp01(v), 1.0 / gamma);
        }

        @Override public byte[] encodeCurvTag() {
            byte[] b = new byte[14];
            writeTagSig(b, "curv");
            write32Be(b, 8, 1);
            int u8f8 = Math.min(65535, Math.max(1, (int) Math.round(gamma * 256.0)));
            b[12] = (byte) ((u8f8 >> 8) & 0xFF);
            b[13] = (byte) (u8f8 & 0xFF);
            return b;
        }
    }

    private static final class SrgbCurve implements ToneCurve {
        @Override public double toLinear(double v) { return Цвет.decode(clamp01(v)); }
        @Override public double fromLinear(double v) { return Цвет.encode(clamp01(v)); }

        @Override public byte[] encodeCurvTag() {
            int n = 256;
            byte[] b = new byte[12 + n * 2];
            writeTagSig(b, "curv");
            write32Be(b, 8, n);
            for (int i = 0; i < n; i++) {
                double lin = toLinear(i / (double) (n - 1));
                int q = (int) Math.round(clamp01(lin) * 65535.0);
                b[12 + i * 2] = (byte) ((q >> 8) & 0xFF);
                b[12 + i * 2 + 1] = (byte) (q & 0xFF);
            }
            return b;
        }
    }

    private static final class TableCurve implements ToneCurve {
        final double[] lut;
        TableCurve(double[] lut) { this.lut = lut; }

        @Override public double toLinear(double v) {
            v = clamp01(v);
            if (lut.length == 0) return v;
            if (lut.length == 1) return Math.pow(v, lut[0]);
            double pos = v * (lut.length - 1);
            int i0 = Math.min(lut.length - 1, (int) Math.floor(pos));
            int i1 = Math.min(lut.length - 1, i0 + 1);
            double frac = pos - i0;
            return lut[i0] + (lut[i1] - lut[i0]) * frac;
        }

        @Override public double fromLinear(double v) {
            v = clamp01(v);
            if (lut.length == 0) return v;
            if (lut.length == 1) return Math.pow(v, 1.0 / lut[0]);
            int lo = 0, hi = lut.length - 1;
            while (lo < hi - 1) {
                int mid = (lo + hi) >>> 1;
                if (lut[mid] <= v) lo = mid;
                else hi = mid;
            }
            double y0 = lut[lo], y1 = lut[hi];
            double frac = (Math.abs(y1 - y0) < 1e-12) ? 0.0 : (v - y0) / (y1 - y0);
            return clamp01((lo + frac) / (lut.length - 1));
        }

        @Override public byte[] encodeCurvTag() {
            byte[] b = new byte[12 + lut.length * 2];
            writeTagSig(b, "curv");
            write32Be(b, 8, lut.length);
            for (int i = 0; i < lut.length; i++) {
                int q = (int) Math.round(clamp01(lut[i]) * 65535.0);
                b[12 + i * 2] = (byte) ((q >> 8) & 0xFF);
                b[12 + i * 2 + 1] = (byte) (q & 0xFF);
            }
            return b;
        }
    }

    private static final class ParametricCurve implements ToneCurve {
        final int type;
        final double[] p; // up to 7 params

        ParametricCurve(int type, double[] p) {
            this.type = type;
            this.p = p;
        }

        @Override public double toLinear(double x) {
            x = clamp01(x);
            double g = p[0];
            return switch (type) {
                case 0 -> Math.pow(x, g);
                case 1 -> x >= -p[2] / p[1] ? Math.pow(p[1] * x + p[2], g) : 0.0;
                case 2 -> x >= -p[2] / p[1] ? Math.pow(p[1] * x + p[2], g) + p[3] : p[3];
                case 3 -> x >= p[4] ? Math.pow(p[1] * x + p[2], g) : p[3] * x;
                case 4 -> x >= p[4] ? Math.pow(p[1] * x + p[2], g) + p[5] : p[3] * x + p[6];
                default -> x;
            };
        }

        @Override public double fromLinear(double y) {
            y = clamp01(y);
            double lo = 0.0, hi = 1.0;
            for (int i = 0; i < 40; i++) {
                double m = 0.5 * (lo + hi);
                if (toLinear(m) <= y) lo = m;
                else hi = m;
            }
            return 0.5 * (lo + hi);
        }

        @Override public byte[] encodeCurvTag() {
            byte[] b = new byte[12 + p.length * 4];
            writeTagSig(b, "para");
            write16Be(b, 8, type);
            for (int i = 0; i < p.length; i++) write32Be(b, 12 + i * 4, (int)Math.round(p[i] * 65536.0));
            return b;
        }
    }

    private final String описание;
    private final String версия;
    private final String цветовоеПространство;
    private final double[] белаяТочка;
    private final double[][] матрицаВХиз; // columns rXYZ, gXYZ, bXYZ adapted to D50 PCS
    private final double[][] матрицаИзХиз;
    private final ToneCurve rTrc;
    private final ToneCurve gTrc;
    private final ToneCurve bTrc;
    private final byte[] original;

    private ПрофильIcc(
            String описание, String версия, String цветовоеПространство,
            double[] белаяТочка, double[][] матрицаВХиз,
            ToneCurve rTrc, ToneCurve gTrc, ToneCurve bTrc) {
        this(описание, версия, цветовоеПространство, белаяТочка, матрицаВХиз, rTrc, gTrc, bTrc, null);
    }

    private ПрофильIcc(String описание, String версия, String цветовоеПространство,
            double[] белаяТочка, double[][] матрицаВХиз,
            ToneCurve rTrc, ToneCurve gTrc, ToneCurve bTrc, byte[] original) {
        this.original = original;
        this.описание = описание;
        this.версия = версия;
        this.цветовоеПространство = цветовоеПространство;
        this.белаяТочка = Arrays.copyOf(белаяТочка, 3);
        this.матрицаВХиз = матрицаВХиз;
        this.матрицаИзХиз = invert3x3(матрицаВХиз);
        this.rTrc = rTrc;
        this.gTrc = gTrc;
        this.bTrc = bTrc;
    }

    private static ПрофильIcc fromPrimariesD65(
            String name, double rx, double ry, double gx, double gy, double bx, double by, ToneCurve trc) {
        double[][] rgbToXyzD65 = primariesToXyz(rx, ry, gx, gy, bx, by, D65_WHITE);
        double[][] adapt = bradfordMatrix(D65_WHITE, D50_WHITE);
        double[][] rgbToXyzD50 = mul3x3(adapt, rgbToXyzD65);
        return new ПрофильIcc(name, "2.4", "RGB", D65_WHITE, rgbToXyzD50, trc, trc, trc);
    }

    /** Стандартный калиброванный профиль sRGB (IEC 61966-2-1, D65 -> D50 PCS). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПрофильIcc стандартный_сргб() {
        return fromPrimariesD65("sRGB IEC61966-2.1", 0.64, 0.33, 0.30, 0.60, 0.15, 0.06, new SrgbCurve());
    }

    /** Широкоохватный профиль Display P3 (D65, передаточная функция sRGB). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПрофильIcc широкий_п3() {
        return fromPrimariesD65("Display P3", 0.680, 0.320, 0.265, 0.690, 0.150, 0.060, new SrgbCurve());
    }

    /** Профиль Adobe RGB (1998, гамма 563/256 ≈ 2.1992, D65). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПрофильIcc адобе_ргб() {
        return fromPrimariesD65("Adobe RGB (1998)", 0.64, 0.33, 0.21, 0.71, 0.15, 0.06, new GammaCurve(563.0 / 256.0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String описание() { return описание; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String версия() { return версия; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String цветовое_пространство() { return цветовоеПространство; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public double[] белая_точка() { return Arrays.copyOf(белаяТочка, 3); }

    /** Преобразует нормализованные компоненты [0..1] текущего профиля в D50 PCS XYZ. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public double[] в_хиз_пкс(double красный, double зелёный, double синий) {
        double lr = rTrc.toLinear(красный);
        double lg = gTrc.toLinear(зелёный);
        double lb = bTrc.toLinear(синий);
        return new double[] {
                матрицаВХиз[0][0] * lr + матрицаВХиз[0][1] * lg + матрицаВХиз[0][2] * lb,
                матрицаВХиз[1][0] * lr + матрицаВХиз[1][1] * lg + матрицаВХиз[1][2] * lb,
                матрицаВХиз[2][0] * lr + матрицаВХиз[2][1] * lg + матрицаВХиз[2][2] * lb
        };
    }

    /** Преобразует координаты D50 PCS XYZ в цвет текущего профиля (с отсечением в гамут профиля). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Цвет из_хиз_пкс(double[] xyzPcs, int альфа) {
        if (xyzPcs == null || xyzPcs.length < 3) throw new IllegalArgumentException("Ожидается три координаты XYZ");
        double X = xyzPcs[0], Y = xyzPcs[1], Z = xyzPcs[2];
        double lr = матрицаИзХиз[0][0] * X + матрицаИзХиз[0][1] * Y + матрицаИзХиз[0][2] * Z;
        double lg = матрицаИзХиз[1][0] * X + матрицаИзХиз[1][1] * Y + матрицаИзХиз[1][2] * Z;
        double lb = матрицаИзХиз[2][0] * X + матрицаИзХиз[2][1] * Y + матрицаИзХиз[2][2] * Z;
        int r = Цвет.quantize(rTrc.fromLinear(clamp01(lr)));
        int g = Цвет.quantize(gTrc.fromLinear(clamp01(lg)));
        int b = Цвет.quantize(bTrc.fromLinear(clamp01(lb)));
        return Цвет.из_rgba(r, g, b, альфа);
    }

    /** Конвертирует цвет из текущего ICC-профиля в целевой ICC-профиль через D50 PCS XYZ. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Цвет преобразовать(Цвет цвет, ПрофильIcc целевой) {
        Objects.requireNonNull(цвет, "цвет");
        Objects.requireNonNull(целевой, "целевой");
        double[] pcs = в_хиз_пкс(цвет.красный() / 255.0, цвет.зелёный() / 255.0, цвет.синий() / 255.0);
        return целевой.из_хиз_пкс(pcs, цвет.альфа());
    }

    /** Разбирает двоичный профиль ICC (v2 / v4 Matrix-TRC RGB). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПрофильIcc из_байтов(byte[] icc) throws IOException {
        Objects.requireNonNull(icc, "icc");
        if (icc.length < 132) throw new IOException("Слишком короткий заголовок ICC");
        int profileSize = read32Be(icc, 0);
        if (profileSize < 132 || profileSize > icc.length) throw new IOException("Некорректный размер ICC-профиля");
        String acsp = new String(icc, 36, 4, StandardCharsets.US_ASCII);
        if (!"acsp".equals(acsp)) throw new IOException("Неверная сигнатура заголовка ICC ('acsp')");
        int maj = icc[8] & 0xFF, min = (icc[9] >> 4) & 0x0F;
        String ver = maj + "." + min;
        String cs = new String(icc, 16, 4, StandardCharsets.US_ASCII).trim();
        if (!"RGB".equals(cs)) throw new IOException("Поддерживаются только RGB ICC-профили, получено: " + cs);

        int tagCount = read32Be(icc, 128);
        if (tagCount <= 0 || tagCount > 1024 || 132L + tagCount * 12L > profileSize) {
            throw new IOException("Некорректная таблица тегов ICC");
        }
        Map<String, byte[]> tags = new LinkedHashMap<>();
        for (int i = 0; i < tagCount; i++) {
            int p = 132 + i * 12;
            String sig = new String(icc, p, 4, StandardCharsets.US_ASCII);
            int off = read32Be(icc, p + 4);
            int sz = read32Be(icc, p + 8);
            if (off < 132L + tagCount * 12L || sz < 8 || off + (long) sz > profileSize) {
                throw new IOException("Выход тега ICC '" + sig + "' за границы файла");
            }
            if (tags.putIfAbsent(sig, Arrays.copyOfRange(icc, off, off + sz)) != null) throw new IOException("Повторный тег ICC: " + sig);
        }
        double[] wtpt = tags.containsKey("wtpt") ? parseXyzTag(tags.get("wtpt")) : D50_WHITE;
        double[] rXyz = parseRequiredXyz(tags, "rXYZ");
        double[] gXyz = parseRequiredXyz(tags, "gXYZ");
        double[] bXyz = parseRequiredXyz(tags, "bXYZ");
        double[][] mat = {
                {rXyz[0], gXyz[0], bXyz[0]},
                {rXyz[1], gXyz[1], bXyz[1]},
                {rXyz[2], gXyz[2], bXyz[2]}
        };
        ToneCurve rTrc = parseTrcTag(tags.get("rTRC"));
        ToneCurve gTrc = parseTrcTag(tags.get("gTRC"));
        ToneCurve bTrc = parseTrcTag(tags.get("bTRC"));
        String desc = tags.containsKey("desc") ? parseDescTag(tags.get("desc")) : "ICC Profile";
        return new ПрофильIcc(desc, ver, cs, wtpt, mat, rTrc, gTrc, bTrc, Arrays.copyOf(icc, profileSize));
    }

    /** Сериализует профиль в стандартный бинарный формат ICC v2.4 (Matrix-TRC). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] в_байты() {
        if (original != null) return original.clone();
        Map<String, byte[]> tags = new LinkedHashMap<>();
        tags.put("desc", encodeDescTag(описание));
        tags.put("cprt", encodeTextTag("Irkut Base Libraries"));
        tags.put("wtpt", encodeXyzTag(белаяТочка[0], белаяТочка[1], белаяТочка[2]));
        tags.put("rXYZ", encodeXyzTag(матрицаВХиз[0][0], матрицаВХиз[1][0], матрицаВХиз[2][0]));
        tags.put("gXYZ", encodeXyzTag(матрицаВХиз[0][1], матрицаВХиз[1][1], матрицаВХиз[2][1]));
        tags.put("bXYZ", encodeXyzTag(матрицаВХиз[0][2], матрицаВХиз[1][2], матрицаВХиз[2][2]));
        tags.put("rTRC", rTrc.encodeCurvTag());
        tags.put("gTRC", gTrc.encodeCurvTag());
        tags.put("bTRC", bTrc.encodeCurvTag());

        int dirEnd = 132 + tags.size() * 12;
        int curOffset = (dirEnd + 3) & ~3;
        int[] offsets = new int[tags.size()];
        byte[][] payloads = tags.values().toArray(new byte[0][]);
        int i = 0;
        for (byte[] p : payloads) {
            offsets[i++] = curOffset;
            curOffset = (curOffset + p.length + 3) & ~3;
        }

        byte[] out = new byte[curOffset];
        write32Be(out, 0, curOffset);
        writeAscii(out, 4, "IRKT");
        write32Be(out, 8, (rTrc instanceof ParametricCurve || gTrc instanceof ParametricCurve || bTrc instanceof ParametricCurve) ? 0x04300000 : 0x02400000);
        writeAscii(out, 12, "mntr");
        writeAscii(out, 16, "RGB ");
        writeAscii(out, 20, "XYZ ");
        // Date 2026-12-07 00:00:00
        write16Be(out, 24, 2026);
        write16Be(out, 26, 12);
        write16Be(out, 28, 7);
        writeAscii(out, 36, "acsp");
        write32Be(out, 68, (int) Math.round(D50_WHITE[0] * 65536.0));
        write32Be(out, 72, (int) Math.round(D50_WHITE[1] * 65536.0));
        write32Be(out, 76, (int) Math.round(D50_WHITE[2] * 65536.0));
        writeAscii(out, 80, "IRKT");

        write32Be(out, 128, tags.size());
        i = 0;
        for (String sig : tags.keySet()) {
            int entryPos = 132 + i * 12;
            writeAscii(out, entryPos, sig);
            write32Be(out, entryPos + 4, offsets[i]);
            write32Be(out, entryPos + 8, payloads[i].length);
            System.arraycopy(payloads[i], 0, out, offsets[i], payloads[i].length);
            i++;
        }
        return out;
    }

    public void записать(Path путь) throws IOException {
        Objects.requireNonNull(путь, "путь");
        if (путь.toAbsolutePath().getParent() != null) Files.createDirectories(путь.toAbsolutePath().getParent());
        Files.write(путь, в_байты());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПрофильIcc читать(Path путь) throws IOException {
        return из_байтов(Files.readAllBytes(Objects.requireNonNull(путь, "путь")));
    }

    private static double[] parseRequiredXyz(Map<String, byte[]> tags, String sig) throws IOException {
        byte[] d = tags.get(sig);
        if (d == null) throw new IOException("Отсутствует обязательный тег ICC: " + sig);
        return parseXyzTag(d);
    }

    private static double[] parseXyzTag(byte[] b) throws IOException {
        if (b.length < 20 || !"XYZ ".equals(new String(b, 0, 4, StandardCharsets.US_ASCII))) {
            throw new IOException("Ожидался XYZ-тег ICC");
        }
        return new double[] {readS15F16(b, 8), readS15F16(b, 12), readS15F16(b, 16)};
    }

    private static ToneCurve parseTrcTag(byte[] b) throws IOException {
        if (b == null || b.length < 12) throw new IOException("Отсутствует или повреждён TRC-тег ICC");
        String sig = new String(b, 0, 4, StandardCharsets.US_ASCII);
        if ("curv".equals(sig)) {
            int count = read32Be(b, 8);
            if (count == 0) return new GammaCurve(1.0);
            if (count == 1) {
                if (b.length < 14) throw new IOException("Усечённый curv-тег ICC");
                int u8f8 = ((b[12] & 0xFF) << 8) | (b[13] & 0xFF);
                return new GammaCurve(u8f8 / 256.0);
            }
            if (count < 0 || count > 65536 || 12L + count * 2L > b.length) throw new IOException("Переполнение таблицы curv ICC");
            double[] lut = new double[count];
            for (int i = 0; i < count; i++) {
                int v = ((b[12 + i * 2] & 0xFF) << 8) | (b[13 + i * 2] & 0xFF);
                lut[i] = v / 65535.0;
            }
            return new TableCurve(lut);
        } else if ("para".equals(sig)) {
            int fnType = ((b[8] & 0xFF) << 8) | (b[9] & 0xFF);
            int numParams = switch (fnType) { case 0 -> 1; case 1 -> 3; case 2 -> 4; case 3 -> 5; case 4 -> 7; default -> throw new IOException("Неизвестный тип para ICC: " + fnType); };
            if (12 + numParams * 4 > b.length) throw new IOException("Усечённый para-тег ICC");
            double[] params = new double[numParams];
            for (int i = 0; i < numParams; i++) params[i] = readS15F16(b, 12 + i * 4);
            return new ParametricCurve(fnType, params);
        }
        throw new IOException("Неподдерживаемый TRC-тег ICC: " + sig);
    }

    private static String parseDescTag(byte[] b) {
        String sig = new String(b, 0, 4, StandardCharsets.US_ASCII);
        if ("desc".equals(sig) && b.length >= 12) {
            int len = read32Be(b, 8);
            int avail = Math.min(Math.max(0, len - 1), b.length - 12);
            return new String(b, 12, avail, StandardCharsets.US_ASCII).trim();
        }
        if ("mluc".equals(sig) && b.length >= 28) {
            int strLen = read32Be(b, 20);
            int strOff = read32Be(b, 24);
            if (strOff >= 28 && strLen >= 0 && (long)strOff + strLen <= b.length) {
                return new String(b, strOff, strLen, StandardCharsets.UTF_16BE).trim();
            }
        }
        return "ICC Profile";
    }

    private static byte[] encodeXyzTag(double x, double y, double z) {
        byte[] b = new byte[20];
        writeTagSig(b, "XYZ ");
        write32Be(b, 8, (int) Math.round(x * 65536.0));
        write32Be(b, 12, (int) Math.round(y * 65536.0));
        write32Be(b, 16, (int) Math.round(z * 65536.0));
        return b;
    }

    private static byte[] encodeTextTag(String text) {
        byte[] ascii = text.getBytes(StandardCharsets.US_ASCII);
        byte[] b = new byte[8 + ascii.length + 1];
        writeTagSig(b, "text");
        System.arraycopy(ascii, 0, b, 8, ascii.length);
        return b;
    }

    private static byte[] encodeDescTag(String text) {
        byte[] ascii = text.getBytes(StandardCharsets.US_ASCII);
        var out = new ByteArrayOutputStream();
        byte[] head = new byte[12];
        writeTagSig(head, "desc");
        write32Be(head, 8, ascii.length + 1);
        out.writeBytes(head);
        out.writeBytes(ascii);
        out.write(0);
        out.writeBytes(new byte[75]); // Unicode(8) + ScriptCode(67) empty fields per ICC v2 desc spec
        return out.toByteArray();
    }

    private static double[][] primariesToXyz(double rx, double ry, double gx, double gy, double bx, double by, double[] wp) {
        double xr = rx / ry, yr = 1.0, zr = (1.0 - rx - ry) / ry;
        double xg = gx / gy, yg = 1.0, zg = (1.0 - gx - gy) / gy;
        double xb = bx / by, yb = 1.0, zb = (1.0 - bx - by) / by;
        double[][] m = {{xr, xg, xb}, {yr, yg, yb}, {zr, zg, zb}};
        double[][] inv = invert3x3(m);
        double sr = inv[0][0] * wp[0] + inv[0][1] * wp[1] + inv[0][2] * wp[2];
        double sg = inv[1][0] * wp[0] + inv[1][1] * wp[1] + inv[1][2] * wp[2];
        double sb = inv[2][0] * wp[0] + inv[2][1] * wp[1] + inv[2][2] * wp[2];
        return new double[][] {
                {sr * xr, sg * xg, sb * xb},
                {sr * yr, sg * yg, sb * yb},
                {sr * zr, sg * zg, sb * zb}
        };
    }

    private static double[][] bradfordMatrix(double[] srcW, double[] dstW) {
        double[] lmsS = mulVec(BRADFORD, srcW);
        double[] lmsD = mulVec(BRADFORD, dstW);
        double[][] diag = {
                {lmsD[0] / lmsS[0], 0, 0},
                {0, lmsD[1] / lmsS[1], 0},
                {0, 0, lmsD[2] / lmsS[2]}
        };
        return mul3x3(BRADFORD_INV, mul3x3(diag, BRADFORD));
    }

    private static double[] mulVec(double[][] m, double[] v) {
        return new double[] {
                m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
                m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
                m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2]
        };
    }

    private static double[][] mul3x3(double[][] a, double[][] b) {
        double[][] r = new double[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
            }
        }
        return r;
    }

    private static double[][] invert3x3(double[][] m) {
        double a = m[0][0], b = m[0][1], c = m[0][2];
        double d = m[1][0], e = m[1][1], f = m[1][2];
        double g = m[2][0], h = m[2][1], i = m[2][2];
        double A = e * i - f * h, B = -(d * i - f * g), C = d * h - e * g;
        double D = -(b * i - c * h), E = a * i - c * g, F = -(a * h - b * g);
        double G = b * f - c * e, H = -(a * f - c * d), I = a * e - b * d;
        double det = a * A + b * B + c * C;
        if (Math.abs(det) < 1e-12) throw new IllegalArgumentException("Вырожденная матрица ICC");
        double invDet = 1.0 / det;
        return new double[][] {
                {A * invDet, D * invDet, G * invDet},
                {B * invDet, E * invDet, H * invDet},
                {C * invDet, F * invDet, I * invDet}
        };
    }

    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
    private static void writeTagSig(byte[] b, String s) { writeAscii(b, 0, s); }
    private static void writeAscii(byte[] b, int off, String s) {
        byte[] a = s.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(a, 0, b, off, Math.min(4, a.length));
    }
    private static void write16Be(byte[] b, int o, int v) { b[o] = (byte) ((v >> 8) & 0xFF); b[o + 1] = (byte) (v & 0xFF); }
    private static void write32Be(byte[] b, int o, int v) {
        b[o] = (byte) ((v >>> 24) & 0xFF); b[o + 1] = (byte) ((v >>> 16) & 0xFF);
        b[o + 2] = (byte) ((v >>> 8) & 0xFF); b[o + 3] = (byte) (v & 0xFF);
    }
    private static int read32Be(byte[] b, int o) {
        return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF);
    }
    private static double readS15F16(byte[] b, int o) {
        int raw = read32Be(b, o); // signed 32-bit!
        return raw / 65536.0;
    }
}
