package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ПроигрывательАнимации {
    private final double duration;private final String mode;private double phase,speed=1;private boolean playing;
    public ПроигрывательАнимации(double duration,String mode){if(!(duration>0&&Double.isFinite(duration)))throw new IllegalArgumentException("Положительная длительность");this.duration=duration;this.mode=switch(Objects.requireNonNull(mode).strip().toLowerCase(Locale.ROOT)){case "один_раз"->"один_раз";case "цикл"->"цикл";case "туда_обратно"->"туда_обратно";default->throw new IllegalArgumentException("Режим проигрывания");};if(this.mode.equals("туда_обратно")&&!Double.isFinite(2*duration))throw new IllegalArgumentException("Период вне диапазона");}
    public ПроигрывательАнимации(ВременнаяШкала timeline,String mode){this(timeline.длительность(),mode);}
    public double длительность(){return duration;} 
    public double время(){return mode.equals("туда_обратно")&&phase>duration?2*duration-phase:phase;} 
    public boolean играет(){return playing;} 
    public double скорость(){return speed;} 
    public void скорость(double speed){this.speed=Плавность.finite(speed);} 
    public void запустить(){playing=true;} 
    public void пауза(){playing=false;} 
    public void остановить(){playing=false;phase=0;} 
    public void перемотать(double time){time=Плавность.time(time);if(time>duration)throw new IllegalArgumentException("Время вне шкалы");phase=time;}
    
    private static double mod(double a,double b){double r=a%b;if(r<0)r+=b;return r==b?0:r;}
    public double обновить(double delta){Плавность.time(delta);if(!playing||delta==0||speed==0)return время();double step=delta*speed;if(!Double.isFinite(step))throw new ArithmeticException("Диапазон шага");if(step==0)return время();if(mode.equals("один_раз")){if(step>=duration-phase){phase=duration;playing=false;}else if(step<=-phase){phase=0;playing=false;}else phase+=step;}else{double period=mode.equals("цикл")?duration:2*duration;double a=mod(phase,period),b=mod(step,period);phase=a>=period-b?a-(period-b):a+b;if(phase>=period)phase=0;}return время();}
    


    public ПроигрывательАнимации(double duration,РежимАнимации mode){this(duration,mode.имя());}
    public ПроигрывательАнимации(ВременнаяШкала timeline,РежимАнимации mode){this(timeline,mode.имя());}
}
