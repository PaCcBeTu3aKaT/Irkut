package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ШинаЗвука {
    final Микшер owner;final double[] sum=new double[16384];final float[] block=new float[16384];volatile double gain=1;volatile ОбработчикЗвука[] effects=new ОбработчикЗвука[0];
    ШинаЗвука(Микшер owner){this.owner=owner;}
    public void громкость(double value){ЗвуковыеЭффекты.finite(value,0,16);gain=value;}
    public void обработчики(ОбработчикЗвука... list){обработчики(java.util.List.of(list));}
    public void обработчики(java.util.List<ОбработчикЗвука> list){if(list.size()>64)throw new IllegalArgumentException("До 64 обработчиков");var e=list.toArray(ОбработчикЗвука[]::new);for(var x:e)java.util.Objects.requireNonNull(x);effects=e;}
    void finish(double[] master,int count,int c){int n=count*c;double g=gain;var e=effects;if(e.length==0){for(int i=0;i<n;i++)master[i]+=sum[i]*g;}else{for(int i=0;i<n;i++)block[i]=(float)(sum[i]*g);for(var x:e)x.обработать(block,0,count);for(int i=0;i<n;i++)master[i]+=block[i];}}
}
