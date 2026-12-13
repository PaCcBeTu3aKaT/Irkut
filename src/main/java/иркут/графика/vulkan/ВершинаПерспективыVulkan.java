package иркут.графика.vulkan;

import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public record ВершинаПерспективыVulkan(double горизонталь,double вертикаль,double глубина,Цвет цвет,double текстура_горизонталь,double текстура_вертикаль,double однородная_координата) {
    public ВершинаПерспективыVulkan {
        if(!(горизонталь>=0&&горизонталь<=1&&вертикаль>=0&&вертикаль<=1&&глубина>=0&&глубина<=1))throw new IllegalArgumentException("Координаты вне 0–1");
        if(!(Math.abs(текстура_горизонталь)<=65536&&Math.abs(текстура_вертикаль)<=65536))throw new IllegalArgumentException("Координаты текстуры вне диапазона");
        if(!(однородная_координата>=1e-12&&однородная_координата<=1e12))throw new IllegalArgumentException("Однородная координата W вне диапазона");
        Objects.requireNonNull(цвет);
    }
}
