package irkut;

import иркут.память.Арена;
import иркут.память.Буфер;
import иркут.память.Срез;
import java.util.concurrent.atomic.AtomicReference;

public final class Block2MemoryTest {
    private static int checks;

    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        checks++;
    }

    private static void rejects(Class<? extends Throwable> expected, Runnable action, String label) {
        try { action.run(); }
        catch (Throwable actual) {
            if (!expected.isInstance(actual)) throw new AssertionError(label, actual);
            checks++;
            return;
        }
        throw new AssertionError("Expected " + expected.getName() + ": " + label);
    }

    private static Throwable inThread(Runnable action) throws InterruptedException {
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try { action.run(); } catch (Throwable t) { error.set(t); }
        });
        worker.start();
        worker.join();
        return error.get();
    }

    public static void main(String[] args) throws InterruptedException {
        try (Арена outer = Арена.локальная()) {
            Буфер<Integer> escaped;
            Срез<Integer> slice;
            Буфер<Integer> copy;
            try (Арена inner = Арена.локальная()) {
                escaped = inner.выделить_целое32(4);
                check(escaped.размер() == 4 && escaped.размер_в_байтах() == 16, "size");
                check(escaped.получить_целое32(0) == 0, "zero initial contents");
                escaped.установить_целое32(1, 42);
                slice = escaped.срез(1, 2);
                check(slice.получить_целое32(0) == 42, "slice reads parent");
                slice.установить_целое32(1, 51);
                check(escaped.получить_целое32(2) == 51, "slice writes parent");
                escaped.установить(3, 73);
                check(escaped.получить(3) == 73, "generic access");
                copy = slice.скопировать_в(outer);
                check(copy.получить_целое32(1) == 51, "copy contents");
                rejects(IndexOutOfBoundsException.class, () -> escaped.получить_целое32(-1), "negative index");
                rejects(IndexOutOfBoundsException.class, () -> escaped.установить_целое32(4, 1), "upper bound");
                rejects(IndexOutOfBoundsException.class, () -> escaped.срез(3, 2), "slice bound");
                rejects(IllegalArgumentException.class, () -> escaped.получить_дробное64(0), "wrong layout");
                rejects(NullPointerException.class, () -> escaped.установить(0, null), "null value");
                rejects(IllegalArgumentException.class, () -> inner.выделить_целое32(-1), "negative length");
                rejects(ArithmeticException.class, () -> inner.выделить_целое64(Long.MAX_VALUE), "size overflow");
                check(inner.выделить_целое32(0).размер() == 0, "empty allocation");
                check(inThread(() -> escaped.получить_целое32(0)) instanceof WrongThreadException, "confined thread access");
                check(inner.открыта(), "open arena");
            }
            rejects(IllegalStateException.class, () -> escaped.получить_целое32(1), "use after close");
            rejects(IllegalStateException.class, () -> slice.установить_целое32(0, 7), "slice after close");
            check(copy.получить_целое32(0) == 42 && copy.получить_целое32(1) == 51, "copy lifetime");
        }
        try (Арена a = Арена.локальная()) {
            var i = a.выделить_целое64(1); i.установить_целое64(0, Long.MIN_VALUE); check(i.получить_целое64(0) == Long.MIN_VALUE, "long");
            var f = a.выделить_дробное32(1); f.установить_дробное32(0, -0.0f); check(Float.floatToRawIntBits(f.получить_дробное32(0)) == 0x80000000, "float negative zero");
            var d = a.выделить_дробное64(1); d.установить_дробное64(0, Double.NaN); check(Double.isNaN(d.получить_дробное64(0)), "double NaN");
            var b = a.выделить_байт(1); b.установить_байт(0, (byte)-12); check(b.получить_байт(0) == -12, "byte");
            var s = a.выделить_целое16(1); s.установить_целое16(0, (short)-32000); check(s.получить_целое16(0) == -32000, "short");
            var c = a.выделить_символ(1); c.установить_символ(0, 'И'); check(c.получить_символ(0) == 'И', "char");
            var t = a.выделить_логическое(1); t.установить_логическое(0, true); check(t.получить_логическое(0), "boolean");
        }
        try (Арена a = Арена.локальная(16)) {
            var first = a.выделить_байт(1);
            var second = a.выделить_целое64(1);
            first.установить_байт(0, (byte)7);
            second.установить_целое64(0, 42);
            check(first.получить_байт(0) == 7 && second.получить_целое64(0) == 42, "bump alignment and nonoverlap");
            rejects(IndexOutOfBoundsException.class, () -> a.выделить_байт(1), "bump capacity");
        }
        try (Арена a = Арена.общая(32)) {
            var b = a.выделить_целое32(1);
            check(inThread(() -> b.установить_целое32(0, 99)) == null, "shared access");
            check(b.получить_целое32(0) == 99, "shared value");
            check(inThread(() -> a.выделить_целое64(1).установить_целое64(0, 15)) == null, "shared bump allocation");
        }
        Арена closed = Арена.локальная(16);
        closed.close();
        check(!closed.открыта(), "closed status");
        rejects(IllegalStateException.class, () -> closed.выделить_байт(1), "allocate after close");
        Арена auto = Арена.авто();
        auto.выделить_целое32(1).установить_целое32(0, 1);
        rejects(UnsupportedOperationException.class, auto::close, "automatic arena close forbidden");
        check(auto.открыта(), "automatic arena alive");
        System.out.println("OK: " + checks + " memory checks");
    }
}
