package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class СостояниеАнимации {
    private final String имя;
    private final ВременнаяШкала шкала;
    private final РежимАнимации режим;
    private final List<СобытиеАнимации> события;
    public СостояниеАнимации(String имя,ВременнаяШкала шкала,РежимАнимации режим){this(имя,шкала,режим,List.of());}
    private СостояниеАнимации(String имя,ВременнаяШкала шкала,РежимАнимации режим,List<СобытиеАнимации> события){
        if(Objects.requireNonNull(имя).isBlank()||!(Objects.requireNonNull(шкала).длительность()>0))throw new IllegalArgumentException("Имя и положительная длительность состояния");
        if(Objects.requireNonNull(режим)==РежимАнимации.ТУДА_ОБРАТНО)throw new IllegalArgumentException("Граф поддерживает одиночное и циклическое проигрывание");
        this.имя=имя;this.шкала=шкала;this.режим=режим;this.события=List.copyOf(события);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return имя;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВременнаяШкала шкала(){return шкала;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РежимАнимации режим(){return режим;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СостояниеАнимации с_событием(СобытиеАнимации событие){
        Objects.requireNonNull(событие);if(событие.время()>шкала.длительность()||события.size()>=1024)throw new IllegalArgumentException("Событие вне шкалы или превышен лимит");
        var список=new ArrayList<>(события);список.add(событие);список.sort(Comparator.comparingDouble(СобытиеАнимации::время));return new СостояниеАнимации(имя,шкала,режим,список);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<СобытиеАнимации> события(){return события;}
    double локальное(double время){return режим==РежимАнимации.ЦИКЛ?время%шкала.длительность():Math.min(время,шкала.длительность());}
}
