package иркут.текст;

import java.util.Objects;
import java.util.regex.Pattern;
import иркут.коллекции.Список;
import иркут.ошибки.ОшибкаФормата;

public final class Текст {
    private Текст() {}
    /** Число кодовых точек Unicode, как и в предыдущих версиях. Для UTF-16 может быть O(n). */
    public static int длина(String текст) {
        Objects.requireNonNull(текст);
        return текст.codePointCount(0,текст.length());
    }
    /** Число кодовых единиц UTF-16. String.length() выполняется за O(1). */
    public static int длина_utf16(String текст) {
        return Objects.requireNonNull(текст).length();
    }
    public static String обрезать(String текст) {return Objects.requireNonNull(текст).strip();}
    public static boolean содержит(String текст,String часть) {return Objects.requireNonNull(текст).contains(Objects.requireNonNull(часть));}
    public static boolean начинается_с(String текст,String начало) {return Objects.requireNonNull(текст).startsWith(Objects.requireNonNull(начало));}
    public static boolean заканчивается_на(String текст,String конец) {return Objects.requireNonNull(текст).endsWith(Objects.requireNonNull(конец));}
    public static String заменить(String текст,String старое,String новое) {return Objects.requireNonNull(текст).replace(Objects.requireNonNull(старое),Objects.requireNonNull(новое));}
    public static Список<String> разделить(String текст,String разделитель) {
        Objects.requireNonNull(текст);Objects.requireNonNull(разделитель);
        if(разделитель.isEmpty())throw new IllegalArgumentException("Разделитель не может быть пустым");
        Список<String> result=new Список<>();
        for(String value:текст.split(Pattern.quote(разделитель),-1))result.добавить(value);
        return result;
    }
    public static int целое32_из(String текст) {
        try{return Integer.parseInt(Objects.requireNonNull(текст).strip());}
        catch(NumberFormatException e){throw new ОшибкаФормата("Некорректное целое32 число: "+текст);}
    }
    public static long целое64_из(String текст) {
        try{return Long.parseLong(Objects.requireNonNull(текст).strip());}
        catch(NumberFormatException e){throw new ОшибкаФормата("Некорректное целое64 число: "+текст);}
    }
    public static double дробное64_из(String текст) {
        try{return Double.parseDouble(Objects.requireNonNull(текст).strip());}
        catch(NumberFormatException e){throw new ОшибкаФормата("Некорректное дробное64 число: "+текст);}
    }
}
