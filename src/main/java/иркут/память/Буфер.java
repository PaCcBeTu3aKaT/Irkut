package иркут.память;

import java.lang.foreign.MemorySegment;

public final class Буфер<T> extends Срез<T> {
    Буфер(MemorySegment segment, Вид вид) {super(segment,вид);}
    Буфер(Колонки columns, Структуры.Описание dense) {super(columns,dense);}
    Буфер(Арена арена, long размер, Вид вид) {
        super(арена.выделить(размер, вид.layout), вид);
    }
    Буфер(Арена арена, long размер, Структуры.Описание dense) {
        super(выделить(арена,размер,dense), dense);
    }
    private static MemorySegment выделить(Арена arena,long count,Структуры.Описание dense) {
        if(count<0)throw new IllegalArgumentException("Отрицательный размер буфера");
        return arena.выделить_байты(Math.multiplyExact(count,dense.stride()),dense.layout.byteAlignment());
    }
}
