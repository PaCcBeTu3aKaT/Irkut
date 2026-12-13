package иркут.совместимость.javafx;
import иркут.ввод.*;
import иркут.рантайм.IrkutMetadata;
import javafx.scene.Node;
import javafx.scene.input.*;
import javafx.event.EventHandler;
import javafx.beans.value.ChangeListener;
import java.util.Objects;
public final class ВводJavaFX implements AutoCloseable {
    private final Ввод input;private Node node;
    private final EventHandler<KeyEvent> keys=this::клавиатура;
    private final EventHandler<MouseEvent> mouse=this::мышь;
    private final EventHandler<ScrollEvent> scroll=this::прокрутка;
    private final ChangeListener<Boolean> focus=(o,a,b)->{if(!b)потеря_фокуса();};
    public ВводJavaFX(Ввод input){this.input=Objects.requireNonNull(input);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Клавиша клавиша(KeyCode k){return switch(k.name()){case "DIGIT0"->Клавиша.ЦИФРА_0;case "DIGIT1"->Клавиша.ЦИФРА_1;case "DIGIT2"->Клавиша.ЦИФРА_2;case "DIGIT3"->Клавиша.ЦИФРА_3;case "DIGIT4"->Клавиша.ЦИФРА_4;case "DIGIT5"->Клавиша.ЦИФРА_5;case "DIGIT6"->Клавиша.ЦИФРА_6;case "DIGIT7"->Клавиша.ЦИФРА_7;case "DIGIT8"->Клавиша.ЦИФРА_8;case "DIGIT9"->Клавиша.ЦИФРА_9;case "HOME"->Клавиша.ДОМОЙ;case "END"->Клавиша.КОНЕЦ;case "PAGE_UP"->Клавиша.СТРАНИЦА_ВВЕРХ;case "PAGE_DOWN"->Клавиша.СТРАНИЦА_ВНИЗ;case "INSERT"->Клавиша.ВСТАВИТЬ;case "CAPS"->Клавиша.КАПС;case "NUM_LOCK"->Клавиша.ЦИФРОВОЙ_ЗАМОК;case "PAUSE"->Клавиша.ПАУЗА;case "PRINTSCREEN"->Клавиша.СНИМОК;case "MINUS"->Клавиша.МИНУС;case "EQUALS"->Клавиша.РАВНО;case "PERIOD"->Клавиша.ТОЧКА;case "COMMA"->Клавиша.ЗАПЯТАЯ;case "SLASH"->Клавиша.КОСАЯ;case "BACK_SLASH"->Клавиша.ОБРАТНАЯ_КОСАЯ;case "SEMICOLON"->Клавиша.ТОЧКА_С_ЗАПЯТОЙ;case "QUOTE"->Клавиша.АПОСТРОФ;case "OPEN_BRACKET"->Клавиша.ЛЕВАЯ_СКОБКА;case "CLOSE_BRACKET"->Клавиша.ПРАВАЯ_СКОБКА;case "BACK_QUOTE"->Клавиша.ГРАВИС;case "BACK_SPACE"->Клавиша.НАЗАД;case "ALT_GRAPH"->Клавиша.АЛЬТ;default->{try{yield Клавиша.по_имени(k.name());}catch(IllegalArgumentException ex){yield Клавиша.НЕИЗВЕСТНАЯ;}}};}
    public void клавиатура(KeyEvent e){if(e.getEventType()==KeyEvent.KEY_TYPED){if(!KeyEvent.CHAR_UNDEFINED.equals(e.getCharacter()))input.текст(e.getCharacter());}else if(e.getEventType()==KeyEvent.KEY_PRESSED||e.getEventType()==KeyEvent.KEY_RELEASED)input.клавиша(клавиша(e.getCode()),e.getEventType()==KeyEvent.KEY_PRESSED);}
    public void мышь(MouseEvent e){var t=e.getEventType();if(t!=MouseEvent.MOUSE_PRESSED&&t!=MouseEvent.MOUSE_RELEASED&&t!=MouseEvent.MOUSE_MOVED&&t!=MouseEvent.MOUSE_DRAGGED)return;input.положение_мыши(e.getX(),e.getY());if(t==MouseEvent.MOUSE_PRESSED||t==MouseEvent.MOUSE_RELEASED){КнопкаМыши b=switch(e.getButton().name()){case "PRIMARY"->КнопкаМыши.ЛЕВАЯ;case "SECONDARY"->КнопкаМыши.ПРАВАЯ;case "MIDDLE"->КнопкаМыши.СРЕДНЯЯ;case "BACK"->КнопкаМыши.ДОПОЛНИТЕЛЬНАЯ_1;case "FORWARD"->КнопкаМыши.ДОПОЛНИТЕЛЬНАЯ_2;default->null;};if(b!=null)input.кнопка_мыши(b,t==MouseEvent.MOUSE_PRESSED);}}
    public void прокрутка(ScrollEvent e){if(e.getEventType()==ScrollEvent.SCROLL)input.прокрутка(-e.getDeltaX(),-e.getDeltaY());}
    public void потеря_фокуса(){input.потеря_фокуса();}
    public void подключить(Node n){Objects.requireNonNull(n);if(node!=null)throw new IllegalStateException("Адаптер уже подключён");node=n;n.addEventHandler(KeyEvent.ANY,keys);n.addEventHandler(MouseEvent.ANY,mouse);n.addEventHandler(ScrollEvent.SCROLL,scroll);n.focusedProperty().addListener(focus);}
    public void отключить(){if(node==null)return;node.removeEventHandler(KeyEvent.ANY,keys);node.removeEventHandler(MouseEvent.ANY,mouse);node.removeEventHandler(ScrollEvent.SCROLL,scroll);node.focusedProperty().removeListener(focus);node=null;потеря_фокуса();}
    @Override public void close(){отключить();}
}
