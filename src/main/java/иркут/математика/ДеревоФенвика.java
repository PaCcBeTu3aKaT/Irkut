package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ДеревоФенвика {
    private final double[] tree;
    public ДеревоФенвика(Вектор values){tree=new double[Math.addExact(values.size(),1)];for(int i=0;i<values.size();i++)add(i,values.get(i));}
    public int размер(){return size();}
    public int size(){return tree.length-1;}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public void добавить(int index, double delta) { require(index>=0&&index<size());finite(delta);for(int k=index+1;k<tree.length;k+=k&-k)tree[k]+=delta; }
    public void add(int index, double delta) { добавить(index, delta); }
    public double префикс(int end) { require(end>=0&&end<=size());double s=0;for(int k=end;k>0;k-=k&-k)s+=tree[k];return s; }
    public double prefix(int end) { return префикс(end); }
    public double сумма(int begin, int end) { require(begin<=end);return prefix(end)-prefix(begin); }
    public double range(int begin, int end) { return сумма(begin, end); }
}
