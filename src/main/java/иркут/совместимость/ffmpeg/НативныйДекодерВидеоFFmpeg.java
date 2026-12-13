package иркут.совместимость.ffmpeg;

import иркут.рантайм.IrkutMetadata;
import иркут.видео.*;
import java.io.*;
import java.lang.foreign.*;
import java.nio.file.*;
import java.util.*;

/**
 * Прямой нативный декодер видео на базе Project Panama FFM ({@code libavformat}/{@code libavcodec}/{@code libswscale}).
 * Работает внутри процесса JVM с записью кадров напрямую в off-heap память {@link ПулКадров} без C-моста.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.совместимость.ffmpeg")
public final class НативныйДекодерВидеоFFmpeg implements ИсточникПоверхностей {
    private static final int AVMEDIA_TYPE_VIDEO = 0;
    private static final long AV_NOPTS_VALUE = Long.MIN_VALUE;
    private static final long AV_TIME_BASE = 1_000_000L;
    private static final int AVSEEK_FLAG_BACKWARD = 1;
    private static final int SWS_BILINEAR = 2;

    private final БиблиотекиFFmpeg ff;
    private final РаскладкаFFmpeg l;
    private final String path;
    private final ПулКадров pool;
    private final ФорматПикселей format;
    private final long timeoutMs;

    private final Arena arena;
    private final MemorySegment fmtPtrCell;
    private final MemorySegment codecPtrCell;
    private final MemorySegment optPtrCell;
    private final MemorySegment planesPtr;
    private final MemorySegment stridesPtr;
    private final MemorySegment frameSrcDataPtrs;
    private final MemorySegment frameSrcLinesizes;
    private final MemorySegment avTimeBaseQ;

    private MemorySegment fmtCtx = MemorySegment.NULL;
    private MemorySegment decCtx = MemorySegment.NULL;
    private MemorySegment streamPtr = MemorySegment.NULL;
    private MemorySegment swsCtx = MemorySegment.NULL;
    private MemorySegment framePtr = MemorySegment.NULL;
    private MemorySegment packetPtr = MemorySegment.NULL;

    private int streamIndex = -1;
    private int targetPixFmt;
    private int w;
    private int h;
    private int originNum = 1;
    private int originDen = 1;
    private long origin = AV_NOPTS_VALUE;
    private boolean originKnown;
    private long previousPts;
    private boolean previousKnown;
    private long lastDuration;
    private long seq;
    private long generation;
    private double seek = -1.0;
    private РежимПеремотки seekMode = РежимПеремотки.ТОЧНАЯ;
    private КадрПоверхности buffered;
    private МеткаВремени lastTimestamp;
    private boolean eof;
    private volatile boolean closed;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public НативныйДекодерВидеоFFmpeg(String path, ПулКадров pool, ФорматПикселей format, long timeout) throws IOException {
        this(systemLibraries(), path, pool, format, timeout);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public НативныйДекодерВидеоFFmpeg(Path libDir, String path, ПулКадров pool, ФорматПикселей format, long timeout) throws IOException {
        this(directoryLibraries(libDir), path, pool, format, timeout);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public НативныйДекодерВидеоFFmpeg(БиблиотекиFFmpeg libs, String path, ПулКадров pool, ФорматПикселей format, long timeout) throws IOException {
        this.ff = Objects.requireNonNull(libs, "libs");
        this.l = libs.раскладка();
        Path p = Path.of(Objects.requireNonNull(path, "path")).toAbsolutePath().normalize();
        if (!Files.isRegularFile(p) || timeout < 100 || timeout > 120000) {
            throw new IllegalArgumentException("Путь/тайм-аут");
        }
        this.path = p.toString();
        this.pool = Objects.requireNonNull(pool, "pool");
        this.format = Objects.requireNonNull(format, "format");
        this.timeoutMs = timeout;

        this.arena = Arena.ofShared();
        this.fmtPtrCell = arena.allocate(ValueLayout.ADDRESS);
        this.codecPtrCell = arena.allocate(ValueLayout.ADDRESS);
        this.optPtrCell = arena.allocate(ValueLayout.ADDRESS);
        this.planesPtr = arena.allocate(ValueLayout.ADDRESS, 4);
        this.stridesPtr = arena.allocate(ValueLayout.JAVA_INT, 4);
        this.frameSrcDataPtrs = arena.allocate(ValueLayout.ADDRESS, 4);
        this.frameSrcLinesizes = arena.allocate(ValueLayout.JAVA_INT, 4);
        this.avTimeBaseQ = arena.allocate(БиблиотекиFFmpeg.AV_RATIONAL_LAYOUT);
        this.avTimeBaseQ.set(ValueLayout.JAVA_INT, 0, 1);
        this.avTimeBaseQ.set(ValueLayout.JAVA_INT, 4, (int) AV_TIME_BASE);

        try {
            openPipeline();
        } catch (IOException | RuntimeException e) {
            close();
            if (e instanceof IOException ioe) {
                throw ioe;
            }
            throw new IOException("Не удалось открыть FFmpeg через FFM", e);
        }
    }

    private static БиблиотекиFFmpeg systemLibraries() throws IOException {
        try { return БиблиотекиFFmpeg.системные(); }
        catch (IllegalStateException e) { throw new IOException(e.getMessage(), e); }
    }

    private static БиблиотекиFFmpeg directoryLibraries(Path dir) throws IOException {
        try { return БиблиотекиFFmpeg.из_каталога(dir); }
        catch (IllegalStateException e) { throw new IOException(e.getMessage(), e); }
    }

    private void openPipeline() throws IOException {
        try {
            String fmtName = switch (format) {
                case RGBA8 -> "rgba";
                case NV12 -> "nv12";
                case P010 -> "p010le";
            };
            this.targetPixFmt = (int) ff.av_get_pix_fmt.invokeExact(arena.allocateFrom(fmtName));
            if (targetPixFmt < 0) {
                throw new IOException("Неподдерживаемый формат пикселей в FFmpeg: " + fmtName);
            }

            optPtrCell.set(ValueLayout.ADDRESS, 0, MemorySegment.NULL);
            checkAv((int) ff.av_dict_set.invokeExact(optPtrCell, arena.allocateFrom("protocol_whitelist"), arena.allocateFrom("file,pipe"), 0), "av_dict_set(protocol)");
            checkAv((int) ff.av_dict_set.invokeExact(optPtrCell, arena.allocateFrom("format_whitelist"), arena.allocateFrom("mov,matroska,webm,avi,mpegts,mpeg,ogg,flv,asf"), 0), "av_dict_set(format)");

            fmtPtrCell.set(ValueLayout.ADDRESS, 0, MemorySegment.NULL);
            int openRet = (int) ff.avformat_open_input.invokeExact(fmtPtrCell, arena.allocateFrom(path), MemorySegment.NULL, optPtrCell);
            ff.av_dict_free.invokeExact(optPtrCell);
            checkAv(openRet, "avformat_open_input");
            fmtCtx = fmtPtrCell.get(ValueLayout.ADDRESS, 0).reinterpret(4096, arena, null);

            checkAv((int) ff.avformat_find_stream_info.invokeExact(fmtCtx, MemorySegment.NULL), "avformat_find_stream_info");

            codecPtrCell.set(ValueLayout.ADDRESS, 0, MemorySegment.NULL);
            int best = (int) ff.av_find_best_stream.invokeExact(fmtCtx, AVMEDIA_TYPE_VIDEO, -1, -1, codecPtrCell, 0);
            checkAv(best, "av_find_best_stream");
            streamIndex = best;

            MemorySegment streamsArr = fmtCtx.get(ValueLayout.ADDRESS, l.смещение_fmt_потоки()).reinterpret((long) (streamIndex + 1) * 8L, arena, null);
            streamPtr = streamsArr.getAtIndex(ValueLayout.ADDRESS, streamIndex).reinterpret(1024, arena, null);
            MemorySegment codecPtr = codecPtrCell.get(ValueLayout.ADDRESS, 0);

            decCtx = ((MemorySegment) ff.avcodec_alloc_context3.invokeExact(codecPtr));
            if (decCtx.address() == 0) {
                throw new IOException("Недостаточно памяти для AVCodecContext");
            }
            decCtx = decCtx.reinterpret(2048, arena, null);

            MemorySegment codecpar = streamPtr.get(ValueLayout.ADDRESS, l.смещение_stream_codecpar());
            checkAv((int) ff.avcodec_parameters_to_context.invokeExact(decCtx, codecpar), "avcodec_parameters_to_context");

            // Переносим pkt_timebase из AVStream::time_base и задаём thread_count = 2
            MemorySegment stTb = streamPtr.asSlice(l.смещение_stream_time_base(), 8);
            MemorySegment.copy(stTb, 0, decCtx, l.смещение_ctx_pkt_timebase(), 8);
            decCtx.set(ValueLayout.JAVA_INT, l.смещение_ctx_потоки(), 2);

            checkAv((int) ff.avcodec_open2.invokeExact(decCtx, codecPtr, MemorySegment.NULL), "avcodec_open2");

            w = decCtx.get(ValueLayout.JAVA_INT, l.смещение_ctx_ширина());
            h = decCtx.get(ValueLayout.JAVA_INT, l.смещение_ctx_высота());
            if (w <= 0 || h <= 0 || w > 16384 || h > 16384 || (format != ФорматПикселей.RGBA8 && ((w | h) & 1) != 0)) {
                throw new IOException("Некорректные размеры видеопотока: " + w + "x" + h);
            }
            int expectedSize = (int) ff.av_image_get_buffer_size.invokeExact(targetPixFmt, w, h, 1);
            if (expectedSize <= 0 || expectedSize != format.размер(w, h, format.минимальная_строка(w)) || expectedSize > pool.бюджет()) {
                throw new IOException("Несовместимый формат или размер поверхности: " + expectedSize);
            }

            framePtr = ((MemorySegment) ff.av_frame_alloc.invokeExact());
            packetPtr = ((MemorySegment) ff.av_packet_alloc.invokeExact());
            if (framePtr.address() == 0 || packetPtr.address() == 0) {
                throw new IOException("Недостаточно памяти для AVFrame/AVPacket");
            }
            framePtr = framePtr.reinterpret(1024, arena, null);
            packetPtr = packetPtr.reinterpret(256, arena, null);

            initOrigin();
        } catch (IOException | RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("Сбой FFM-инициализации видеопотока", t);
        }
    }

    private void initOrigin() throws Throwable {
        long fmtStart = fmtCtx.get(ValueLayout.JAVA_LONG, l.смещение_fmt_начало());
        long stStart = streamPtr.get(ValueLayout.JAVA_LONG, l.смещение_stream_начало());
        MemorySegment stTb = streamPtr.asSlice(l.смещение_stream_time_base(), 8);
        int stNum = stTb.get(ValueLayout.JAVA_INT, 0);
        int stDen = stTb.get(ValueLayout.JAVA_INT, 4);
        if (fmtStart != AV_NOPTS_VALUE) {
            origin = fmtStart;
            originNum = 1;
            originDen = (int) AV_TIME_BASE;
            originKnown = true;
            if (stStart != AV_NOPTS_VALUE) {
                long rescaled = (long) ff.av_rescale_q.invokeExact(stStart, stTb, avTimeBaseQ);
                if (rescaled == origin) {
                    origin = stStart;
                    originNum = stNum;
                    originDen = stDen;
                }
            }
        } else if (stStart != AV_NOPTS_VALUE) {
            origin = stStart;
            originNum = stNum;
            originDen = stDen;
            originKnown = true;
        }
    }

    private void checkAv(int code, String op) throws IOException {
        if (code < 0) {
            throw new IOException(op + ": " + ff.строка_ошибки(arena, code));
        }
    }

    private static int swsMatrix(int m) {
        return switch (m) {
            case 1 -> 1;   // BT709
            case 9, 10 -> 9; // BT2020
            case 7 -> 7;   // SMPTE240M
            default -> 5;  // ITU601
        };
    }

    private static String range(int v) { return switch (v) { case 1 -> "tv"; case 2 -> "pc"; default -> "unknown"; }; }
    private static String matrix(int v) { return switch (v) { case 0 -> "gbr"; case 1 -> "bt709"; case 4 -> "fcc"; case 5 -> "bt470bg"; case 6 -> "smpte170m"; case 7 -> "smpte240m"; case 9 -> "bt2020nc"; case 10 -> "bt2020c"; default -> "unknown"; }; }
    private static String primaries(int v) { return switch (v) { case 1 -> "bt709"; case 4 -> "bt470m"; case 5 -> "bt470bg"; case 6 -> "smpte170m"; case 9 -> "bt2020"; case 12 -> "smpte432"; default -> "unknown"; }; }
    private static String transfer(int v) { return switch (v) { case 1 -> "bt709"; case 6 -> "smpte170m"; case 8 -> "linear"; case 13 -> "iec61966-2-1"; case 14 -> "bt2020-10"; case 15 -> "bt2020-12"; case 16 -> "smpte2084"; case 18 -> "arib-std-b67"; default -> "unknown"; }; }

    private КадрПоверхности convertCurrentFrame() throws Throwable {
        int fw = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_ширина());
        int fh = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_высота());
        int fFmt = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_формат());
        if (fw != w || fh != h) {
            throw new IOException("Несовпадение размеров кадра FFmpeg: " + fw + "x" + fh);
        }

        boolean estimated = false;
        long pts = framePtr.get(ValueLayout.JAVA_LONG, l.смещение_frame_pts());
        if (pts == AV_NOPTS_VALUE) {
            estimated = true;
            pts = framePtr.get(ValueLayout.JAVA_LONG, l.смещение_frame_best_pts());
        }
        if (pts == AV_NOPTS_VALUE) {
            if (previousKnown && lastDuration > 0 && previousPts <= Long.MAX_VALUE - lastDuration) {
                pts = previousPts + lastDuration;
            } else {
                throw new IOException("Отсутствует PTS видеокадра");
            }
        }
        if (previousKnown && pts < previousPts) {
            throw new IOException("Немонотонные PTS");
        }
        long dur = framePtr.get(ValueLayout.JAVA_LONG, l.смещение_frame_длительность());
        previousPts = pts;
        previousKnown = true;
        lastDuration = dur;

        MemorySegment stTb = streamPtr.asSlice(l.смещение_stream_time_base(), 8);
        int tbNum = stTb.get(ValueLayout.JAVA_INT, 0);
        int tbDen = stTb.get(ValueLayout.JAVA_INT, 4);
        if (!originKnown) {
            origin = pts;
            originNum = tbNum;
            originDen = tbDen;
            originKnown = true;
        }

        int outRange = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_диапазон());
        int outMatrix = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_матрица());
        int outPrimaries = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_праймарис());
        int outTransfer = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_передача());
        if ((outTransfer == 16 || outTransfer == 18) && format != ФорматПикселей.P010) {
            throw new IOException("HDR требует P010");
        }

        int cll = -1;
        int fall = -1;
        MemorySegment cllSide = (MemorySegment) ff.av_frame_get_side_data.invokeExact(framePtr, l.side_data_cll());
        if (cllSide.address() != 0) {
            cllSide = cllSide.reinterpret(32, arena, null);
            MemorySegment cllData = cllSide.get(ValueLayout.ADDRESS, 8);
            long cllSize = cllSide.get(ValueLayout.JAVA_LONG, 16);
            if (cllData.address() != 0 && cllSize >= 8) {
                cllData = cllData.reinterpret(8, arena, null);
                long maxCll = Integer.toUnsignedLong(cllData.get(ValueLayout.JAVA_INT, 0));
                long maxFall = Integer.toUnsignedLong(cllData.get(ValueLayout.JAVA_INT, 4));
                if (maxCll <= Integer.MAX_VALUE) cll = (int) maxCll;
                if (maxFall <= Integer.MAX_VALUE) fall = (int) maxFall;
            }
        }

        String mastering = "";
        MemorySegment mdSide = (MemorySegment) ff.av_frame_get_side_data.invokeExact(framePtr, l.side_data_mastering());
        if (mdSide.address() != 0) {
            mdSide = mdSide.reinterpret(32, arena, null);
            MemorySegment mdData = mdSide.get(ValueLayout.ADDRESS, 8);
            long mdSize = mdSide.get(ValueLayout.JAVA_LONG, 16);
            if (mdData.address() != 0 && mdSize >= 88) {
                mdData = mdData.reinterpret(88, arena, null);
                int hasPrim = mdData.get(ValueLayout.JAVA_INT, 80);
                int hasLum = mdData.get(ValueLayout.JAVA_INT, 84);
                mastering = String.format(Locale.ROOT,
                        "primaries=%d,R=%d/%d,%d/%d,G=%d/%d,%d/%d,B=%d/%d,%d/%d,W=%d/%d,%d/%d;luminance=%d,min=%d/%d,max=%d/%d",
                        hasPrim,
                        mdData.get(ValueLayout.JAVA_INT, 0), mdData.get(ValueLayout.JAVA_INT, 4),
                        mdData.get(ValueLayout.JAVA_INT, 8), mdData.get(ValueLayout.JAVA_INT, 12),
                        mdData.get(ValueLayout.JAVA_INT, 16), mdData.get(ValueLayout.JAVA_INT, 20),
                        mdData.get(ValueLayout.JAVA_INT, 24), mdData.get(ValueLayout.JAVA_INT, 28),
                        mdData.get(ValueLayout.JAVA_INT, 32), mdData.get(ValueLayout.JAVA_INT, 36),
                        mdData.get(ValueLayout.JAVA_INT, 40), mdData.get(ValueLayout.JAVA_INT, 44),
                        mdData.get(ValueLayout.JAVA_INT, 48), mdData.get(ValueLayout.JAVA_INT, 52),
                        mdData.get(ValueLayout.JAVA_INT, 56), mdData.get(ValueLayout.JAVA_INT, 60),
                        hasLum,
                        mdData.get(ValueLayout.JAVA_INT, 64), mdData.get(ValueLayout.JAVA_INT, 68),
                        mdData.get(ValueLayout.JAVA_INT, 72), mdData.get(ValueLayout.JAVA_INT, 76));
            }
        }

        if (format == ФорматПикселей.RGBA8 && fFmt != targetPixFmt) {
            outRange = 2; // JPEG / PC
            outMatrix = 0; // RGB
        }

        int frameFlags = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_флаги());
        boolean isKey = (frameFlags & l.флаг_ключевого_кадра()) != 0;
        long pktDts = framePtr.get(ValueLayout.JAVA_LONG, l.смещение_frame_pkt_dts());

        var time = new МеткаВремени(pts, tbNum, tbDen, estimated);
        if (lastTimestamp != null && time.compareTo(lastTimestamp) < 0) {
            throw new IOException("Немонотонные PTS");
        }
        lastTimestamp = time;
        var profile = new ЦветовойПрофильВидео(
                range(outRange), matrix(outMatrix), primaries(outPrimaries), transfer(outTransfer),
                mastering, cll, fall);

        ЗаёмКадра lease = pool.взять(w, h, format);
        boolean ok = false;
        try {
            MemorySegment dstSeg = lease.нативный_сегмент();
            int dstSize = (int) lease.байтов();
            MemorySegment.copy(framePtr, l.смещение_frame_данные(), frameSrcDataPtrs, 0, 32);
            MemorySegment.copy(framePtr, l.смещение_frame_шаги(), frameSrcLinesizes, 0, 16);

            if (fFmt == targetPixFmt) {
                int copied = (int) ff.av_image_copy_to_buffer.invokeExact(
                        dstSeg, dstSize, frameSrcDataPtrs, frameSrcLinesizes, targetPixFmt, w, h, 1);
                if (copied != dstSize) {
                    throw new IOException("Неполное копирование поверхности FFmpeg: " + copied + " != " + dstSize);
                }
            } else {
                int filled = (int) ff.av_image_fill_arrays.invokeExact(
                        planesPtr, stridesPtr, dstSeg, targetPixFmt, w, h, 1);
                if (filled != dstSize) {
                    throw new IOException("Ошибка привязки буфера поверхности FFmpeg: " + filled);
                }
                swsCtx = (MemorySegment) ff.sws_getCachedContext.invokeExact(
                        swsCtx, w, h, fFmt, w, h, targetPixFmt, SWS_BILINEAR,
                        MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL);
                if (swsCtx.address() == 0) {
                    throw new IOException("Не удалось создать SwsContext");
                }
                MemorySegment coef = (MemorySegment) ff.sws_getCoefficients.invokeExact(swsMatrix(outMatrix));
                int srcRange = framePtr.get(ValueLayout.JAVA_INT, l.смещение_frame_диапазон()) == 2 ? 1 : 0;
                int dstRange = format == ФорматПикселей.RGBA8 ? 1 : srcRange;
                checkAv((int) ff.sws_setColorspaceDetails.invokeExact(swsCtx, coef, srcRange, coef, dstRange, 0, 1 << 16, 1 << 16), "sws_setColorspaceDetails");
                int scaled = (int) ff.sws_scale.invokeExact(swsCtx, frameSrcDataPtrs, frameSrcLinesizes, 0, h, planesPtr, stridesPtr);
                if (scaled != h) {
                    throw new IOException("Ошибка масштабирования sws_scale: " + scaled + " != " + h);
                }
            }

            var frameObj = new КадрПоверхности(
                    lease,
                    time,
                    new МеткаВремени(origin, originNum, originDen),
                    pktDts == AV_NOPTS_VALUE ? null : new МеткаВремени(pktDts, tbNum, tbDen),
                    dur > 0 ? new ДлительностьКадра(new МеткаВремени(dur, tbNum, tbDen)) : ДлительностьКадра.неизвестная(),
                    profile,
                    seq++,
                    generation,
                    isKey);
            ok = true;
            return frameObj;
        } finally {
            if (!ok) {
                lease.close();
            }
        }
    }

    private КадрПоверхности raw() throws IOException {
        if (closed) {
            throw new IOException("Источник закрыт");
        }
        if (eof) {
            return null;
        }
        try {
            for (;;) {
                int r = (int) ff.avcodec_receive_frame.invokeExact(decCtx, framePtr);
                if (r >= 0) {
                    try {
                        return convertCurrentFrame();
                    } finally {
                        ff.av_frame_unref.invokeExact(framePtr);
                    }
                }
                if (r != l.ошибка_eagain() && r != l.ошибка_eof()) {
                    checkAv(r, "avcodec_receive_frame");
                }
                if (r == l.ошибка_eof()) {
                    eof = true;
                    return null;
                }

                // Считываем пакеты видеопотока и отправляем в декодер
                int readRet;
                for (;;) {
                    readRet = (int) ff.av_read_frame.invokeExact(fmtCtx, packetPtr);
                    if (readRet == l.ошибка_eof()) {
                        checkAv((int) ff.avcodec_send_packet.invokeExact(decCtx, MemorySegment.NULL), "avcodec_send_packet(flush)");
                        break;
                    }
                    checkAv(readRet, "av_read_frame");
                    int pktStream = packetPtr.get(ValueLayout.JAVA_INT, l.смещение_pkt_индекс_потока());
                    if (pktStream == streamIndex) {
                        int sendRet = (int) ff.avcodec_send_packet.invokeExact(decCtx, packetPtr);
                        ff.av_packet_unref.invokeExact(packetPtr);
                        checkAv(sendRet, "avcodec_send_packet");
                        break;
                    }
                    ff.av_packet_unref.invokeExact(packetPtr);
                }
            }
        } catch (IOException | RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("Сбой FFM-чтения кадра", t);
        }
    }

    @Override
    public int ширина() { return w; }

    @Override
    public int высота() { return h; }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ФорматПикселей формат() { return format; }

    @Override
    public boolean перематываемый() { return true; }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nullable")
    public synchronized КадрПоверхности читать() throws IOException {
        if (buffered != null) {
            var b = buffered;
            buffered = null;
            return b;
        }
        if (seek < 0.0 || seekMode == РежимПеремотки.БЫСТРАЯ) {
            seek = -1.0;
            return raw();
        }
        КадрПоверхности prev = null;
        try {
            for (;;) {
                var k = raw();
                if (k == null) {
                    boolean keep = prev != null && prev.длительность().известна()
                            && prev.время() + prev.длительность().секунды() > seek;
                    seek = -1.0;
                    if (keep) {
                        var x = prev;
                        prev = null;
                        return x;
                    }
                    return null;
                }
                if (k.время() > seek + 1e-9) {
                    seek = -1.0;
                    if (prev == null) {
                        return k;
                    }
                    buffered = k;
                    var x = prev;
                    prev = null;
                    return x;
                }
                if (prev != null) {
                    prev.close();
                }
                prev = k;
                if (k.длительность().известна() && k.время() + k.длительность().секунды() > seek + 1e-9) {
                    seek = -1.0;
                    var x = prev;
                    prev = null;
                    return x;
                }
            }
        } finally {
            if (prev != null) {
                prev.close();
            }
        }
    }

    @Override
    public synchronized void перемотать(double t, РежимПеремотки m) throws IOException {
        if (closed) {
            throw new IOException("Источник закрыт");
        }
        if (t < 0.0 || !Double.isFinite(t)) {
            throw new IllegalArgumentException("Время");
        }
        Objects.requireNonNull(m, "режим");
        if (buffered != null) {
            buffered.close();
            buffered = null;
        }
        if (t > 0.0) {
            if (!originKnown) {
                throw new IOException("Неизвестна начальная метка времени потока для перемотки");
            }
            try {
                MemorySegment origTb = arena.allocate(БиблиотекиFFmpeg.AV_RATIONAL_LAYOUT);
                origTb.set(ValueLayout.JAVA_INT, 0, originNum);
                origTb.set(ValueLayout.JAVA_INT, 4, originDen);
                long base = (long) ff.av_rescale_q.invokeExact(origin, origTb, avTimeBaseQ);
                long delta = Math.round(t * AV_TIME_BASE);
                if (base > Long.MAX_VALUE - delta) {
                    throw new IOException("Переполнение времени перемотки");
                }
                long target = base + delta;
                int ret = (int) ff.avformat_seek_file.invokeExact(fmtCtx, -1, Long.MIN_VALUE, target, target, 0);
                if (ret < 0) {
                    ret = (int) ff.av_seek_frame.invokeExact(fmtCtx, -1, target, AVSEEK_FLAG_BACKWARD);
                }
                checkAv(ret, "avformat_seek_file");
                ff.avcodec_flush_buffers.invokeExact(decCtx);
            } catch (IOException | RuntimeException e) {
                throw e;
            } catch (Throwable err) {
                throw new IOException("Ошибка нативной перемотки FFM", err);
            }
        } else {
            try {
                int ret = (int) ff.av_seek_frame.invokeExact(fmtCtx, -1, 0L, AVSEEK_FLAG_BACKWARD);
                if (ret >= 0) {
                    ff.avcodec_flush_buffers.invokeExact(decCtx);
                }
            } catch (Throwable err) {
                throw new IOException("Ошибка сброса позиции FFM", err);
            }
        }
        generation++;
        seek = t;
        seekMode = m;
        eof = false;
        previousKnown = false;
        lastTimestamp = null;
    }

    public long тайм_аут() {
        return timeoutMs;
    }

    public void закрыть() {
        close();
    }

    @Override
    public synchronized void close() {
        if (!closed) {
            closed = true;
            if (buffered != null) {
                buffered.close();
                buffered = null;
            }
            try {
                if (swsCtx.address() != 0) {
                    ff.sws_freeContext.invokeExact(swsCtx);
                    swsCtx = MemorySegment.NULL;
                }
                if (packetPtr.address() != 0) {
                    MemorySegment cell = arena.allocate(ValueLayout.ADDRESS);
                    cell.set(ValueLayout.ADDRESS, 0, packetPtr);
                    ff.av_packet_free.invokeExact(cell);
                    packetPtr = MemorySegment.NULL;
                }
                if (framePtr.address() != 0) {
                    MemorySegment cell = arena.allocate(ValueLayout.ADDRESS);
                    cell.set(ValueLayout.ADDRESS, 0, framePtr);
                    ff.av_frame_free.invokeExact(cell);
                    framePtr = MemorySegment.NULL;
                }
                if (decCtx.address() != 0) {
                    MemorySegment cell = arena.allocate(ValueLayout.ADDRESS);
                    cell.set(ValueLayout.ADDRESS, 0, decCtx);
                    ff.avcodec_free_context.invokeExact(cell);
                    decCtx = MemorySegment.NULL;
                }
                if (fmtCtx.address() != 0) {
                    fmtPtrCell.set(ValueLayout.ADDRESS, 0, fmtCtx);
                    ff.avformat_close_input.invokeExact(fmtPtrCell);
                    fmtCtx = MemorySegment.NULL;
                }
            } catch (Throwable ignored) {
            } finally {
                arena.close();
            }
        }
    }
}
