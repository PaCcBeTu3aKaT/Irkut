package иркут.графика.vulkan;
import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
/** Нормализованные координаты экранной вершины: начало в верхнем левом углу. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public record ВершинаVulkan(double горизонталь, double вертикаль, double глубина, Цвет цвет) {
    public ВершинаVulkan(double горизонталь,double вертикаль,Цвет цвет){this(горизонталь,вертикаль,0,цвет);}
    public ВершинаVulkan {if(!(горизонталь>=0&&горизонталь<=1&&вертикаль>=0&&вертикаль<=1&&глубина>=0&&глубина<=1))throw new IllegalArgumentException("Координаты вне 0–1");Objects.requireNonNull(цвет);}
}
