package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class Мышь {
    final BitSet held,pressed,released;final double x,y,dx,dy,sx,sy;
    Мышь(BitSet h,BitSet p,BitSet r,double x,double y,double dx,double dy,double sx,double sy){held=(BitSet)h.clone();pressed=(BitSet)p.clone();released=(BitSet)r.clone();this.x=x;this.y=y;this.dx=dx;this.dy=dy;this.sx=sx;this.sy=sy;}
    public boolean удерживается(КнопкаМыши b){return held.get(b.ordinal());} 
    public boolean нажата(КнопкаМыши b){return pressed.get(b.ordinal());} 
    public boolean отпущена(КнопкаМыши b){return released.get(b.ordinal());} 
    public double х(){return x;} public double у(){return y;}  
    public double смещение_х(){return dx;} public double смещение_у(){return dy;}  
    public double прокрутка_х(){return sx;} public double прокрутка_у(){return sy;}  
}
