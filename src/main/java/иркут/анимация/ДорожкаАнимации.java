package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ДорожкаАнимации {
    private final double[] times,values;private final String[] easing;
    public ДорожкаАнимации(){times=new double[0];values=new double[0];easing=new String[0];}
    private ДорожкаАнимации(double[] t,double[] v,String[] e){times=t;values=v;easing=e;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ДорожкаАнимации создать(){return new ДорожкаАнимации();} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ДорожкаАнимации с_кадром(double time,double value,String mode){return с_кадром(new КлючевойКадр(time,value,mode));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ДорожкаАнимации с_кадром(double time,double value){return с_кадром(time,value,"линейная");}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ДорожкаАнимации с_кадром(КлючевойКадр key){double time=key.время();int pos=Arrays.binarySearch(times,time);if(pos>=0){double[] v=values.clone();String[] e=easing.clone();v[pos]=key.значение();e[pos]=key.плавность();return new ДорожкаАнимации(times,v,e);}pos=-pos-1;int n=times.length;double[] t=Arrays.copyOf(times,n+1),v=Arrays.copyOf(values,n+1);String[] e=Arrays.copyOf(easing,n+1);System.arraycopy(times,pos,t,pos+1,n-pos);System.arraycopy(values,pos,v,pos+1,n-pos);System.arraycopy(easing,pos,e,pos+1,n-pos);t[pos]=time;v[pos]=key.значение();e[pos]=key.плавность();return new ДорожкаАнимации(t,v,e);}
    
    public int количество(){return times.length;} 
    public double длительность(){return times.length==0?0:times[times.length-1];} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КлючевойКадр кадр(int index){Objects.checkIndex(index,times.length);return new КлючевойКадр(times[index],values[index],easing[index]);} 
    public double значение(double time){time=Плавность.time(time);if(times.length==0)throw new IllegalStateException("Пустая дорожка");int i=Arrays.binarySearch(times,time);if(i>=0)return values[i];i=-i-1;if(i==0)return values[0];if(i==times.length)return values[i-1];double t=(time-times[i-1])/(times[i]-times[i-1]);return Интерполяция.с_плавностью(values[i-1],values[i],t,easing[i-1]);}
    


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ДорожкаАнимации с_кадром(double time,double value,ВидПлавности вид){return с_кадром(time,value,вид.имя());}
}
