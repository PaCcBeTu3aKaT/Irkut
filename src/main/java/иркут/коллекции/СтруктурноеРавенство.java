package иркут.коллекции;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class СтруктурноеРавенство {
    private СтруктурноеРавенство() {}

    static boolean равны(Object left,Object right) {
        // Primitive-backed arrays cannot contain recursive references. Avoid
        // allocating the cycle-detection graph for this common hot path.
        if(left==right)return true;
        if(left instanceof Массив<?> a && right instanceof Массив<?> b
                && a.совместимыйПримитивныйТип(b))return a.одинаковыеПримитивы(b);
        if(left instanceof Список<?> a && right instanceof Список<?> b
                && a.совместимыйПримитивныйТип(b))return a.одинаковыеПримитивы(b);
        if(left instanceof Словарь<?,?> a && right instanceof Словарь<?,?> b
                && a.совместимыйПримитивныйТип(b))return a.одинаковыеПримитивы(b);
        if(left instanceof Множество<?> a && right instanceof Множество<?> b
                && a.совместимыйПримитивныйТип(b))return a.одинаковыеПримитивы(b);
        return сравнить(left,right,new IdentityHashMap<>());
    }

    private static boolean сравнить(Object left,Object right,
            IdentityHashMap<Object,IdentityHashMap<Object,Boolean>> seen) {
        if(left==right)return true;
        if(left==null || right==null || left.getClass()!=right.getClass())return false;
        boolean container=left instanceof Список<?> || left instanceof Массив<?> ||
                left instanceof Словарь<?,?> || left instanceof Множество<?>;
        if(!container)return Objects.equals(left,right);
        IdentityHashMap<Object,Boolean> matches=seen.computeIfAbsent(left,k->new IdentityHashMap<>());
        if(matches.containsKey(right))return true;
        matches.put(right,Boolean.TRUE);
        boolean result;
        if(left instanceof Список<?> a && right instanceof Список<?> b) {
            if(a.размер()!=b.размер())result=false;
            else if(a.совместимыйПримитивныйТип(b))result=a.одинаковыеПримитивы(b);
            else {
                result=true;
                for(int i=0;i<a.размер();i++)if(!сравнить(a.получить(i),b.получить(i),seen)){
                    result=false;break;
                }
            }
        } else if(left instanceof Массив<?> a && right instanceof Массив<?> b) {
            if(a.размер()!=b.размер())result=false;
            else if(a.совместимыйПримитивныйТип(b)) result=a.одинаковыеПримитивы(b);
            else {
                result=true;
                for(int i=0;i<a.размер();i++)if(!сравнить(a.получить(i),b.получить(i),seen)){
                    result=false;break;
                }
            }
        } else if(left instanceof Словарь<?,?> a && right instanceof Словарь<?,?> b) {
            if(a.совместимыйПримитивныйТип(b)) result=a.одинаковыеПримитивы(b);
            else {
                Map<?,?> av=a.содержимое(),bv=b.содержимое();
                result=av.size()==bv.size();
                if(result)for(var e:av.entrySet()) {
                    if(!bv.containsKey(e.getKey()) || !сравнить(e.getValue(),bv.get(e.getKey()),seen)){
                        result=false;break;
                    }
                }
            }
        } else if(left instanceof Множество<?> a && right instanceof Множество<?> b) {
            if(a.размер()!=b.размер())result=false;
            else if(a.совместимыйПримитивныйТип(b))result=a.одинаковыеПримитивы(b);
            else {
                List<Object> unmatched=new ArrayList<>();
                b.forEach(unmatched::add);
                result=true;
                for(Object item:a) {
                    int match=-1;
                    for(int i=0;i<unmatched.size();i++) {
                        IdentityHashMap<Object,IdentityHashMap<Object,Boolean>> branch=copy(seen);
                        if(сравнить(item,unmatched.get(i),branch)) { match=i; break; }
                    }
                    if(match<0){result=false;break;}
                    unmatched.remove(match);
                }
            }
        } else result=false;
        if(!result)matches.remove(right);
        return result;
    }

    private static IdentityHashMap<Object,IdentityHashMap<Object,Boolean>> copy(
            IdentityHashMap<Object,IdentityHashMap<Object,Boolean>> original) {
        IdentityHashMap<Object,IdentityHashMap<Object,Boolean>> result=new IdentityHashMap<>();
        for(var item:original.entrySet())result.put(item.getKey(),new IdentityHashMap<>(item.getValue()));
        return result;
    }

    static int хеш(Object value) {
        // An acyclic primitive array needs no identity-based cycle tracking.
        if(value instanceof Массив<?> array && array.примитивный())
            return array.хешПримитивов();
        if(value instanceof Список<?> list && list.примитивный())return list.хешПримитивов();
        if(value instanceof Словарь<?,?> map && map.примитивный())return map.хешПримитивов();
        if(value instanceof Множество<?> set && set.примитивный())return set.хешПримитивов();
        return вычислитьХеш(value,new IdentityHashMap<>());
    }
    private static int вычислитьХеш(Object value,IdentityHashMap<Object,Boolean> active) {
        if(value==null)return 0;
        if(!(value instanceof Список<?> || value instanceof Массив<?> ||
             value instanceof Словарь<?,?> || value instanceof Множество<?>))return value.hashCode();
        if(active.put(value,Boolean.TRUE)!=null)return 0;
        int hash;
        try {
            if(value instanceof Список<?> list) {
                if(list.примитивный())hash=list.хешПримитивов();
                else {
                    hash=1;
                    for(Object item:list)hash=31*hash+вычислитьХеш(item,active);
                }
            } else if(value instanceof Массив<?> array) {
                if(array.примитивный()) hash=array.хешПримитивов();
                else {
                    hash=1;
                    for(Object item:array)hash=31*hash+вычислитьХеш(item,active);
                }
            } else if(value instanceof Словарь<?,?> map) {
                if(map.примитивный()) return map.хешПримитивов();
                hash=0;
                for(var entry:map.содержимое().entrySet())
                    hash+=Objects.hashCode(entry.getKey())^вычислитьХеш(entry.getValue(),active);
            } else {
                if(value instanceof Множество<?> set && set.примитивный()) return set.хешПримитивов();
                hash=0;
                for(Object item:(Множество<?>)value)hash+=вычислитьХеш(item,active);
            }
            return hash;
        } finally {active.remove(value);}
    }
}
