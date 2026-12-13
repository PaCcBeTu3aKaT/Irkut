package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Objects;
/** Ограниченный список команд с моментальными снимками геометрии и изображений; повторное исполнение не меняет состояние контекста. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class СписокКомандРисования {
    private final java.util.ArrayList<java.util.function.Consumer<ГрафическийКонтекст>> команды=new java.util.ArrayList<>();
    private final java.util.ArrayList<Integer> виды=new java.util.ArrayList<>();
    private long пиксели; private int глубина;
    public int количество(){return команды.size();}
    private void добавить(java.util.function.Consumer<ГрафическийКонтекст> c){if(команды.size()>=10000)throw new IllegalStateException("Лимит команд 10000");команды.add(c);виды.add(0);}
    public void сохранить(){if(глубина>=64)throw new IllegalStateException("Глубина 64");добавить(ГрафическийКонтекст::сохранить);виды.set(виды.size()-1,1);глубина++;}
    public void восстановить(){if(глубина==0)throw new IllegalStateException("Нет состояния");добавить(ГрафическийКонтекст::восстановить);виды.set(виды.size()-1,-1);глубина--;}
    public void преобразование(МатрицаПреобразования2D матрица){Objects.requireNonNull(матрица);добавить(c->c.преобразование(матрица));}
    public void непрозрачность(double доля){if(!(доля>=0&&доля<=1))throw new IllegalArgumentException("Доля 0–1");добавить(c->c.непрозрачность(доля));}
    public void отсечение(Путь путь){var p=путь.копия();добавить(c->c.отсечение(p.копия()));}
    public void заливка(Путь путь,Кисть кисть){var p=путь.копия();Objects.requireNonNull(кисть);добавить(c->c.заливка(p.копия(),кисть));}
    public void контур(Путь путь,Перо перо){var p=путь.копия();Objects.requireNonNull(перо);добавить(c->c.контур(p.копия(),перо));}
    public void изображение(Изображение изображение,double x,double y,double w,double h){Фигуры.extent(x,y,w,h);long n=(long)изображение.ширина()*изображение.высота();if(пиксели+n>8_000_000)throw new IllegalArgumentException("Бюджет снимков 8 млн пикселей");var img=изображение.копия();добавить(c->c.рисовать_изображение(img.копия(),x,y,w,h));пиксели+=n;}
    public void текст(String текст,double x,double y,Шрифт шрифт,Цвет цвет){Фигуры.finite(x,y);Objects.requireNonNull(текст);Objects.requireNonNull(шрифт);Objects.requireNonNull(цвет);добавить(c->c.текст(текст,x,y,шрифт,цвет));}
    public void очистить(){команды.clear();виды.clear();пиксели=0;глубина=0;}
    public void выполнить(ГрафическийКонтекст контекст){if(глубина!=0)throw new IllegalStateException("Несбалансированный стек");контекст.сохранить();int открыто=0;try{for(int i=0;i<команды.size();i++){команды.get(i).accept(контекст);открыто+=виды.get(i); }}finally{while(открыто-->0)контекст.восстановить();контекст.восстановить();}}
}
