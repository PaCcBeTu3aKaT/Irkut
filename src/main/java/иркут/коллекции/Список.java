package иркут.коллекции;

import java.util.ArrayList;
import java.util.Objects;

public final class Список<T> implements Iterable<T> {
    private final ArrayList<T> values = new ArrayList<>();

    public Список() {}
    public void добавить(T item) { values.add(item); }
    public T получить(int index) { return values.get(index); }
    public void установить(int index, T item) { values.set(index, item); }
    public T удалить(int index) { return values.remove(index); }
    public T удалить_по_индексу(int index) {return values.remove(index);}
    public int размер() { return values.size(); }
    public boolean пустой() { return values.isEmpty(); }
    public boolean содержит(T item) { return values.contains(item); }
    public void очистить() { values.clear(); }
    @Override public java.util.Iterator<T> iterator() { return values.iterator(); }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}
    @Override public String toString() { return values.toString(); }
}
