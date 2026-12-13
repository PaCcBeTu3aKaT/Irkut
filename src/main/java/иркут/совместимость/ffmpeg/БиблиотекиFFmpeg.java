package иркут.совместимость.ffmpeg;

import иркут.рантайм.IrkutMetadata;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.file.*;
import java.util.*;

/**
 * Экспериментальная FFM (Project Panama) привязка к нативным разделяемым библиотекам FFmpeg 7.x
 * ({@code libavformat}/{@code libavcodec}/{@code libavutil}/{@code libswscale}) без промежуточного C-кода.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.ffmpeg")
public final class БиблиотекиFFmpeg {
    public static final StructLayout AV_RATIONAL_LAYOUT = MemoryLayout.structLayout(
            ValueLayout.JAVA_INT.withName("num"),
            ValueLayout.JAVA_INT.withName("den")
    );

    private static final Linker LINKER = Linker.nativeLinker();

    private final РаскладкаFFmpeg layout;
    private final SymbolLookup avformat;
    private final SymbolLookup avcodec;
    private final SymbolLookup avutil;
    private final SymbolLookup swscale;

    final MethodHandle avformat_version;
    final MethodHandle avcodec_version;
    final MethodHandle avutil_version;
    final MethodHandle swscale_version;

    final MethodHandle av_dict_set;
    final MethodHandle av_dict_free;
    final MethodHandle avformat_open_input;
    final MethodHandle avformat_find_stream_info;
    final MethodHandle av_find_best_stream;
    final MethodHandle avformat_close_input;
    final MethodHandle avformat_seek_file;
    final MethodHandle av_seek_frame;
    final MethodHandle av_read_frame;

    final MethodHandle avcodec_alloc_context3;
    final MethodHandle avcodec_parameters_to_context;
    final MethodHandle avcodec_open2;
    final MethodHandle avcodec_send_packet;
    final MethodHandle avcodec_receive_frame;
    final MethodHandle avcodec_flush_buffers;
    final MethodHandle avcodec_free_context;

    final MethodHandle av_frame_alloc;
    final MethodHandle av_frame_unref;
    final MethodHandle av_frame_free;
    final MethodHandle av_frame_get_side_data;
    final MethodHandle av_packet_alloc;
    final MethodHandle av_packet_unref;
    final MethodHandle av_packet_free;

    final MethodHandle av_get_pix_fmt;
    final MethodHandle av_image_get_buffer_size;
    final MethodHandle av_image_copy_to_buffer;
    final MethodHandle av_image_fill_arrays;
    final MethodHandle av_rescale_q;
    final MethodHandle av_strerror;

    final MethodHandle sws_getCachedContext;
    final MethodHandle sws_getCoefficients;
    final MethodHandle sws_setColorspaceDetails;
    final MethodHandle sws_scale;
    final MethodHandle sws_freeContext;

    private БиблиотекиFFmpeg(
            SymbolLookup avformat,
            SymbolLookup avcodec,
            SymbolLookup avutil,
            SymbolLookup swscale,
            РаскладкаFFmpeg layout) {
        this.avformat = Objects.requireNonNull(avformat, "avformat");
        this.avcodec = Objects.requireNonNull(avcodec, "avcodec");
        this.avutil = Objects.requireNonNull(avutil, "avutil");
        this.swscale = Objects.requireNonNull(swscale, "swscale");
        this.layout = Objects.requireNonNull(layout, "layout");

        this.avformat_version = downcall(avformat, "avformat_version", FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.avcodec_version = downcall(avcodec, "avcodec_version", FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.avutil_version = downcall(avutil, "avutil_version", FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.swscale_version = downcall(swscale, "swscale_version", FunctionDescriptor.of(ValueLayout.JAVA_INT));
        проверить_версии();

        var PTR = ValueLayout.ADDRESS;
        var I32 = ValueLayout.JAVA_INT;
        var I64 = ValueLayout.JAVA_LONG;
        var F64 = ValueLayout.JAVA_DOUBLE;

        this.av_dict_set = downcall(avutil, "av_dict_set", FunctionDescriptor.of(I32, PTR, PTR, PTR, I32));
        this.av_dict_free = downcall(avutil, "av_dict_free", FunctionDescriptor.ofVoid(PTR));
        this.avformat_open_input = downcall(avformat, "avformat_open_input", FunctionDescriptor.of(I32, PTR, PTR, PTR, PTR));
        this.avformat_find_stream_info = downcall(avformat, "avformat_find_stream_info", FunctionDescriptor.of(I32, PTR, PTR));
        this.av_find_best_stream = downcall(avformat, "av_find_best_stream", FunctionDescriptor.of(I32, PTR, I32, I32, I32, PTR, I32));
        this.avformat_close_input = downcall(avformat, "avformat_close_input", FunctionDescriptor.ofVoid(PTR));
        this.avformat_seek_file = downcall(avformat, "avformat_seek_file", FunctionDescriptor.of(I32, PTR, I32, I64, I64, I64, I32));
        this.av_seek_frame = downcall(avformat, "av_seek_frame", FunctionDescriptor.of(I32, PTR, I32, I64, I32));
        this.av_read_frame = downcall(avformat, "av_read_frame", FunctionDescriptor.of(I32, PTR, PTR));

        this.avcodec_alloc_context3 = downcall(avcodec, "avcodec_alloc_context3", FunctionDescriptor.of(PTR, PTR));
        this.avcodec_parameters_to_context = downcall(avcodec, "avcodec_parameters_to_context", FunctionDescriptor.of(I32, PTR, PTR));
        this.avcodec_open2 = downcall(avcodec, "avcodec_open2", FunctionDescriptor.of(I32, PTR, PTR, PTR));
        this.avcodec_send_packet = downcall(avcodec, "avcodec_send_packet", FunctionDescriptor.of(I32, PTR, PTR));
        this.avcodec_receive_frame = downcall(avcodec, "avcodec_receive_frame", FunctionDescriptor.of(I32, PTR, PTR));
        this.avcodec_flush_buffers = downcall(avcodec, "avcodec_flush_buffers", FunctionDescriptor.ofVoid(PTR));
        this.avcodec_free_context = downcall(avcodec, "avcodec_free_context", FunctionDescriptor.ofVoid(PTR));

        this.av_frame_alloc = downcall(avutil, "av_frame_alloc", FunctionDescriptor.of(PTR));
        this.av_frame_unref = downcall(avutil, "av_frame_unref", FunctionDescriptor.ofVoid(PTR));
        this.av_frame_free = downcall(avutil, "av_frame_free", FunctionDescriptor.ofVoid(PTR));
        this.av_frame_get_side_data = downcall(avutil, "av_frame_get_side_data", FunctionDescriptor.of(PTR, PTR, I32));
        this.av_packet_alloc = downcall(avcodec, "av_packet_alloc", FunctionDescriptor.of(PTR));
        this.av_packet_unref = downcall(avcodec, "av_packet_unref", FunctionDescriptor.ofVoid(PTR));
        this.av_packet_free = downcall(avcodec, "av_packet_free", FunctionDescriptor.ofVoid(PTR));

        this.av_get_pix_fmt = downcall(avutil, "av_get_pix_fmt", FunctionDescriptor.of(I32, PTR));
        this.av_image_get_buffer_size = downcall(avutil, "av_image_get_buffer_size", FunctionDescriptor.of(I32, I32, I32, I32, I32));
        this.av_image_copy_to_buffer = downcall(avutil, "av_image_copy_to_buffer", FunctionDescriptor.of(I32, PTR, I32, PTR, PTR, I32, I32, I32, I32));
        this.av_image_fill_arrays = downcall(avutil, "av_image_fill_arrays", FunctionDescriptor.of(I32, PTR, PTR, PTR, I32, I32, I32, I32));
        this.av_rescale_q = downcall(avutil, "av_rescale_q", FunctionDescriptor.of(I64, I64, AV_RATIONAL_LAYOUT, AV_RATIONAL_LAYOUT));
        this.av_strerror = downcall(avutil, "av_strerror", FunctionDescriptor.of(I32, I32, PTR, ValueLayout.JAVA_LONG));

        this.sws_getCachedContext = downcall(swscale, "sws_getCachedContext",
                FunctionDescriptor.of(PTR, PTR, I32, I32, I32, I32, I32, I32, I32, PTR, PTR, PTR));
        this.sws_getCoefficients = downcall(swscale, "sws_getCoefficients", FunctionDescriptor.of(PTR, I32));
        this.sws_setColorspaceDetails = downcall(swscale, "sws_setColorspaceDetails",
                FunctionDescriptor.of(I32, PTR, PTR, I32, PTR, I32, I32, I32, I32));
        this.sws_scale = downcall(swscale, "sws_scale", FunctionDescriptor.of(I32, PTR, PTR, PTR, I32, I32, PTR, PTR));
        this.sws_freeContext = downcall(swscale, "sws_freeContext", FunctionDescriptor.ofVoid(PTR));
        // Подтверждаем, что layout включает F64 для возможных будущих расширений.
        Objects.requireNonNull(F64);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static БиблиотекиFFmpeg системные() {
        throw new IllegalStateException("Прямой FFM-декодер отключён: ABI нативных структур не подтверждён. Используйте КодекРасширенногоВидеоFFmpeg.декодировать");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static БиблиотекиFFmpeg из_каталога(Path каталог) {
        Objects.requireNonNull(каталог, "каталог");
        Path dir = каталог.toAbsolutePath().normalize();
        if (!Files.isDirectory(dir)) {
            throw new IllegalArgumentException("Каталог FFmpeg не найден: " + dir);
        }
        throw new IllegalStateException("Прямой FFM-декодер отключён: ABI нативных структур не подтверждён. Используйте КодекРасширенногоВидеоFFmpeg.декодировать");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static БиблиотекиFFmpeg из_источников(
            SymbolLookup avformat,
            SymbolLookup avcodec,
            SymbolLookup avutil,
            SymbolLookup swscale,
            РаскладкаFFmpeg раскладка) {
        return new БиблиотекиFFmpeg(avformat, avcodec, avutil, swscale, раскладка);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public РаскладкаFFmpeg раскладка() {
        return layout;
    }

    private void проверить_версии() {
        try {
            int f = (int) avformat_version.invokeExact() >>> 16;
            int c = (int) avcodec_version.invokeExact() >>> 16;
            int u = (int) avutil_version.invokeExact() >>> 16;
            int s = (int) swscale_version.invokeExact() >>> 16;
            if (f != layout.версия_формата() || c != layout.версия_кодека()
                    || u != layout.версия_утилит() || s != layout.версия_масштаба()) {
                throw new IllegalStateException(String.format(
                        Locale.ROOT,
                        "Несовместимая версия ABI FFmpeg: получено %d/%d/%d/%d, ожидалось %d/%d/%d/%d",
                        f, c, u, s,
                        layout.версия_формата(), layout.версия_кодека(), layout.версия_утилит(), layout.версия_масштаба()));
            }
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("Ошибка проверки версий FFmpeg через FFM", t);
        }
    }

    private static MethodHandle downcall(SymbolLookup lookup, String symbol, FunctionDescriptor desc) {
        MemorySegment addr = lookup.find(symbol)
                .orElseThrow(() -> new UnsatisfiedLinkError("Не найден символ FFmpeg: " + symbol));
        return LINKER.downcallHandle(addr, desc);
    }

    private static SymbolLookup loadLibrary(String baseName, int major) {
        Arena arena = Arena.global();
        for (String candidate : libraryNames(baseName, major)) {
            try {
                return SymbolLookup.libraryLookup(candidate, arena);
            } catch (IllegalArgumentException ignored) {
            }
        }
        throw new UnsatisfiedLinkError("Не найдена разделяемая библиотека FFmpeg: " + baseName + " (" + major + ")");
    }

    private static SymbolLookup loadFromDir(Path dir, String baseName, int major) {
        Arena arena = Arena.global();
        for (String candidate : libraryNames(baseName, major)) {
            Path p = dir.resolve(candidate);
            if (Files.isRegularFile(p)) {
                return SymbolLookup.libraryLookup(p, arena);
            }
        }
        throw new UnsatisfiedLinkError("Не найден файл библиотеки FFmpeg в " + dir + ": " + baseName + " (" + major + ")");
    }

    private static List<String> libraryNames(String base, int major) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return List.of(base + "-" + major + ".dll", "lib" + base + "-" + major + ".dll", base + ".dll", "lib" + base + ".dll");
        }
        if (os.contains("mac") || os.contains("darwin")) {
            return List.of("lib" + base + "." + major + ".dylib", "lib" + base + ".dylib");
        }
        return List.of("lib" + base + ".so." + major, "lib" + base + ".so");
    }

    String строка_ошибки(Arena arena, int код) {
        try {
            MemorySegment buf = arena.allocate(256);
            int r = (int) av_strerror.invokeExact(код, buf, 256L);
            if (r == 0) {
                return buf.getString(0);
            }
        } catch (Throwable ignored) {
        }
        return "код FFmpeg " + код;
    }
}
