package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПрепятствиеЗвука {
    private final ТочкаЗвука min,max;private final double gain,cutoff;
    public ПрепятствиеЗвука(ТочкаЗвука min,ТочкаЗвука max,double gain,double cutoff){if(min.x>max.x||min.y>max.y||min.z>max.z)throw new IllegalArgumentException("AABB");ЗвуковыеЭффекты.finite(gain,0,1);ЗвуковыеЭффекты.finite(cutoff,20,96000);this.min=min;this.max=max;this.gain=gain;this.cutoff=cutoff;}
    public double ослабление(){return gain;}public double срез(){return cutoff;}
    public boolean пересекает(ТочкаЗвука a,ТочкаЗвука b){double[] v={a.x,a.y,a.z},w={b.x-a.x,b.y-a.y,b.z-a.z},lo={min.x,min.y,min.z},hi={max.x,max.y,max.z};double t0=0,t1=1;for(int i=0;i<3;i++){if(w[i]==0){if(v[i]<lo[i]||v[i]>hi[i])return false;continue;}double l=(lo[i]-v[i])/w[i],r=(hi[i]-v[i])/w[i];t0=Math.max(t0,Math.min(l,r));t1=Math.min(t1,Math.max(l,r));if(t0>t1)return false;}return true;}
}
