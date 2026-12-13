package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ОкклюзияЗвука implements ОбработчикЗвука {
    private final ФорматЗвука f;private final double alpha;private final double[] state;private double gain=1,cutoff,targetGain=1,targetCutoff;
    public ОкклюзияЗвука(ФорматЗвука f,double smoothingMs){this.f=java.util.Objects.requireNonNull(f);ЗвуковыеЭффекты.finite(smoothingMs,0,10000);alpha=smoothingMs==0?0:Math.exp(-1000/(f.частота()*smoothingMs));state=new double[f.каналы()];cutoff=targetCutoff=f.частота()/2.0;}
    public void препятствия(ТочкаЗвука a,ТочкаЗвука b,ПрепятствиеЗвука... list){препятствия(a,b,java.util.List.of(list));}
    public void препятствия(ТочкаЗвука a,ТочкаЗвука b,java.util.List<ПрепятствиеЗвука> list){double g=1,k=f.частота()/2.0;for(ПрепятствиеЗвука p:list)if(p.пересекает(a,b)){g*=p.ослабление();k=Math.min(k,p.срез());}targetGain=g;targetCutoff=k;}
    public void обработать(float[] a,int off,int frames){int c=f.каналы();if(off<0||frames<0||((long)off+frames)*c>a.length)throw new IndexOutOfBoundsException();for(int i=off;i<off+frames;i++){gain=alpha*gain+(1-alpha)*targetGain;cutoff=alpha*cutoff+(1-alpha)*targetCutoff;double k=cutoff>=f.частота()*.499?0:Math.exp(-2*Math.PI*cutoff/f.частота());for(int j=0;j<c;j++){double x=a[i*c+j];if(!Double.isFinite(x))throw new IllegalArgumentException("PCM");state[j]=k*state[j]+(1-k)*x;a[i*c+j]=(float)(gain*state[j]);}}}
}
