package иркут.математика;
import java.util.*;
public final class Тензор {
    private final int[] shape;private final double[] data;
    public Тензор(int[] форма,double[] значения){shape=форма.clone();if(shape.length==0)throw new IllegalArgumentException("Ранг должен быть положительным");int n=1;for(int k:shape){if(k<=0)throw new IllegalArgumentException("Размерность");n=Math.multiplyExact(n,k);}if(n!=значения.length)throw new IllegalArgumentException("Количество элементов");data=значения.clone();}
    public int[] форма(){return shape.clone();}
    public double[] данные(){return data.clone();}
    public double получить(int[] индекс){if(индекс.length!=shape.length)throw new IllegalArgumentException("Ранг индекса");int p=0;for(int i=0;i<shape.length;i++){Objects.checkIndex(индекс[i],shape[i]);p=p*shape[i]+индекс[i];}return data[p];}
    private void check(Тензор b){if(!Arrays.equals(shape,b.shape))throw new IllegalArgumentException("Формы различаются");}
    public Тензор сложить(Тензор b){check(b);double[] v=data.clone();for(int i=0;i<v.length;i++)v[i]+=b.data[i];return new Тензор(shape,v);}
    public Тензор умножить(double k){double[] v=data.clone();for(int i=0;i<v.length;i++)v[i]*=k;return new Тензор(shape,v);}
    public Тензор адамар(Тензор b){check(b);double[] v=data.clone();for(int i=0;i<v.length;i++)v[i]*=b.data[i];return new Тензор(shape,v);}

    public int[] shape(){return форма();}
    public double[] data(){return данные();}
    public double get(int[] индекс){return получить(индекс);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Тензор add(иркут.математика.Тензор b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Тензор mul(double k){return умножить(k);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Тензор hadamard(иркут.математика.Тензор b){return адамар(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Тензор свёртка(Тензор b,int ось,int осьБ){
        Objects.checkIndex(ось,shape.length);Objects.checkIndex(осьБ,b.shape.length);
        int k=shape[ось];if(k!=b.shape[осьБ])throw new IllegalArgumentException("Несовместимые оси");
        int na=data.length/k,nb=b.data.length/k;long total=(long)na*nb;if(total>10_000_000)throw new IllegalArgumentException("Слишком большой результат свёртки");
        int[] out=new int[Math.max(1,shape.length+b.shape.length-2)];int t=0;for(int i=0;i<shape.length;i++)if(i!=ось)out[t++]=shape[i];for(int i=0;i<b.shape.length;i++)if(i!=осьБ)out[t++]=b.shape[i];if(t==0)out[0]=1;
        int sa=1,sb=1;for(int i=ось+1;i<shape.length;i++)sa*=shape[i];for(int i=осьБ+1;i<b.shape.length;i++)sb*=b.shape[i];
        double[] r=new double[(int)total];for(int i=0;i<na;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();int pa=i/sa*k*sa+i%sa;for(int j=0;j<nb;j++){int pb=j/sb*k*sb+j%sb;double sum=0;for(int q=0;q<k;q++)sum=Math.fma(data[pa+q*sa],b.data[pb+q*sb],sum);r[i*nb+j]=sum;}}
        return new Тензор(out,r);
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Тензор contract(Тензор b,int axis,int otherAxis){return свёртка(b,axis,otherAxis);}
}
