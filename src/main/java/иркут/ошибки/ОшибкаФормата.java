package иркут.ошибки;
public class ОшибкаФормата extends RuntimeException {
    public ОшибкаФормата() {super();}
    public ОшибкаФормата(String текст) {super(текст);}
}
