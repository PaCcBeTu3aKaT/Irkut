package иркут.ошибки;
public class НетТакогоКлюча extends RuntimeException {
    public НетТакогоКлюча() {super();}
    public НетТакогоКлюча(String текст) {super(текст);}
}
