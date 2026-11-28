package иркут.ошибки;
public class ОшибкаПустогоЗначения extends RuntimeException {
    public ОшибкаПустогоЗначения() {super();}
    public ОшибкаПустогоЗначения(String текст) {super(текст);}
}
