package иркут.ошибки;
public class ОшибкаГраниц extends IndexOutOfBoundsException {
    public ОшибкаГраниц() {super();}
    public ОшибкаГраниц(String текст) {super(текст);}
}
