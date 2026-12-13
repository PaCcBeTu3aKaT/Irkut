package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class КольцевойБуферЗвука {
    private final float[] data;private final int c,capacity;private int head,size;
    public КольцевойБуферЗвука(ФорматЗвука f,int frames){c=f.каналы();if(frames<1||(long)frames*c>2097152)throw new IllegalArgumentException("Ёмкость PCM до 8 МиБ");capacity=frames;data=new float[frames*c];}
    public synchronized int доступно(){return size;}
    public int ёмкость(){return capacity;}
    public synchronized int свободно(){return capacity-size;}
    public synchronized void очистить(){head=size=0;}
    private void check(float[] a,int off,int n){if(off<0||n<0||((long)off+n)*c>a.length)throw new IndexOutOfBoundsException();}
    public synchronized int записать(float[] a,int off,int frames){check(a,off,frames);int n=Math.min(frames,capacity-size),tail=(head+size)%capacity,k=Math.min(n,capacity-tail);System.arraycopy(a,off*c,data,tail*c,k*c);System.arraycopy(a,(off+k)*c,data,0,(n-k)*c);size+=n;return n;}
    public synchronized int читать(float[] a,int off,int frames){check(a,off,frames);int n=Math.min(frames,size),k=Math.min(n,capacity-head);System.arraycopy(data,head*c,a,off*c,k*c);System.arraycopy(data,0,a,(off+k)*c,(n-k)*c);head=(head+n)%capacity;size-=n;return n;}
}
