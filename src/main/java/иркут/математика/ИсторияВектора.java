package иркут.математика;

@FunctionalInterface
public interface ИсторияВектора {
    Вектор вычислить(double t);
    default Вектор evaluate(double t){return вычислить(t);}
}
