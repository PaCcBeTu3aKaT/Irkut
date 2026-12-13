package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class ДействияВвода {
    private final Map<String,List<java.util.function.Predicate<Состояние>>> bindings=new LinkedHashMap<>();private Set<String> held=Set.of(),pressed=Set.of(),released=Set.of();private КадрВвода previous;
    public ДействияВвода(){}
    private static String name(String n){if(Objects.requireNonNull(n).isBlank())throw new IllegalArgumentException("Пустое действие");return n;}
    private void bind(String name,java.util.function.Predicate<Состояние> predicate){bindings.computeIfAbsent(name(name),k->new ArrayList<>()).add(predicate);}
    public void привязать(String name,Клавиша key){Objects.requireNonNull(key);bind(name,f->f.keys.get(key.ordinal()));} 
    public void привязать(String name,КомбинацияКлавиш keys){Objects.requireNonNull(keys);bind(name,f->keys.downBits(f.keys));} 
    public void привязать(String name,КнопкаМыши button){Objects.requireNonNull(button);bind(name,f->f.mouse.get(button.ordinal()));} 
    public void привязать_контроллер(String name,int id,int button){if(id<0)throw new IllegalArgumentException();Контроллер.index(button);bind(name,f->f.buttons.containsKey(id)&&f.buttons.get(id).get(button));} 
    public void привязать_ось(String name,int id,int axis,double threshold){if(id<0||!(Math.abs(threshold)>0&&Math.abs(threshold)<=1))throw new IllegalArgumentException();Контроллер.index(axis);bind(name,f->{double x=f.axes.containsKey(id)?f.axes.get(id)[axis]:0;return threshold>0?x>=threshold:x<=threshold;});} 
    public void удалить(String name){bindings.remove(name(name));} 
    private static final class Состояние {
        final BitSet keys,mouse;final Map<Integer,BitSet> buttons=new HashMap<>();final Map<Integer,double[]> axes=new HashMap<>();
        Состояние(КадрВвода frame){keys=(BitSet)frame.initialKeys.clone();mouse=(BitSet)frame.initialButtons.clone();for(var c:frame.initialControllers.values())if(c.connected){buttons.put(c.id,(BitSet)c.held.clone());axes.put(c.id,c.axes.clone());}}
        boolean apply(СобытиеВвода e){var t=e.type;int i=e.code,id=e.device;if(t==ТипСобытияВвода.КЛАВИША_НАЖАТА||t==ТипСобытияВвода.КЛАВИША_ОТПУЩЕНА){boolean down=t==ТипСобытияВвода.КЛАВИША_НАЖАТА,changed=keys.get(i)!=down;keys.set(i,down);return changed;}if(t==ТипСобытияВвода.МЫШЬ_НАЖАТА||t==ТипСобытияВвода.МЫШЬ_ОТПУЩЕНА){boolean down=t==ТипСобытияВвода.МЫШЬ_НАЖАТА,changed=mouse.get(i)!=down;mouse.set(i,down);return changed;}if(t==ТипСобытияВвода.ФОКУС_ПОТЕРЯН){keys.clear();mouse.clear();for(var b:buttons.values())b.clear();for(var a:axes.values())Arrays.fill(a,0);return true;}if(t==ТипСобытияВвода.КОНТРОЛЛЕР_ПОДКЛЮЧЁН){buttons.putIfAbsent(id,new BitSet());axes.putIfAbsent(id,new double[256]);return true;}if(t==ТипСобытияВвода.КОНТРОЛЛЕР_ОТКЛЮЧЁН){buttons.remove(id);axes.remove(id);return true;}if(!buttons.containsKey(id))return false;if(t==ТипСобытияВвода.ОСЬ_КОНТРОЛЛЕРА){double[] a=axes.get(id);boolean changed=a[i]!=e.x;a[i]=e.x;return changed;}if(t==ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_НАЖАТА||t==ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_ОТПУЩЕНА){BitSet b=buttons.get(id);boolean down=t==ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_НАЖАТА,changed=b.get(i)!=down;b.set(i,down);return changed;}return false;}
    }
    private Set<String> evaluate(Состояние state){var h=new HashSet<String>();for(var e:bindings.entrySet())for(var p:e.getValue())if(p.test(state)){h.add(e.getKey());break;}return h;}
    private static void transitions(Set<String> old,Set<String> next,Set<String> p,Set<String> r){for(String n:next)if(!old.contains(n))p.add(n);for(String n:old)if(!next.contains(n))r.add(n);}
    public void обновить(КадрВвода frame){Objects.requireNonNull(frame);if(frame==previous)return;var state=new Состояние(frame);var p=new HashSet<String>();var r=new HashSet<String>();Set<String> h=evaluate(state);transitions(held,h,p,r);for(var e:frame.events)if(state.apply(e)){Set<String> next=evaluate(state);transitions(h,next,p,r);h=next;}held=Set.copyOf(h);pressed=Set.copyOf(p);released=Set.copyOf(r);previous=frame;} 
    public boolean удерживается(String n){return held.contains(n);} 
    public boolean нажато(String n){return pressed.contains(n);} 
    public boolean отпущено(String n){return released.contains(n);} 
}
