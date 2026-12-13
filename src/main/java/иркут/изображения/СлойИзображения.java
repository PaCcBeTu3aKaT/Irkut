package иркут.изображения;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
/** Редактируемый слой фиксированного размера; снимки пикселей защищены от внешней мутации. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class СлойИзображения {
    private String имя; private Изображение изображение; private МаскаИзображения маска; private int x,y; private double непрозрачность=1; private boolean видимый=true; private РежимНаложения режим=РежимНаложения.ОБЫЧНЫЙ;
    public СлойИзображения(String имя,Изображение изображение){this.имя=java.util.Objects.requireNonNull(имя);this.изображение=изображение.копия();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String имя(){return имя;} public void имя(String значение){имя=java.util.Objects.requireNonNull(значение);}
    public int ширина(){return изображение.ширина();} public int высота(){return изображение.высота();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение изображение(){return изображение.копия();}
    public void изображение(Изображение значение){if(значение.ширина()!=ширина()||значение.высота()!=высота())throw new IllegalArgumentException("Размер слоя фиксирован");изображение=значение.копия();}
    public void установить_пиксель(int x,int y,Цвет цвет){изображение.установить_пиксель(x,y,цвет);}
    public int х(){return x;} public int у(){return y;} public void положение(int х,int у){x=х;y=у;}
    public double непрозрачность(){return непрозрачность;} public void непрозрачность(double значение){if(!(значение>=0&&значение<=1))throw new IllegalArgumentException("Непрозрачность 0–1");непрозрачность=значение;}
    public boolean видимый(){return видимый;} public void видимый(boolean значение){видимый=значение;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РежимНаложения режим(){return режим;} public void режим(РежимНаложения значение){режим=java.util.Objects.requireNonNull(значение);}
    public boolean есть_маска(){return маска!=null;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public МаскаИзображения маска(){if(маска==null)throw new IllegalStateException("Маска не назначена");return маска;}
    public void маска(МаскаИзображения значение){java.util.Objects.requireNonNull(значение);if(значение.ширина()!=ширина()||значение.высота()!=высота())throw new IllegalArgumentException("Размер маски");маска=значение;}
    public void удалить_маску(){маска=null;}
    int[] пиксели(){return изображение.raw();} double покрытие(int i){return маска==null?1:маска.покрытие(i)/255d;}
}
