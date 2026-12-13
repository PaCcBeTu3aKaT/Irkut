package иркут.анимация.скелетная;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация.скелетная")
public final class ОбратнаяКинематика {
    private ОбратнаяКинематика(){}
    public static double навести(Скелет скелет,String первая,String последняя,double x,double y,int итерации,double точность,ОграничениеСустава... ограничения){return навести(скелет,первая,последняя,x,y,итерации,точность,List.of(ограничения));}
    public static double навести(Скелет скелет,String первая,String последняя,double x,double y,int итерации,double точность,List<ОграничениеСустава> ограничения){
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(точность)||точность<=0||итерации<1||итерации>512)throw new IllegalArgumentException("Цель, точность или итерации");
        var chain=new ArrayList<String>();String n=последняя;while(true){var bone=скелет.кость(n);chain.add(n);if(n.equals(первая))break;if(!bone.есть_родитель()||chain.size()>=256)throw new IllegalArgumentException("Некорректная цепочка");n=bone.родитель();}
        var limits=new HashMap<String,ОграничениеСустава>();for(var limit:List.copyOf(ограничения))if(!chain.contains(limit.кость())||limits.putIfAbsent(limit.кость(),limit)!=null)throw new IllegalArgumentException("Повторное или внешнее ограничение");
        var backup=new LinkedHashMap<String,ПозаКости>();for(String name:chain)backup.put(name,скелет.поза_кости(name));
        // CCD in each joint's parent space; nonuniform/reflected transforms above joints are not supported.
        for(String name:chain){var bone=скелет.кость(name);while(bone.есть_родитель()){bone=скелет.кость(bone.родитель());var p=скелет.поза_кости(bone.имя());double sx=bone.горизонтальный_масштаб()*p.горизонтальный_масштаб(),sy=bone.вертикальный_масштаб()*p.вертикальный_масштаб();if(!(sx>0&&sy>0&&Double.isFinite(sx)&&Double.isFinite(sy)&&Math.abs(sx-sy)<=1e-10*Math.max(sx,sy)))throw new IllegalArgumentException("CCD требует положительного равномерного масштаба предков");}}
        try{
            for(String name:chain){var l=limits.get(name);if(l!=null)поворот(скелет,name,l.ограничить(скелет.поза_кости(name).угол_градусы()));}
            double error=ошибка(скелет,последняя,x,y);
            for(int i=0;i<итерации&&error>точность;i++){
                for(String name:chain){var a=скелет.координаты_начала(name);var e=скелет.координаты_конца(последняя);double ax=e[0]-a[0],ay=e[1]-a[1],bx=x-a[0],by=y-a[1];if(Math.hypot(ax,ay)<1e-12||Math.hypot(bx,by)<1e-12)continue;
                    double angle=скелет.поза_кости(name).угол_градусы()+ПозаКости.кратчайшая_разница_углов(Math.toDegrees(Math.atan2(ay,ax)),Math.toDegrees(Math.atan2(by,bx)));var l=limits.get(name);if(l!=null)angle=l.ограничить(angle);поворот(скелет,name,angle);
                }
                error=ошибка(скелет,последняя,x,y);
            }return error;
        }catch(RuntimeException e){скелет.применить_позы(backup);throw e;}
    }
    private static void поворот(Скелет s,String n,double a){var p=s.поза_кости(n);s.установить_позу(n,ПозаКости.создать(p.горизонтальное_смещение(),p.вертикальное_смещение(),a,p.горизонтальный_масштаб(),p.вертикальный_масштаб()));}
    private static double ошибка(Скелет s,String n,double x,double y){var p=s.координаты_конца(n);double d=Math.hypot(p[0]-x,p[1]-y);if(!Double.isFinite(d))throw new ArithmeticException("Неконечная ошибка IK");return d;}
}
