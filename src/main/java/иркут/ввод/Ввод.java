package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class Ввод {
    private final int limit; private final ArrayDeque<СобытиеВвода> pending=new ArrayDeque<>(); private final BitSet keys=new BitSet(), buttons=new BitSet(); private Map<Integer,Контроллер> pads=new HashMap<>(); private double x,y; private boolean known;private long frame;
    public Ввод(){this(65536);} public Ввод(int limit){if(limit<1)throw new IllegalArgumentException("Лимит очереди");this.limit=limit;}
    private void post(ТипСобытияВвода t,int code,int dev,double x,double y,String text){if(pending.size()>=limit)throw new IllegalStateException("Очередь ввода переполнена; обработайте кадр");pending.add(new СобытиеВвода(t,code,dev,x,y,text));}
    private static double finite(double v){if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечное значение");return v;}
    public synchronized void клавиша(Клавиша k,boolean down){Objects.requireNonNull(k);if(k!=Клавиша.НЕИЗВЕСТНАЯ)post(down?ТипСобытияВвода.КЛАВИША_НАЖАТА:ТипСобытияВвода.КЛАВИША_ОТПУЩЕНА,k.ordinal(),0,0,0,"");} 
    public synchronized void текст(String text){Objects.requireNonNull(text);if(!text.isEmpty())post(ТипСобытияВвода.ТЕКСТ,0,0,0,0,text);} 
    public synchronized void кнопка_мыши(КнопкаМыши b,boolean down){post(down?ТипСобытияВвода.МЫШЬ_НАЖАТА:ТипСобытияВвода.МЫШЬ_ОТПУЩЕНА,b.ordinal(),0,0,0,"");} 
    public synchronized void положение_мыши(double x,double y){post(ТипСобытияВвода.МЫШЬ_ПЕРЕМЕЩЕНА,0,0,finite(x),finite(y),"");} 
    public synchronized void прокрутка(double x,double y){post(ТипСобытияВвода.ПРОКРУТКА,0,0,finite(x),finite(y),"");} 
    private static int device(int id){if(id<0)throw new IllegalArgumentException("Номер устройства");return id;}
    public synchronized void подключение(int id,boolean connected){post(connected?ТипСобытияВвода.КОНТРОЛЛЕР_ПОДКЛЮЧЁН:ТипСобытияВвода.КОНТРОЛЛЕР_ОТКЛЮЧЁН,0,device(id),0,0,"");} 
    public synchronized void кнопка_контроллера(int id,int button,boolean down){post(down?ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_НАЖАТА:ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_ОТПУЩЕНА,Контроллер.index(button),device(id),0,0,"");} 
    public synchronized void ось_контроллера(int id,int axis,double value){if(!(value>=-1&&value<=1))throw new IllegalArgumentException("Ось от −1 до 1");post(ТипСобытияВвода.ОСЬ_КОНТРОЛЛЕРА,Контроллер.index(axis),device(id),value,0,"");} 
    public synchronized void потеря_фокуса(){post(ТипСобытияВвода.ФОКУС_ПОТЕРЯН,0,0,0,0,"");} 
    public synchronized void сброс(){pending.clear();pending.add(new СобытиеВвода(ТипСобытияВвода.ФОКУС_ПОТЕРЯН,0,0,0,0,""));} 
    public synchronized int ожидает(){return pending.size();} 
    private static void change(BitSet h,BitSet p,BitSet r,int i,boolean down){if(h.get(i)==down)return;h.set(i,down);(down?p:r).set(i);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public synchronized КадрВвода кадр(){BitSet ik=(BitSet)keys.clone(),ib=(BitSet)buttons.clone();Map<Integer,Контроллер> ic=pads;BitSet kp=new BitSet(),kr=new BitSet(),mp=new BitSet(),mr=new BitSet();StringBuilder text=new StringBuilder();double dx=0,dy=0,sx=0,sy=0;var next=new HashMap<Integer,Контроллер>();for(var c:pads.values())if(c.connected)next.put(c.id,new Контроллер(c.id,true,c.held,new BitSet(),new BitSet(),c.axes));var events=pending.toArray(СобытиеВвода[]::new);pending.clear();for(var e:events){var t=e.type;int i=e.code; if(t==ТипСобытияВвода.КЛАВИША_НАЖАТА||t==ТипСобытияВвода.КЛАВИША_ОТПУЩЕНА)change(keys,kp,kr,i,t==ТипСобытияВвода.КЛАВИША_НАЖАТА);else if(t==ТипСобытияВвода.МЫШЬ_НАЖАТА||t==ТипСобытияВвода.МЫШЬ_ОТПУЩЕНА)change(buttons,mp,mr,i,t==ТипСобытияВвода.МЫШЬ_НАЖАТА);else if(t==ТипСобытияВвода.ТЕКСТ)text.append(e.text);else if(t==ТипСобытияВвода.МЫШЬ_ПЕРЕМЕЩЕНА){if(known){dx+=e.x-x;dy+=e.y-y;}x=e.x;y=e.y;known=true;}else if(t==ТипСобытияВвода.ПРОКРУТКА){sx+=e.x;sy+=e.y;}else if(t==ТипСобытияВвода.ФОКУС_ПОТЕРЯН){kr.or(keys);keys.clear();mr.or(buttons);buttons.clear();known=false;for(var c:next.values()){c.released.or(c.held);c.held.clear();Arrays.fill(c.axes,0);}}else{var c=next.get(e.device);if(t==ТипСобытияВвода.КОНТРОЛЛЕР_ПОДКЛЮЧЁН){if(c==null||!c.connected)next.put(e.device,new Контроллер(e.device,true,new BitSet(),c==null?new BitSet():c.pressed,c==null?new BitSet():c.released,new double[256]));}else if(c!=null&&c.connected){if(t==ТипСобытияВвода.КОНТРОЛЛЕР_ОТКЛЮЧЁН){c.released.or(c.held);c.held.clear();Arrays.fill(c.axes,0);next.put(e.device,new Контроллер(c.id,false,c.held,c.pressed,c.released,c.axes));}else if(t==ТипСобытияВвода.ОСЬ_КОНТРОЛЛЕРА)c.axes[i]=e.x;else change(c.held,c.pressed,c.released,i,t==ТипСобытияВвода.КНОПКА_КОНТРОЛЛЕРА_НАЖАТА);}}}pads=next;return new КадрВвода(new Клавиатура(keys,kp,kr,text.toString()),new Мышь(buttons,mp,mr,x,y,dx,dy,sx,sy),next,events,++frame,ik,ib,ic);}
    
}
