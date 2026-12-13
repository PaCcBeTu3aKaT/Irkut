package иркут.графика.vulkan;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import java.util.Objects;
/** Экранная вершина с цветовым множителем и координатами текстуры (начало сверху слева). */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public record ВершинаТекстурыVulkan(double горизонталь,double вертикаль,double глубина,Цвет цвет,double текстура_горизонталь,double текстура_вертикаль) {
    public ВершинаТекстурыVulkan {
        if(!(горизонталь>=0&&горизонталь<=1&&вертикаль>=0&&вертикаль<=1&&глубина>=0&&глубина<=1))throw new IllegalArgumentException("Координаты вне 0–1");
        if(!(Math.abs(текстура_горизонталь)<=65536&&Math.abs(текстура_вертикаль)<=65536))throw new IllegalArgumentException("Координаты текстуры вне диапазона");
        Objects.requireNonNull(цвет);
    }
}
