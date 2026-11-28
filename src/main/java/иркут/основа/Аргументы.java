package иркут.основа;

import иркут.коллекции.Массив;

public final class Аргументы {
    private static final ThreadLocal<String[]> APPLICATION_ARGS=ThreadLocal.withInitial(()->new String[0]);
    private Аргументы() {}
    public static void установить_для_программы(String[] args) {
        APPLICATION_ARGS.set(args==null?new String[0]:args.clone());
    }
    public static Массив<String> получить() {
        String[] data=APPLICATION_ARGS.get();
        Массив<String> copy=new Массив<>(data.length);
        for(int i=0;i<data.length;i++)copy.установить(i,data[i]);
        return copy;
    }
}
