package иркут.память;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.foreign.MemorySegment;

public final class NativeBindingVerification {
    private static int checks;

    private static void reject(MethodType type, int flags) throws ReflectiveOperationException {
        reject(type, flags, "FFI");
    }

    private static void reject(MethodType type, int flags, String expected) throws ReflectiveOperationException {
        try {
            Нативные.связать(MethodHandles.lookup(), "", MethodHandle.class,
                "__irkut_missing_library__", "__missing_symbol__", type.descriptorString(), flags);
        } catch (IllegalArgumentException ex) {
            if(ex.getMessage().contains(expected)) { checks++; return; }
            throw new AssertionError("Signature validation must precede library lookup", ex);
        }
        throw new AssertionError("Accepted invalid signature: " + type);
    }

    public static void main(String[] args) throws Exception {
        reject(MethodType.methodType(void.class, int[].class), 0);
        reject(MethodType.methodType(void.class, boolean[].class), 1);
        reject(MethodType.methodType(void.class, String[].class), 1);
        reject(MethodType.methodType(void.class, int[][].class), 1);
        reject(MethodType.methodType(void.class, Колбэк.class), 1);
        reject(MethodType.methodType(void.class, АсинхронныйКолбэк.class), 1);
        reject(MethodType.methodType(Буфер.class), 0);
        reject(MethodType.methodType(String.class), 0);
        reject(MethodType.methodType(MemorySegment.class), 0, "контракт времени жизни указателя");
        reject(MethodType.methodType(void.class), 2, "контракт времени жизни указателя");
        reject(MethodType.methodType(MemorySegment.class, MemorySegment.class), 6, "контракт времени жизни указателя");
        reject(MethodType.methodType(MemorySegment.class, MemorySegment.class), 8, "контракт времени жизни указателя");
        reject(MethodType.methodType(MemorySegment.class, MemorySegment.class), 5, "контракт времени жизни указателя");
        reject(MethodType.methodType(MemorySegment.class, int.class), 4, "Источник указателя");
        reject(MethodType.methodType(void.class), -1);
        System.out.println("OK: " + checks + " invalid native binding signatures rejected before lookup");
    }
}
