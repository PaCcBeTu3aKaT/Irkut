package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Контейнер до двух элементов с интерактивным разделителем. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class РазделяемаяПанель extends Контейнер {
    private final Свойство<Double> position=new Свойство<>(0.5,x->{if(!(x>=0&&x<=1))throw new IllegalArgumentException("Положение 0–1");});
    public РазделяемаяПанель(){this(false);}
    public РазделяемаяПанель(boolean вертикальная){super(вертикальная?Компоновка.ВЕРТИКАЛЬНАЯ:Компоновка.ГОРИЗОНТАЛЬНАЯ);}
    public boolean вертикальная(){return компоновка()==Компоновка.ВЕРТИКАЛЬНАЯ;}
    @Override public void добавить(Элемент элемент){if(количество()>=2)throw new IllegalStateException("Разделяемая панель вмещает два элемента");super.добавить(элемент);}
    public double положение(){return position.значение();}
    public void положение(double значение){position.значение(значение);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Double> свойство_положения(){return position;}
}
