package иркут.рантайм;

import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Stable switch keys for enums compiled in a different artifact. */
public final class EnumSwitch {
    private EnumSwitch() {}
    private static final ClassValue<ConcurrentHashMap<String,int[]>> MAPS = new ClassValue<>() {
        @Override protected ConcurrentHashMap<String,int[]> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };
    public static int key(Enum<?> value, String schema) {
        Class<?> type=value.getDeclaringClass();
        int[] mapping=MAPS.get(type).computeIfAbsent(schema,s -> {
            var keys=new HashMap<String,Integer>();
            String[] names=s.split("\u0000",-1);
            for(int i=0;i<names.length;i++)keys.put(names[i],i);
            Object[] constants=type.getEnumConstants();
            int[] map=new int[constants.length];Arrays.fill(map,-1);
            for(Object item:constants){Enum<?> e=(Enum<?>)item;map[e.ordinal()]=keys.getOrDefault(e.name(),-1);}
            return map;
        });
        return mapping[value.ordinal()];
    }
}
