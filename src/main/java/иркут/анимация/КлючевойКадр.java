package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class КлючевойКадр {
    private final double time,value;private final String easing;
    public КлючевойКадр(double time,double value){this(time,value,"линейная");}
    public КлючевойКадр(double time,double value,String easing){this.time=Плавность.time(time);this.value=Плавность.finite(value);this.easing=Плавность.mode(easing);}
    public double время(){return time;} 
    public double значение(){return value;} 
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String плавность(){return Плавность.русское_имя(easing);} 


    public КлючевойКадр(double time,double value,ВидПлавности вид){this(time,value,вид.имя());}
}
