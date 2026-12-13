package иркут.математика;

@FunctionalInterface
public interface ВекторноеПоле {
    Вектор вычислить(double t,Вектор y);
    default Вектор evaluate(double t,Вектор y){return вычислить(t,y);}
}
