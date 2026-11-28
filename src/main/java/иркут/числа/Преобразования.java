package иркут.числа;

import иркут.ошибки.АрифметическаяОшибка;
import иркут.ошибки.ОшибкаФормата;

public final class Преобразования {
    private Преобразования() {}

    public static int целое32(long value) {
        if(value<Integer.MIN_VALUE || value>Integer.MAX_VALUE)
            throw new АрифметическаяОшибка("Значение не помещается в целое32: " + value);
        return (int)value;
    }
    public static int целое32(double value) {
        if(!Double.isFinite(value) || value < -0x1.0p31 || value >= 0x1.0p31)
            throw new АрифметическаяОшибка("Значение не помещается в целое32: " + value);
        return (int)value;
    }
    public static int целое32(float value) {return целое32((double)value);}

    public static long целое64(double value) {
        if(!Double.isFinite(value) || value < -0x1.0p63 || value >= 0x1.0p63)
            throw new АрифметическаяОшибка("Значение не помещается в целое64: " + value);
        return (long)value;
    }
    public static long целое64(float value) {return целое64((double)value);}

    public static int целое32(String value) {
        try {return Integer.parseInt(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в целое32: " + value);
        }
    }
    public static long целое64(String value) {
        try {return Long.parseLong(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в целое64: " + value);
        }
    }
    public static float дробное32(String value) {
        try {return Float.parseFloat(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в дробное32: " + value);
        }
    }
    public static double дробное64(String value) {
        try {return Double.parseDouble(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в дробное64: " + value);
        }
    }
}
