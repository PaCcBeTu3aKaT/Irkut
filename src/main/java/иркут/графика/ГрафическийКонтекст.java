package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Общий контракт графических команд; реализован программным Холстом. Состояние сохраняется и восстанавливается стеком. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public interface ГрафическийКонтекст extends AutoCloseable {
    void сохранить(); void восстановить(); void закрыть();
    void сглаживание(boolean включено); void непрозрачность(double доля);
    void перенос(double x,double y); void масштаб(double x,double y); void поворот(double градусы);
    void преобразование(МатрицаПреобразования2D матрица);
    void отсечение(Путь путь); void очистить(Цвет цвет);
    void заливка(Путь путь,Кисть кисть); void контур(Путь путь,Перо перо);
    void рисовать_изображение(Изображение изображение,double x,double y,double ширина,double высота);
    void текст(String текст,double x,double базовая,Шрифт шрифт,Цвет цвет);
    double ширина_текста(String текст,Шрифт шрифт);
    @Override default void close(){закрыть();}
}
