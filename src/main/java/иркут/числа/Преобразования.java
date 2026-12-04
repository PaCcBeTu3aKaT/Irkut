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
    public static byte байт(int value) {return (byte)value;}
    public static byte байт(long value) {return (byte)value;}
    public static byte байт(float value) {return (byte)целое32(value);}
    public static byte байт(double value) {return (byte)целое32(value);}
    public static byte байт(String value) {
        try {return Byte.parseByte(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в байт: " + value);
        }
    }
    public static short целое16(int value) {return (short)value;}
    public static short целое16(long value) {return (short)value;}
    public static short целое16(float value) {return (short)целое32(value);}
    public static short целое16(double value) {return (short)целое32(value);}
    public static short целое16(String value) {
        try {return Short.parseShort(value);} catch(NumberFormatException ex) {
            throw new ОшибкаФормата("Невозможно преобразовать строку в целое16: " + value);
        }
    }
    public static char символ(int value) {return (char)value;}
    public static char символ(long value) {return (char)value;}
    public static char символ(float value) {return (char)целое32(value);}
    public static char символ(double value) {return (char)целое32(value);}
    public static char символ(String value) {
        if(value==null || value.length()!=1)
            throw new ОшибкаФормата("Невозможно преобразовать строку в символ: " + value);
        return value.charAt(0);
    }
}
