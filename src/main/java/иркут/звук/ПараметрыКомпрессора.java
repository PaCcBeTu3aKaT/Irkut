package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПараметрыКомпрессора {
    final double threshold,ratio,attack,release,knee,makeup;final boolean rms;
    public ПараметрыКомпрессора(double threshold,double ratio,double attackMs,double releaseMs,double knee,double makeup,boolean rms){ЗвуковыеЭффекты.finite(threshold,-120,0);ЗвуковыеЭффекты.finite(ratio,1,100);ЗвуковыеЭффекты.finite(attackMs,0,10000);ЗвуковыеЭффекты.finite(releaseMs,0,10000);ЗвуковыеЭффекты.finite(knee,0,60);ЗвуковыеЭффекты.finite(makeup,-60,60);this.threshold=threshold;this.ratio=ratio;attack=attackMs;release=releaseMs;this.knee=knee;this.makeup=makeup;this.rms=rms;}
    public double усиление_дб(double level){if(!Double.isFinite(level))throw new IllegalArgumentException();double d=level-threshold,s=1/ratio-1;if(knee==0)return makeup+s*Math.max(0,d);if(d<=-knee/2)return makeup;if(d>=knee/2)return makeup+s*d;return makeup+s*(d+knee/2)*(d+knee/2)/(2*knee);}
}
