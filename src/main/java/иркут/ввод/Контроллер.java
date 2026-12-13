package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class Контроллер {
    final int id; final boolean connected;final BitSet held,pressed,released;final double[] axes;
    Контроллер(int id,boolean connected,BitSet h,BitSet p,BitSet r,double[] axes){this.id=id;this.connected=connected;held=(BitSet)h.clone();pressed=(BitSet)p.clone();released=(BitSet)r.clone();this.axes=axes.clone();}
    public int номер(){return id;}  public boolean подключён(){return connected;} 
    static int index(int i){if(i<0||i>=256)throw new IllegalArgumentException("Номер кнопки или оси 0–255");return i;}
    public boolean удерживается(int b){return held.get(index(b));} 
    public boolean нажата(int b){return pressed.get(index(b));} 
    public boolean отпущена(int b){return released.get(index(b));} 
    public double ось(int i){return axes[index(i)];} 
    public double ось(int i,double deadzone){if(!(deadzone>=0&&deadzone<1))throw new IllegalArgumentException("Мёртвая зона");double x=ось(i);return Math.abs(x)<=deadzone?0:Math.copySign((Math.abs(x)-deadzone)/(1-deadzone),x);}
    
}
