package иркут.совместимость.ffmpeg;

import иркут.рантайм.IrkutMetadata;

/**
 * Конфигурируемая таблица ABI и смещений структур FFmpeg 7.x (61/61/59/8) для прямого FFM-доступа без C-моста.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.ffmpeg")
public record РаскладкаFFmpeg(
        int версия_формата,
        int версия_кодека,
        int версия_утилит,
        int версия_масштаба,
        int ошибка_eagain,
        int ошибка_eof,
        int флаг_ключевого_кадра,
        int side_data_mastering,
        int side_data_cll,
        long смещение_fmt_число_потоков,
        long смещение_fmt_потоки,
        long смещение_fmt_начало,
        long смещение_stream_time_base,
        long смещение_stream_начало,
        long смещение_stream_codecpar,
        long смещение_ctx_ширина,
        long смещение_ctx_высота,
        long смещение_ctx_pkt_timebase,
        long смещение_ctx_потоки,
        long смещение_pkt_индекс_потока,
        long смещение_frame_данные,
        long смещение_frame_шаги,
        long смещение_frame_ширина,
        long смещение_frame_высота,
        long смещение_frame_формат,
        long смещение_frame_pts,
        long смещение_frame_best_pts,
        long смещение_frame_pkt_dts,
        long смещение_frame_длительность,
        long смещение_frame_флаги,
        long смещение_frame_диапазон,
        long смещение_frame_матрица,
        long смещение_frame_праймарис,
        long смещение_frame_передача
) {
    private static final int MKTAG_EOF = -('E' | ('O' << 8) | ('F' << 16) | (' ' << 24));

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static РаскладкаFFmpeg ffmpeg7_x64() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        int eagain = (os.contains("mac") || os.contains("darwin")) ? -35 : -11;
        return new РаскладкаFFmpeg(
                61, 61, 59, 8,
                eagain,
                MKTAG_EOF,
                2,    // AV_FRAME_FLAG_KEY (1 << 1)
                11,   // AV_FRAME_DATA_MASTERING_DISPLAY_METADATA
                14,   // AV_FRAME_DATA_CONTENT_LIGHT_LEVEL
                // AVFormatContext
                44L,   // nb_streams
                48L,   // streams (AVStream **)
                1088L, // start_time
                // AVStream
                48L,   // time_base (AVRational)
                56L,   // start_time (int64)
                208L,  // codecpar (AVCodecParameters *)
                // AVCodecContext
                128L,  // width
                132L,  // height
                896L,  // pkt_timebase
                688L,  // thread_count
                // AVPacket
                36L,   // stream_index
                // AVFrame
                0L,    // data[8]
                64L,   // linesize[8]
                104L,  // width
                108L,  // height
                116L,  // format
                136L,  // pts
                296L,  // best_effort_timestamp
                144L,  // pkt_dts
                152L,  // duration
                248L,  // flags
                360L,  // color_range
                368L,  // colorspace
                364L,  // color_primaries
                372L   // color_trc
        );
    }
}
