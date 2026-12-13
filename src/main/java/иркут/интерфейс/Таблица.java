package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Таблица extends Элемент {
    private final List<String> columns=new ArrayList<>();private final Свойство<List<List<String>>> rows=new Свойство<>(List.of(),x->{for(var row:x)if(columns.isEmpty()||row.size()!=columns.size())throw new IllegalArgumentException("Число ячеек");},x->x.stream().map(List::copyOf).toList());private final Свойство<Integer> selection=new Свойство<>(-1,x->{if(x< -1||x>=rows.значение().size())throw new IndexOutOfBoundsException(x);});private Consumer<Integer> change=x->{};private boolean editable;private Runnable edit=()->{};
    public Таблица(){rows.наблюдать(x->{if(индекс()>=x.size())индекс(-1);});}public void добавить_столбец(String title){Objects.requireNonNull(title);if(!rows.значение().isEmpty())throw new IllegalStateException("Сначала очистите строки");columns.add(title);}
    public void добавить_строку(List<String> cells){var copy=List.copyOf(cells);if(columns.isEmpty()||copy.size()!=columns.size())throw new IllegalArgumentException("Число ячеек");var a=new ArrayList<>(rows.значение());a.add(copy);rows.значение(a);}
    public void удалить_строку(int row){int old=индекс();var a=new ArrayList<>(rows.значение());a.remove(row);rows.значение(a);if(old==row)selection.значение(-1);else if(old>row)selection.значение(old-1);}
    public void очистить_строки(){rows.значение(List.of());selection.значение(-1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<String> столбцы(){return List.copyOf(columns);}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<List<String>> строки(){return rows.значение();}
    public int количество_строк(){return rows.значение().size();}public int количество_столбцов(){return columns.size();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String ячейка(int row,int column){return rows.значение().get(row).get(column);}public void ячейка(int row,int column,String text){var copy=new ArrayList<>(rows.значение().get(row));copy.set(column,Objects.requireNonNull(text));var a=new ArrayList<>(rows.значение());a.set(row,List.copyOf(copy));rows.значение(a);}
    public boolean редактируемая(){return editable;}public void редактируемая(boolean x){editable=x;}
    public void при_редактировании(Runnable x){edit=Objects.requireNonNull(x);}public boolean изменить_ячейку(int row,int column,String text){Objects.requireNonNull(text);String old=ячейка(row,column);if(!активен()||!editable)return false;if(!old.equals(text)){ячейка(row,column,text);edit.run();}return true;}
    public int индекс(){return selection.значение();}public void индекс(int x){selection.значение(x);}public void при_изменении(Consumer<Integer> x){change=Objects.requireNonNull(x);}public boolean выбрать(int x){selection.проверить(x);if(!активен())return false;if(x!=индекс()){индекс(x);change.accept(x);}return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Integer> свойство_индекса(){return selection;}
    public void очистить_столбцы(){очистить_строки();columns.clear();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<List<List<String>>> свойство_строк(){return rows;}
    public void добавить_строку(иркут.коллекции.Список<String> cells){var a=new ArrayList<String>();for(String x:cells)a.add(x);добавить_строку(a);}
}
