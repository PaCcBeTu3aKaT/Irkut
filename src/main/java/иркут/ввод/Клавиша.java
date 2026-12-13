package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public enum Клавиша { НЕИЗВЕСТНАЯ, ПРОБЕЛ, ВВОД, ВЫХОД, ТАБУЛЯЦИЯ, НАЗАД, УДАЛИТЬ, ВСТАВИТЬ, ДОМОЙ, КОНЕЦ, СТРАНИЦА_ВВЕРХ, СТРАНИЦА_ВНИЗ, ВЛЕВО, ВПРАВО, ВВЕРХ, ВНИЗ, СДВИГ, КОНТРОЛЬ, АЛЬТ, МЕТА, КАПС, ЦИФРОВОЙ_ЗАМОК, ПАУЗА, СНИМОК, МИНУС, РАВНО, ТОЧКА, ЗАПЯТАЯ, КОСАЯ, ОБРАТНАЯ_КОСАЯ, ТОЧКА_С_ЗАПЯТОЙ, АПОСТРОФ, ЛЕВАЯ_СКОБКА, ПРАВАЯ_СКОБКА, ГРАВИС, A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U, V, W, X, Y, Z, ЦИФРА_0, ЦИФРА_1, ЦИФРА_2, ЦИФРА_3, ЦИФРА_4, ЦИФРА_5, ЦИФРА_6, ЦИФРА_7, ЦИФРА_8, ЦИФРА_9, F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12;
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Клавиша по_имени(String name){String s=Objects.requireNonNull(name).strip().toUpperCase(Locale.ROOT);if(s.length()==1&&s.charAt(0)>='0'&&s.charAt(0)<='9')s="ЦИФРА_"+s;return switch(s){case "SPACE"->ПРОБЕЛ;case "ENTER","RETURN"->ВВОД;case "ESC","ESCAPE"->ВЫХОД;case "SHIFT"->СДВИГ;case "CTRL","CONTROL"->КОНТРОЛЬ;case "ALT"->АЛЬТ;case "META","SUPER"->МЕТА;case "LEFT"->ВЛЕВО;case "RIGHT"->ВПРАВО;case "UP"->ВВЕРХ;case "DOWN"->ВНИЗ;case "TAB"->ТАБУЛЯЦИЯ;case "BACKSPACE"->НАЗАД;case "DELETE"->УДАЛИТЬ;default->valueOf(s);};}
}
