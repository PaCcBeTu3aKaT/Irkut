package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Прокрутка extends Контейнер {
    private boolean fitWidth=true,fitHeight=false;private double x,y;
    public Прокрутка(){super(Компоновка.ВЕРТИКАЛЬНАЯ);}public Прокрутка(Элемент content){this();добавить(content);}
    @Override public void добавить(Элемент e){if(количество()!=0)throw new IllegalStateException("Прокрутка вмещает один элемент");super.добавить(e);}
    public boolean по_ширине(){return fitWidth;}public void по_ширине(boolean x){fitWidth=x;}public boolean по_высоте(){return fitHeight;}public void по_высоте(boolean x){fitHeight=x;}
    public double горизонталь(){return x;}public double вертикаль(){return y;}public void положение(double a,double b){if(!(a>=0&&a<=1&&b>=0&&b<=1))throw new IllegalArgumentException("Положение 0–1");x=a;y=b;}
}
