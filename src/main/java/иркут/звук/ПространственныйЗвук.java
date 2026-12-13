package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПространственныйЗвук {
    private ПространственныйЗвук(){}
    public static double ослабление(double distance,double reference,double rolloff){if(!Double.isFinite(distance)||distance<0||!Double.isFinite(reference)||reference<=0||!Double.isFinite(rolloff)||rolloff<0)throw new IllegalArgumentException("Расстояние");if(distance<=reference||rolloff==0)return 1;return 1/(1+rolloff*(distance/reference-1));}
    public static double панорама(double x,double y,double z){if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Координаты");double scale=Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)));if(scale==0)return 0;return (x/scale)/Math.hypot(Math.hypot(x/scale,y/scale),z/scale);}
    public static double левый(double pan){ЗвуковыеЭффекты.finite(pan,-1,1);return Math.cos((pan+1)*Math.PI/4);}
    public static double правый(double pan){ЗвуковыеЭффекты.finite(pan,-1,1);return Math.sin((pan+1)*Math.PI/4);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные расположить(Аудиоданные a,double x,double y,double z,double reference,double rolloff){double p=панорама(x,y,z),g=ослабление(Math.hypot(Math.hypot(x,y),z),reference,rolloff);a=ПреобразованияЗвука.формат(a,new ФорматЗвука(a.формат().частота(),1));float[] out=new float[Аудиоданные.length(new ФорматЗвука(a.формат().частота(),2),a.кадры())];for(int i=0;i<a.кадры();i++){out[2*i]=Аудиоданные.clip(a.raw()[i]*g*левый(p));out[2*i+1]=Аудиоданные.clip(a.raw()[i]*g*правый(p));}return Аудиоданные.own(new ФорматЗвука(a.формат().частота(),2),out);}
}
