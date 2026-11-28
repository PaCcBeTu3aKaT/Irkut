package иркут.коллекции;

import java.util.LinkedHashSet;

public final class Множество<T> implements Iterable<T> {
    private final LinkedHashSet<T> values = new LinkedHashSet<>();

    public Множество() {}
    public boolean добавить(T item) { return values.add(item); }
    public boolean содержит(T item) { return values.contains(item); }
    public boolean удалить(T item) { return values.remove(item); }
    public int размер() { return values.size(); }
    public boolean пустое() { return values.isEmpty(); }
    public void очистить() { values.clear(); }
    @Override public java.util.Iterator<T> iterator() { return values.iterator(); }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}
    @Override public String toString() { return values.toString(); }
}
