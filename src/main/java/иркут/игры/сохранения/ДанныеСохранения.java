package иркут.игры.сохранения;

import иркут.рантайм.IrkutMetadata;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.zip.CRC32;

/**
 * Версионированный контейнер игровых данных с бинарной сериализацией и контрольной суммой CRC32.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сохранения")
public final class ДанныеСохранения {
    private static final byte[] MAGIC = { 'I', 'R', 'K', 'S' };
    private static final short FORMAT_VERSION = 1;
    private static final byte TYPE_INT = 1;
    private static final byte TYPE_LONG = 2;
    private static final byte TYPE_DOUBLE = 3;
    private static final byte TYPE_BOOLEAN = 4;
    private static final byte TYPE_STRING = 5;
    private static final byte TYPE_STRING_LIST = 6;
    private static final byte TYPE_DOUBLE_LIST = 7;
    private static final byte TYPE_SECTION = 8;

    private int version;
    private String title;
    private long timestampMillis;
    private final Map<String, Object> entries = new LinkedHashMap<>();

    public ДанныеСохранения() {
        this(1, "");
    }

    public ДанныеСохранения(int версия, String название) {
        if (версия < 1) {
            throw new IllegalArgumentException("Версия сохранения должна быть >= 1: " + версия);
        }
        this.version = версия;
        this.title = Objects.requireNonNull(название, "название");
        this.timestampMillis = System.currentTimeMillis();
    }

    public int версия() { return version; }
    public void версия(int версия) {
        if (версия < 1) {
            throw new IllegalArgumentException("Версия сохранения должна быть >= 1: " + версия);
        }
        this.version = версия;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() { return title; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void название(String название) { this.title = Objects.requireNonNull(название, "название"); }

    public long метка_времени() { return timestampMillis; }
    public void метка_времени(long миллисекунды) { this.timestampMillis = миллисекунды; }

    private static String checkKey(String key) {
        Objects.requireNonNull(key, "ключ");
        if (key.isBlank()) {
            throw new IllegalArgumentException("Пустой ключ сохранения");
        }
        return key;
    }

    public boolean есть(String ключ) {
        return entries.containsKey(checkKey(ключ));
    }

    public boolean удалить(String ключ) {
        return entries.remove(checkKey(ключ)) != null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> ключи() {
        return List.copyOf(entries.keySet());
    }

    public void очистить() {
        entries.clear();
    }

    public void установить(String ключ, int значение) { entries.put(checkKey(ключ), значение); }
    public void установить(String ключ, long значение) { entries.put(checkKey(ключ), значение); }
    public void установить(String ключ, double значение) {
        if (!Double.isFinite(значение)) {
            throw new IllegalArgumentException("Неконечное значение для сохранения: " + значение);
        }
        entries.put(checkKey(ключ), значение);
    }
    public void установить(String ключ, boolean значение) { entries.put(checkKey(ключ), значение); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить(String ключ, String значение) {
        entries.put(checkKey(ключ), Objects.requireNonNull(значение, "значение"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить_список_строк(String ключ, List<String> значения) {
        Objects.requireNonNull(значения, "значения");
        List<String> copy = new ArrayList<>(значения.size());
        for (String item : значения) {
            copy.add(Objects.requireNonNull(item, "элемент"));
        }
        entries.put(checkKey(ключ), List.copyOf(copy));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить_список_чисел(String ключ, List<Double> значения) {
        Objects.requireNonNull(значения, "значения");
        List<Double> copy = new ArrayList<>(значения.size());
        for (Double item : значения) {
            Objects.requireNonNull(item, "элемент");
            if (!Double.isFinite(item)) {
                throw new IllegalArgumentException("Неконечное число в списке: " + item);
            }
            copy.add(item);
        }
        entries.put(checkKey(ключ), List.copyOf(copy));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить(String ключ, ДанныеСохранения данные) {
        Objects.requireNonNull(данные, "данные");
        if (данные == this) {
            throw new IllegalArgumentException("Циклическая ссылка на себя недопустима");
        }
        entries.put(checkKey(ключ), данные);
    }

    public int целое32(String ключ, int по_умолчанию) {
        Object v = entries.get(checkKey(ключ));
        return v instanceof Number n ? n.intValue() : по_умолчанию;
    }

    public long целое64(String ключ, long по_умолчанию) {
        Object v = entries.get(checkKey(ключ));
        return v instanceof Number n ? n.longValue() : по_умолчанию;
    }

    public double дробное64(String ключ, double по_умолчанию) {
        Object v = entries.get(checkKey(ключ));
        return v instanceof Number n ? n.doubleValue() : по_умолчанию;
    }

    public boolean логическое(String ключ, boolean по_умолчанию) {
        Object v = entries.get(checkKey(ключ));
        return v instanceof Boolean b ? b : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String ключ, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        Object v = entries.get(checkKey(ключ));
        return v instanceof String s ? s : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    @SuppressWarnings("unchecked")
    public List<String> список_строк(String ключ) {
        Object v = entries.get(checkKey(ключ));
        if (v instanceof List<?> list && (list.isEmpty() || list.get(0) instanceof String)) {
            return (List<String>) list;
        }
        return List.of();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    @SuppressWarnings("unchecked")
    public List<Double> список_чисел(String ключ) {
        Object v = entries.get(checkKey(ключ));
        if (v instanceof List<?> list && (list.isEmpty() || list.get(0) instanceof Double)) {
            return (List<Double>) list;
        }
        return List.of();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ДанныеСохранения раздел(String ключ) {
        Object v = entries.get(checkKey(ключ));
        if (v instanceof ДанныеСохранения section) {
            return section;
        }
        throw new NoSuchElementException("Раздел сохранения не найден: " + ключ);
    }

    public ДанныеСохранения найти_раздел(String ключ) {
        Object v = entries.get(checkKey(ключ));
        return v instanceof ДанныеСохранения section ? section : null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] в_байты() throws IOException {
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(payload)) {
            out.write(MAGIC);
            out.writeShort(FORMAT_VERSION);
            out.writeInt(version);
            out.writeLong(timestampMillis);
            writeString(out, title);
            writeMap(out, entries);
        }
        byte[] raw = payload.toByteArray();
        CRC32 crc = new CRC32();
        crc.update(raw);
        ByteArrayOutputStream full = new ByteArrayOutputStream(raw.length + 8);
        try (DataOutputStream out = new DataOutputStream(full)) {
            out.write(raw);
            out.writeLong(crc.getValue());
        }
        return full.toByteArray();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean проверить_целостность(byte[] байты) {
        Objects.requireNonNull(байты, "байты");
        if (байты.length < 4 + 2 + 4 + 8 + 4 + 4 + 8) {
            return false;
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (байты[i] != MAGIC[i]) {
                return false;
            }
        }
        int payloadLen = байты.length - 8;
        CRC32 crc = new CRC32();
        crc.update(байты, 0, payloadLen);
        long expected = crc.getValue();
        long stored = 0L;
        for (int i = 0; i < 8; i++) {
            stored = (stored << 8) | (байты[payloadLen + i] & 0xFFL);
        }
        return expected == stored;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ДанныеСохранения из_байтов(byte[] байты) throws IOException {
        Objects.requireNonNull(байты, "байты");
        if (!проверить_целостность(байты)) {
            throw new IOException("Повреждённый файл сохранения или неверная контрольная сумма");
        }
        int payloadLen = байты.length - 8;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(байты, 0, payloadLen))) {
            byte[] magic = in.readNBytes(4);
            if (magic.length != 4) {
                throw new IOException("Некорректный заголовок сохранения");
            }
            short fmt = in.readShort();
            if (fmt != FORMAT_VERSION) {
                throw new IOException("Неподдерживаемая версия формата сохранения: " + fmt);
            }
            int ver = in.readInt();
            long ts = in.readLong();
            String name = readString(in, payloadLen);
            ДанныеСохранения data = new ДанныеСохранения(ver, name);
            data.timestampMillis = ts;
            readMapInto(in, data.entries, payloadLen, 0);
            return data;
        }
    }

    private static void writeString(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in, int maxLen) throws IOException {
        int len = in.readInt();
        if (len < 0 || len > maxLen) {
            throw new IOException("Некорректная длина строки в сохранении: " + len);
        }
        byte[] bytes = in.readNBytes(len);
        if (bytes.length != len) {
            throw new IOException("Неожиданный конец сохранения при чтении строки");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writeMap(DataOutputStream out, Map<String, Object> map) throws IOException {
        out.writeInt(map.size());
        for (Map.Entry<String, Object> e : map.entrySet()) {
            writeString(out, e.getKey());
            Object v = e.getValue();
            if (v instanceof Integer iv) {
                out.writeByte(TYPE_INT);
                out.writeInt(iv);
            } else if (v instanceof Long lv) {
                out.writeByte(TYPE_LONG);
                out.writeLong(lv);
            } else if (v instanceof Double dv) {
                out.writeByte(TYPE_DOUBLE);
                out.writeDouble(dv);
            } else if (v instanceof Boolean bv) {
                out.writeByte(TYPE_BOOLEAN);
                out.writeBoolean(bv);
            } else if (v instanceof String sv) {
                out.writeByte(TYPE_STRING);
                writeString(out, sv);
            } else if (v instanceof ДанныеСохранения sec) {
                out.writeByte(TYPE_SECTION);
                out.writeInt(sec.version);
                out.writeLong(sec.timestampMillis);
                writeString(out, sec.title);
                writeMap(out, sec.entries);
            } else if (v instanceof List<?> list) {
                if (list.isEmpty() || list.get(0) instanceof String) {
                    out.writeByte(TYPE_STRING_LIST);
                    out.writeInt(list.size());
                    for (Object item : list) {
                        writeString(out, (String) item);
                    }
                } else {
                    out.writeByte(TYPE_DOUBLE_LIST);
                    out.writeInt(list.size());
                    for (Object item : list) {
                        out.writeDouble((Double) item);
                    }
                }
            } else {
                throw new IOException("Неподдерживаемый тип значения в сохранении: " + v);
            }
        }
    }

    private static void readMapInto(DataInputStream in, Map<String, Object> target, int maxLen, int depth) throws IOException {
        if (depth > 32) {
            throw new IOException("Слишком глубокая вложенность разделов сохранения");
        }
        int count = in.readInt();
        if (count < 0 || count > maxLen) {
            throw new IOException("Некорректное число записей сохранения: " + count);
        }
        for (int i = 0; i < count; i++) {
            String key = readString(in, maxLen);
            byte type = in.readByte();
            Object val = switch (type) {
                case TYPE_INT -> in.readInt();
                case TYPE_LONG -> in.readLong();
                case TYPE_DOUBLE -> in.readDouble();
                case TYPE_BOOLEAN -> in.readBoolean();
                case TYPE_STRING -> readString(in, maxLen);
                case TYPE_STRING_LIST -> {
                    int n = in.readInt();
                    if (n < 0 || n > maxLen) throw new IOException("Некорректный размер списка строк");
                    List<String> list = new ArrayList<>(n);
                    for (int j = 0; j < n; j++) list.add(readString(in, maxLen));
                    yield List.copyOf(list);
                }
                case TYPE_DOUBLE_LIST -> {
                    int n = in.readInt();
                    if (n < 0 || n > maxLen) throw new IOException("Некорректный размер списка чисел");
                    List<Double> list = new ArrayList<>(n);
                    for (int j = 0; j < n; j++) list.add(in.readDouble());
                    yield List.copyOf(list);
                }
                case TYPE_SECTION -> {
                    int secVer = in.readInt();
                    long secTs = in.readLong();
                    String secTitle = readString(in, maxLen);
                    ДанныеСохранения sec = new ДанныеСохранения(secVer, secTitle);
                    sec.timestampMillis = secTs;
                    readMapInto(in, sec.entries, maxLen, depth + 1);
                    yield sec;
                }
                default -> throw new IOException("Неизвестный тег типа сохранения: " + type);
            };
            target.put(key, val);
        }
    }
}
