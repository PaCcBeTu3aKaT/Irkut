package иркут.ввод;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.ввод")
public final class КадрВвода {
    final Клавиатура keyboard; final Мышь mouse; final Map<Integer,Контроллер> controllers; final СобытиеВвода[] events; final long number; final BitSet initialKeys,initialButtons; final Map<Integer,Контроллер> initialControllers;
    КадрВвода(Клавиатура k,Мышь m,Map<Integer,Контроллер> c,СобытиеВвода[] e,long n,BitSet ik,BitSet ib,Map<Integer,Контроллер> ic){keyboard=k;mouse=m;controllers=Map.copyOf(c);events=e.clone();number=n;initialKeys=(BitSet)ik.clone();initialButtons=(BitSet)ib.clone();initialControllers=Map.copyOf(ic);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Клавиатура клавиатура(){return keyboard;} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Мышь мышь(){return mouse;} 
    public long номер(){return number;} 
    public int количество_событий(){return events.length;} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СобытиеВвода событие(int index){return events[Objects.checkIndex(index,events.length)];} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public int[] контроллеры(){return controllers.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Контроллер контроллер(int id){if(id<0)throw new IllegalArgumentException();Контроллер c=controllers.get(id);return c==null?new Контроллер(id,false,new BitSet(),new BitSet(),new BitSet(),new double[256]):c;} 
}
