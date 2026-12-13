package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ЦветоваяДорожка {
    private final double[] times;private final Цвет[] values;private final String[] easing;private final boolean linearLight;
    public ЦветоваяДорожка(boolean linearLight){this(new double[0],new Цвет[0],new String[0],linearLight);}
    private ЦветоваяДорожка(double[] t,Цвет[] v,String[] e,boolean linear){times=t;values=v;easing=e;linearLight=linear;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЦветоваяДорожка создать(boolean linearLight){return new ЦветоваяДорожка(linearLight);} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ЦветоваяДорожка с_кадром(double time,Цвет color,String mode){time=Плавность.time(time);Objects.requireNonNull(color);mode=Плавность.mode(mode);int pos=Arrays.binarySearch(times,time);if(pos>=0){Цвет[] v=values.clone();String[] e=easing.clone();v[pos]=color;e[pos]=mode;return new ЦветоваяДорожка(times,v,e,linearLight);}pos=-pos-1;int n=times.length;double[] t=Arrays.copyOf(times,n+1);Цвет[] v=Arrays.copyOf(values,n+1);String[] e=Arrays.copyOf(easing,n+1);System.arraycopy(times,pos,t,pos+1,n-pos);System.arraycopy(values,pos,v,pos+1,n-pos);System.arraycopy(easing,pos,e,pos+1,n-pos);t[pos]=time;v[pos]=color;e[pos]=mode;return new ЦветоваяДорожка(t,v,e,linearLight);}
    
    public int количество(){return times.length;} 
    public double длительность(){return times.length==0?0:times[times.length-1];} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет значение(double time){time=Плавность.time(time);if(times.length==0)throw new IllegalStateException("Пустая дорожка");int i=Arrays.binarySearch(times,time);if(i>=0)return values[i];i=-i-1;if(i==0)return values[0];if(i==times.length)return values[i-1];double t=Плавность.применить(easing[i-1],(time-times[i-1])/(times[i]-times[i-1]));return Интерполяция.цвет(values[i-1],values[i],Math.max(0,Math.min(1,t)),linearLight);}
    


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ЦветоваяДорожка с_кадром(double time,Цвет color,ВидПлавности вид){return с_кадром(time,color,вид.имя());}
}
