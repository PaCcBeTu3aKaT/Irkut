package иркут.цвета;

import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class Градиент {
    private final double[] positions;
    private final Цвет[] colors;
    private final boolean linear;
    private Градиент(double[] p,Цвет[] c,boolean linear){if(p.length!=c.length||p.length<2||p[0]!=0||p[p.length-1]!=1)throw new IllegalArgumentException("Градиент требует не менее двух точек и края 0,1");positions=p.clone();colors=c.clone();this.linear=linear;for(int i=0;i<p.length;i++){Objects.requireNonNull(colors[i]);Цвет.unit(positions[i]);if(i>0&&positions[i]<=positions[i-1])throw new IllegalArgumentException("Позиции должны строго возрастать");}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Градиент между(Цвет a,Цвет b){return new Градиент(new double[]{0,1},new Цвет[]{a,b},true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Градиент из_цветов(List<Цвет> colors){Цвет[] c=colors.toArray(Цвет[]::new);if(c.length<2)throw new IllegalArgumentException("Требуются два цвета");double[] p=new double[c.length];for(int i=0;i<c.length;i++)p[i]=(double)i/(c.length-1);return new Градиент(p,c,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Градиент из_точек(List<Double> positions,List<Цвет> colors){double[] p=new double[positions.size()];for(int i=0;i<p.length;i++)p[i]=positions.get(i);return new Градиент(p,colors.toArray(Цвет[]::new),true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Градиент в_srgb(){return new Градиент(positions,colors,false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет цвет(double t){Цвет.unit(t);if(t==0)return colors[0];int i=Arrays.binarySearch(positions,t);if(i>=0)return colors[i];i=-i-1;double w=(t-positions[i-1])/(positions[i]-positions[i-1]);return linear?colors[i-1].смешать_линейно(colors[i],w):colors[i-1].смешать(colors[i],w);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public List<Цвет> палитра(int count){if(count<2)throw new IllegalArgumentException("Требуется не менее двух отсчётов");Цвет[] result=new Цвет[count];for(int i=0;i<count;i++)result[i]=цвет((double)i/(count-1));return List.of(result);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Градиент с_точкой(double t,Цвет c){Цвет.unit(t);Objects.requireNonNull(c);if(t==0)t=0;int index=Arrays.binarySearch(positions,t);if(index>=0){Цвет[] next=colors.clone();next[index]=c;return new Градиент(positions,next,linear);}index=-index-1;double[] p=new double[positions.length+1];Цвет[] v=new Цвет[colors.length+1];System.arraycopy(positions,0,p,0,index);System.arraycopy(colors,0,v,0,index);p[index]=t;v[index]=c;System.arraycopy(positions,index,p,index+1,positions.length-index);System.arraycopy(colors,index,v,index+1,colors.length-index);return new Градиент(p,v,linear);}
    public int количество_точек(){return positions.length;}
}
