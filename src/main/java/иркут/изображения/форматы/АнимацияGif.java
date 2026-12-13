package иркут.изображения.форматы;

import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.w3c.dom.NodeList;

/** Чтение, запись и композиция многокадровой анимации в формате GIF89a. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public final class АнимацияGif {
    private static final String FORMAT_IMAGE = "javax_imageio_gif_image_1.0";
    private static final String FORMAT_STREAM = "javax_imageio_gif_stream_1.0";

    private final int ширина;
    private final int высота;
    private final int повторы;
    private final List<КадрАнимацииИзображения> кадры;

    private АнимацияGif(int ширина, int высота, int повторы, List<КадрАнимацииИзображения> кадры) {
        validateCanvasSize(ширина, высота);
        if (повторы < 0 || повторы > 65535) {
            throw new IllegalArgumentException("Число повторов GIF должно быть от 0 (бесконечно) до 65535");
        }
        if (кадры == null || кадры.isEmpty()) {
            throw new IllegalArgumentException("Анимация GIF должна содержать хотя бы один кадр");
        }
        this.ширина = ширина;
        this.высота = высота;
        this.повторы = повторы;
        this.кадры = List.copyOf(кадры);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif создать(List<КадрАнимацииИзображения> кадры, int повторы) {
        Objects.requireNonNull(кадры, "кадры");
        if (кадры.isEmpty()) throw new IllegalArgumentException("Список кадров пуст");
        int w = 1, h = 1;
        for (КадрАнимацииИзображения f : кадры) {
            Изображение img = f.изображение();
            w = Math.max(w, f.отступ_слева() + img.ширина());
            h = Math.max(h, f.отступ_сверху() + img.высота());
        }
        return new АнимацияGif(w, h, повторы, кадры);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif из_кадров(int повторы, КадрАнимацииИзображения... кадры) {
        Objects.requireNonNull(кадры, "кадры");
        return создать(List.of(кадры), повторы);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif из_изображений(List<Изображение> изображения, int длительностьМс, int повторы) {
        Objects.requireNonNull(изображения, "изображения");
        List<КадрАнимацииИзображения> list = new ArrayList<>(изображения.size());
        for (Изображение img : изображения) {
            list.add(КадрАнимацииИзображения.создать(img, длительностьМс));
        }
        return создать(list, повторы);
    }

    public int ширина() { return ширина; }
    public int высота() { return высота; }
    /** 0 означает бесконечное повторение (Netscape LOOP 0). */
    public int повторы() { return повторы; }
    public int количество_кадров() { return кадры.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<КадрАнимацииИзображения> кадры() { return кадры; }

    public int общая_длительность_мс() {
        int sum = 0;
        for (КадрАнимацииИзображения f : кадры) sum += f.длительность_мс();
        return sum;
    }

    /** Собирает последовательность полных холстов анимации с учётом смещений и способов очистки. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Изображение> собрать_кадры() {
        List<Изображение> result = new ArrayList<>(кадры.size());
        Изображение canvas = new Изображение(ширина, высота, Цвета.ПРОЗРАЧНЫЙ);
        for (КадрАнимацииИзображения frame : кадры) {
            Изображение prevSnapshot = frame.очистка() == СпособОчисткиКадра.ПРЕДЫДУЩИЙ ? canvas.копия() : null;
            Изображение img = frame.изображение();
            canvas.наложить(img, frame.отступ_слева(), frame.отступ_сверху());
            result.add(canvas.копия());
            if (frame.очистка() == СпособОчисткиКадра.ФОН) {
                clearRect(canvas, frame.отступ_слева(), frame.отступ_сверху(), img.ширина(), img.высота(), Цвета.ПРОЗРАЧНЫЙ);
            } else if (frame.очистка() == СпособОчисткиКадра.ПРЕДЫДУЩИЙ && prevSnapshot != null) {
                canvas = prevSnapshot;
            }
        }
        return List.copyOf(result);
    }

    private static void clearRect(Изображение target, int rx, int ry, int rw, int rh, Цвет bg) {
        int x0 = Math.max(0, rx), y0 = Math.max(0, ry);
        int x1 = Math.min(target.ширина(), rx + rw), y1 = Math.min(target.высота(), ry + rh);
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                target.установить_пиксель(x, y, bg);
            }
        }
    }

    /** Кодирует анимацию в байты формата GIF89a. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] кодировать() throws IOException {
        var bytes = new ByteArrayOutputStream();
        var writers = ImageIO.getImageWritersByFormatName("gif");
        if (!writers.hasNext()) throw new IOException("Кодировщик GIF недоступен");
        ImageWriter writer = writers.next();
        try (var out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            BufferedImage firstImg = toGifImage(кадры.get(0).изображение());
            ImageTypeSpecifier spec = ImageTypeSpecifier.createFromRenderedImage(firstImg);
            IIOMetadata streamMeta = writer.getDefaultStreamMetadata(param);
            if (streamMeta != null && streamMeta.isStandardMetadataFormatSupported()) {
                configureStreamMetadata(streamMeta, ширина, высота);
            }
            writer.prepareWriteSequence(streamMeta);
            for (int i = 0; i < кадры.size(); i++) {
                КадрАнимацииИзображения f = кадры.get(i);
                BufferedImage b = toGifImage(f.изображение());
                IIOMetadata imgMeta = writer.getDefaultImageMetadata(
                        ImageTypeSpecifier.createFromRenderedImage(b), param);
                configureFrameMetadata(imgMeta, f, i == 0 ? повторы : -1);
                writer.writeToSequence(new IIOImage(b, null, imgMeta), param);
            }
            writer.endWriteSequence();
            out.flush();
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static BufferedImage toGifImage(Изображение img) {
        return img.копия_awt();
    }

    private static void configureStreamMetadata(IIOMetadata meta, int w, int h) {
        if (!meta.isStandardMetadataFormatSupported()) return;
        try {
            IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(FORMAT_STREAM);
            IIOMetadataNode lsd = child(root, "LogicalScreenDescriptor");
            lsd.setAttribute("logicalScreenWidth", Integer.toString(w));
            lsd.setAttribute("logicalScreenHeight", Integer.toString(h));
            meta.setFromTree(FORMAT_STREAM, root);
        } catch (Exception ignored) {
            // Stream metadata adjustment is best-effort for reader compatibility.
        }
    }

    private static void configureFrameMetadata(IIOMetadata meta, КадрАнимацииИзображения f, int loopCount) throws IOException {
        try {
            IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(FORMAT_IMAGE);
            IIOMetadataNode gce = child(root, "GraphicControlExtension");
            gce.setAttribute("disposalMethod", f.очистка().gifName());
            gce.setAttribute("userInputFlag", "FALSE");
            int cs = Math.max(0, Math.round(f.длительность_мс() / 10.0f));
            gce.setAttribute("delayTime", Integer.toString(cs));
            boolean hasAlpha = hasTransparency(f.изображение());
            if (!hasAlpha) {
                gce.setAttribute("transparentColorFlag", "FALSE");
            }
            IIOMetadataNode desc = child(root, "ImageDescriptor");
            desc.setAttribute("imageLeftPosition", Integer.toString(f.отступ_слева()));
            desc.setAttribute("imageTopPosition", Integer.toString(f.отступ_сверху()));
            if (loopCount >= 0) {
                IIOMetadataNode appExts = child(root, "ApplicationExtensions");
                while (appExts.hasChildNodes()) appExts.removeChild(appExts.getFirstChild());
                IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
                app.setAttribute("applicationID", "NETSCAPE");
                app.setAttribute("authenticationCode", "2.0");
                app.setUserObject(new byte[] {0x01, (byte) (loopCount & 0xFF), (byte) ((loopCount >> 8) & 0xFF)});
                appExts.appendChild(app);
            }
            meta.setFromTree(FORMAT_IMAGE, root);
        } catch (Exception e) {
            throw new IOException("Не удалось сформировать метаданные GIF", e);
        }
    }

    private static boolean hasTransparency(Изображение img) {
        for (int y = 0; y < img.высота(); y++) {
            for (int x = 0; x < img.ширина(); x++) {
                if (img.пиксель(x, y).альфа() < 128) return true;
            }
        }
        return false;
    }

    private static IIOMetadataNode child(IIOMetadataNode parent, String name) {
        NodeList list = parent.getElementsByTagName(name);
        if (list.getLength() > 0) return (IIOMetadataNode) list.item(0);
        IIOMetadataNode node = new IIOMetadataNode(name);
        parent.appendChild(node);
        return node;
    }

    /** Декодирует анимацию GIF89a из массива байтов. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif декодировать(byte[] data) throws IOException {
        Objects.requireNonNull(data, "data");
        var readers = ImageIO.getImageReadersByFormatName("gif");
        if (!readers.hasNext()) throw new IOException("Декодер GIF недоступен");
        ImageReader reader = readers.next();
        try (ImageInputStream stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(stream, false, false);
            int count = reader.getNumImages(true);
            if (count <= 0) throw new IOException("Файл GIF не содержит кадров");
            int canvasW = 0, canvasH = 0, loops = 1;
            IIOMetadata streamMeta = reader.getStreamMetadata();
            if (streamMeta != null && List.of(streamMeta.getMetadataFormatNames()).contains(FORMAT_STREAM)) {
                IIOMetadataNode root = (IIOMetadataNode) streamMeta.getAsTree(FORMAT_STREAM);
                NodeList lsdList = root.getElementsByTagName("LogicalScreenDescriptor");
                if (lsdList.getLength() > 0) {
                    IIOMetadataNode lsd = (IIOMetadataNode) lsdList.item(0);
                    canvasW = parseAttrInt(lsd.getAttribute("logicalScreenWidth"), 0);
                    canvasH = parseAttrInt(lsd.getAttribute("logicalScreenHeight"), 0);
                }
            }
            List<КадрАнимацииИзображения> frames = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                BufferedImage img = reader.read(i);
                validateCanvasSize(img.getWidth(), img.getHeight());
                int delayMs = 100, left = 0, top = 0;
                СпособОчисткиКадра disposal = СпособОчисткиКадра.НЕТ;
                IIOMetadata meta = reader.getImageMetadata(i);
                if (meta != null && List.of(meta.getMetadataFormatNames()).contains(FORMAT_IMAGE)) {
                    IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(FORMAT_IMAGE);
                    NodeList gceList = root.getElementsByTagName("GraphicControlExtension");
                    if (gceList.getLength() > 0) {
                        IIOMetadataNode gce = (IIOMetadataNode) gceList.item(0);
                        delayMs = Math.max(0, parseAttrInt(gce.getAttribute("delayTime"), 10) * 10);
                        disposal = СпособОчисткиКадра.fromGifName(gce.getAttribute("disposalMethod"));
                    }
                    NodeList descList = root.getElementsByTagName("ImageDescriptor");
                    if (descList.getLength() > 0) {
                        IIOMetadataNode desc = (IIOMetadataNode) descList.item(0);
                        left = Math.max(0, parseAttrInt(desc.getAttribute("imageLeftPosition"), 0));
                        top = Math.max(0, parseAttrInt(desc.getAttribute("imageTopPosition"), 0));
                    }
                    NodeList appList = root.getElementsByTagName("ApplicationExtension");
                    for (int k = 0; k < appList.getLength(); k++) {
                        IIOMetadataNode app = (IIOMetadataNode) appList.item(k);
                        if ("NETSCAPE".equals(app.getAttribute("applicationID")) && app.getUserObject() instanceof byte[] b && b.length >= 3) {
                            loops = (b[1] & 0xFF) | ((b[2] & 0xFF) << 8);
                        }
                    }
                }
                canvasW = Math.max(canvasW, left + img.getWidth());
                canvasH = Math.max(canvasH, top + img.getHeight());
                frames.add(КадрАнимацииИзображения.подробный(Изображение.из_awt(img), delayMs, left, top, disposal));
            }
            return new АнимацияGif(Math.max(1, canvasW), Math.max(1, canvasH), loops, frames);
        } finally {
            reader.dispose();
        }
    }

    private static void validateCanvasSize(int w, int h) {
        if (w <= 0 || h <= 0 || (long) w * h > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) {
            throw new IllegalArgumentException("Недопустимый размер кадра GIF: " + w + "x" + h);
        }
    }

    private static int parseAttrInt(String s, int def) {
        if (s == null || s.isEmpty()) return def;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    public void записать(String path) throws IOException {
        записать(Path.of(Objects.requireNonNull(path, "path")));
    }

    public void записать(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        Path abs = path.toAbsolutePath();
        if (abs.getParent() != null) Files.createDirectories(abs.getParent());
        Path tmp = Files.createTempFile(abs.getParent(), ".irk-gif-", ".tmp");
        try {
            Files.write(tmp, кодировать());
            try {
                Files.move(tmp, abs, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, abs, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif читать(String path) throws IOException {
        return читать(Path.of(Objects.requireNonNull(path, "path")));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АнимацияGif читать(Path path) throws IOException {
        return декодировать(Files.readAllBytes(Objects.requireNonNull(path, "path")));
    }
}
