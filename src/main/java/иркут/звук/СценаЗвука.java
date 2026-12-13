package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class СценаЗвука {
    private final double c;
    public СценаЗвука(){this(343);}
    public СценаЗвука(double c){ЗвуковыеЭффекты.finite(c,1,10000);this.c=c;}
    public double доплер(СлушательЗвука l,ИсточникПространственногоЗвука s){ТочкаЗвука d=l.p.разность(s.p);if(d.длина()==0)return 1;if(l.v.длина()>=.9*c||s.v.длина()>=.9*c)throw new IllegalArgumentException("Околозвуковой режим не поддерживается");ТочкаЗвука n=d.нормировать();return (c-l.v.скалярное(n))/(c-s.v.скалярное(n));}
    public double расстояние(СлушательЗвука l,ИсточникПространственногоЗвука s){return l.p.разность(s.p).длина();}
    public double азимут(СлушательЗвука l,ИсточникПространственногоЗвука s){ТочкаЗвука d=s.p.разность(l.p);return Math.toDegrees(Math.atan2(d.скалярное(l.left),d.скалярное(l.forward)));}
    public double возвышение(СлушательЗвука l,ИсточникПространственногоЗвука s){ТочкаЗвука d=s.p.разность(l.p);return Math.toDegrees(Math.atan2(d.скалярное(l.up),Math.hypot(d.скалярное(l.forward),d.скалярное(l.left))));}
    public double громкость(СлушательЗвука l,ИсточникПространственногоЗвука s,double reference,double rolloff){return s.gain*ПространственныйЗвук.ослабление(расстояние(l,s),reference,rolloff);}
}
