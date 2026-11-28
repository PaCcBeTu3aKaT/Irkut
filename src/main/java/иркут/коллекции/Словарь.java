package иркут.коллекции;

import java.util.LinkedHashMap;
import java.util.Map;
import иркут.ошибки.НетТакогоКлюча;

public final class Словарь<K,V> {
    private final LinkedHashMap<K,V> values = new LinkedHashMap<>();

    public Словарь() {}
    static void проверитьКлюч(Object key) {
        if(key instanceof Список<?> || key instanceof Массив<?> ||
           key instanceof Словарь<?,?> || key instanceof Множество<?> ||
           key instanceof Double || key instanceof Float)
            throw new IllegalArgumentException("Недопустимый изменяемый или дробный ключ словаря");
    }
    Map<K,V> содержимое() {return values;}
    public void положить(K key, V value) { проверитьКлюч(key);values.put(key, value); }
    public void установить(K key, V value) { проверитьКлюч(key);values.put(key, value); }
    public V найти(K key) {return values.get(key);}
    public V получить(K key) {
        if (!values.containsKey(key)) throw new НетТакогоКлюча("Ключ отсутствует: " + key);
        return values.get(key);
    }
    public boolean содержит_ключ(K key) { return values.containsKey(key); }
    public V удалить(K key) { return values.remove(key); }
    public int размер() { return values.size(); }
    public boolean пустой() { return values.isEmpty(); }
    public void очистить() { values.clear(); }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}
    @Override public String toString() { return values.toString(); }
}
