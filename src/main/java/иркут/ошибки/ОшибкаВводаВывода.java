package иркут.ошибки;
import java.io.IOException;
public class ОшибкаВводаВывода extends IOException {
    public ОшибкаВводаВывода() {super();}
    public ОшибкаВводаВывода(String текст) {super(текст);}
}
