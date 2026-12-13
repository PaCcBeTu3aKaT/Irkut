package иркут.анимация.скелетная;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация.скелетная")
public final class СмешиваниеПоз {
    private СмешиваниеПоз(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Map<String,ПозаКости> смешать(Скелет скелет,КлипСкелета первый,double времяПервого,КлипСкелета второй,double времяВторого,double вес){
        доля(вес);var a=первый.вычислить(времяПервого);var b=второй.вычислить(времяВторого);var result=new LinkedHashMap<String,ПозаКости>();for(String n:скелет.имена_костей())result.put(n,ПозаКости.интерполировать(a.getOrDefault(n,ПозаКости.покой()),b.getOrDefault(n,ПозаКости.покой()),вес));return Map.copyOf(result);
    }
    public static void наложить(Скелет скелет,КлипСкелета клип,double время,double вес,List<String> кости){
        доля(вес);var poses=клип.вычислить(время);var result=new LinkedHashMap<String,ПозаКости>();for(String n:List.copyOf(кости)){var old=скелет.поза_кости(n);if(poses.containsKey(n))result.put(n,ПозаКости.интерполировать(old,poses.get(n),вес));}скелет.применить_позы(result);
    }
    private static void доля(double v){if(!(v>=0&&v<=1))throw new IllegalArgumentException("Вес от 0 до 1");}
}
