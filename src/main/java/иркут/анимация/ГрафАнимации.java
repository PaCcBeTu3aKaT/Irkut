package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ГрафАнимации {
    private final Map<String,СостояниеАнимации> состояния=new LinkedHashMap<>();
    private final List<ПереходАнимации> переходы=new ArrayList<>();
    private final Map<String,Boolean> условия=new HashMap<>();
    private СостояниеАнимации текущий,предыдущий;
    private double время,староеВремя,смешивание,прошло;
    private boolean вход=true;
    public ГрафАнимации(СостояниеАнимации начальное){текущий=Objects.requireNonNull(начальное);состояния.put(начальное.имя(),начальное);}
    public void добавить_состояние(СостояниеАнимации состояние){
        Objects.requireNonNull(состояние);if(!текущий.шкала().одинаковые_свойства(состояние.шкала())||состояния.size()>=1024||состояния.putIfAbsent(состояние.имя(),состояние)!=null)throw new IllegalArgumentException("Повтор, лимит или несовместимые дорожки");
    }
    public void добавить_переход(ПереходАнимации переход){Objects.requireNonNull(переход);if(!состояния.containsKey(переход.от())||!состояния.containsKey(переход.к())||переходы.size()>=4096)throw new IllegalArgumentException("Неизвестное состояние или лимит");переходы.add(переход);}
    public void условие(String имя,boolean значение){if(Objects.requireNonNull(имя).isBlank())throw new IllegalArgumentException("Пустое условие");условия.put(имя,значение);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String состояние(){return текущий.имя();}
    public double время(){return текущий.локальное(время);}
    public boolean в_переходе(){return предыдущий!=null;}
    public double доля_перехода(){return предыдущий==null?1:прошло/смешивание;}
    public double число(String имя){double b=текущий.шкала().число(имя,время());return предыдущий==null?b:Интерполяция.линейная(предыдущий.шкала().число(имя,предыдущий.локальное(староеВремя)),b,доля_перехода());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет(String имя){Цвет b=текущий.шкала().цвет(имя,время());return предыдущий==null?b:Интерполяция.цвет(предыдущий.шкала().цвет(имя,предыдущий.локальное(староеВремя)),b,доля_перехода(),true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<СобытиеАнимации> обновить(double дт){
        Плавность.time(дт);var a=текущий;var b=предыдущий;double t=время,u=староеВремя,d=смешивание,p=прошло;boolean enter=вход;
        if(b==null){for(var tr:переходы){if(tr.от().equals(a.имя())&&t>=tr.ожидание()&&Objects.equals(условия.get(tr.условие()),tr.значение())){b=tr.смешивание()>0?a:null;u=t;d=tr.смешивание();p=0;a=состояния.get(tr.к());t=0;enter=true;break;}}}
        double end=Плавность.finite(t+дт);if(дт>0&&end==t)throw new ArithmeticException("Недостаточная точность времени");
        List<СобытиеАнимации> out=события(a,t,end,enter);
        if(b!=null){u=Плавность.finite(u+дт);p=Math.min(d,p+дт);if(p>=d)b=null;}
        текущий=a;предыдущий=b;время=end;староеВремя=u;смешивание=d;прошло=p;вход=false;return out;
    }
    private static List<СобытиеАнимации> события(СостояниеАнимации a,double start,double end,boolean enter){
        var out=new ArrayList<СобытиеАнимации>();var markers=a.события();if(markers.isEmpty())return List.of();double d=a.шкала().длительность();
        if(enter)for(var e:markers)if(e.время()==0)out.add(e);
        if(a.режим()==РежимАнимации.ОДИН_РАЗ){for(var e:markers)if(e.время()>start&&e.время()<=end)out.add(e);return List.copyOf(out);}
        double first=Math.floor(start/d),last=Math.floor(end/d);if(!Double.isFinite(last)||last>0x1.0p52||last-first>4096)throw new IllegalArgumentException("Слишком большой шаг событий");
        for(long c=(long)first;c<=(long)last;c++)for(var e:markers){double at=c*d+e.время();if(at>start&&at<=end){if(out.size()>=4096)throw new IllegalArgumentException("Превышен лимит событий за шаг");out.add(e);}}
        return List.copyOf(out);
    }
}
