package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПолосаЭквалайзера {
    final ВидФильтраЗвука type;final double frequency,q,gain;
    public ПолосаЭквалайзера(ВидФильтраЗвука type,double frequency,double q,double gainDb){this.type=java.util.Objects.requireNonNull(type);ЗвуковыеЭффекты.finite(frequency,1,96000);ЗвуковыеЭффекты.finite(q,.05,30);ЗвуковыеЭффекты.finite(gainDb,-36,36);this.frequency=frequency;this.q=q;gain=gainDb;}
    double[] coefficients(int rate){if(frequency>=rate/2.0)throw new IllegalArgumentException("Частота Найквиста");double w=2*Math.PI*frequency/rate,cs=Math.cos(w),sn=Math.sin(w),alpha=sn/(2*q),A=Math.pow(10,gain/40),b0,b1,b2,a0,a1,a2;switch(type){case НИЗКИЕ->{b0=(1-cs)/2;b1=1-cs;b2=b0;a0=1+alpha;a1=-2*cs;a2=1-alpha;}case ВЫСОКИЕ->{b0=(1+cs)/2;b1=-(1+cs);b2=b0;a0=1+alpha;a1=-2*cs;a2=1-alpha;}case ПОЛОСОВОЙ->{b0=alpha;b1=0;b2=-alpha;a0=1+alpha;a1=-2*cs;a2=1-alpha;}case РЕЖЕКТОРНЫЙ->{b0=1;b1=-2*cs;b2=1;a0=1+alpha;a1=-2*cs;a2=1-alpha;}case ПИКОВЫЙ->{b0=1+alpha*A;b1=-2*cs;b2=1-alpha*A;a0=1+alpha/A;a1=-2*cs;a2=1-alpha/A;}case НИЗКАЯ_ПОЛКА->{double t=2*Math.sqrt(A)*alpha;b0=A*((A+1)-(A-1)*cs+t);b1=2*A*((A-1)-(A+1)*cs);b2=A*((A+1)-(A-1)*cs-t);a0=(A+1)+(A-1)*cs+t;a1=-2*((A-1)+(A+1)*cs);a2=(A+1)+(A-1)*cs-t;}default->{double t=2*Math.sqrt(A)*alpha;b0=A*((A+1)+(A-1)*cs+t);b1=-2*A*((A-1)+(A+1)*cs);b2=A*((A+1)+(A-1)*cs-t);a0=(A+1)-(A-1)*cs+t;a1=2*((A-1)-(A+1)*cs);a2=(A+1)-(A-1)*cs-t;}}double[] z={b0/a0,b1/a0,b2/a0,a1/a0,a2/a0};if(Math.abs(z[4])>=1||1+z[3]+z[4]<=0||1-z[3]+z[4]<=0)throw new IllegalArgumentException("Неустойчивый фильтр");return z;}
}
