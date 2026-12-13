package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Радиальный источник света; координаты в пикселях целевого изображения. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ИсточникСвета2D {
    private final double x,y,radius,power;private final Цвет color;
    public ИсточникСвета2D(double x,double y,double радиус,double мощность,Цвет цвет){if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(радиус)||радиус<=0||!Double.isFinite(мощность)||мощность<0||мощность>16)throw new IllegalArgumentException("Источник света");this.x=x;this.y=y;radius=радиус;power=мощность;color=Objects.requireNonNull(цвет);}
    public double х(){return x;}public double у(){return y;}public double радиус(){return radius;}public double мощность(){return power;}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public Цвет цвет(){return color;}
    public double вклад(double x,double y){if(!Double.isFinite(x)||!Double.isFinite(y))throw new IllegalArgumentException("Координата света");double t=Math.max(0,1-Math.hypot(x-this.x,y-this.y)/radius);return power*t*t;}
}
