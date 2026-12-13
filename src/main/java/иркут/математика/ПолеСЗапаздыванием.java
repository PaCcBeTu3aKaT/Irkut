package иркут.математика;

@FunctionalInterface
public interface ПолеСЗапаздыванием {
    Вектор вычислить(double t,Вектор current,Вектор delayed);
    default Вектор evaluate(double t,Вектор current,Вектор delayed){return вычислить(t,current,delayed);}
}
