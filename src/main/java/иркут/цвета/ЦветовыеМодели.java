package иркут.цвета;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class ЦветовыеМодели {
    private ЦветовыеМодели(){}
    private static double labF(double x){double d=6.0/29;return x>d*d*d?Math.cbrt(x):x/(3*d*d)+4.0/29;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static double[] в_xyz(Цвет c){double r=Цвет.decode(c.красный()/255d),g=Цвет.decode(c.зелёный()/255d),b=Цвет.decode(c.синий()/255d);return new double[]{.4124564*r+.3575761*g+.1804375*b,.2126729*r+.7151522*g+.0721750*b,.0193339*r+.1191920*g+.9503041*b};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static double[] в_lab(Цвет c){double[] a=в_xyz(c);double x=labF(a[0]/.95047),y=labF(a[1]),z=labF(a[2]/1.08883);return new double[]{Math.max(0,Math.min(100,116*y-16)),500*(x-y),200*(y-z)};}
    private static double labInv(double x){double d=6.0/29;return x>d?x*x*x:3*d*d*(x-4.0/29);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_lab(double l,double a,double b,int alpha){if(!(l>=0&&l<=100&&Double.isFinite(a)&&Double.isFinite(b)))throw new IllegalArgumentException("Lab");double y=(l+16)/116,x=.95047*labInv(y+a/500),z=1.08883*labInv(y-b/200);y=labInv(y);double r=3.2404542*x-1.5371385*y-.4985314*z,g=-.9692660*x+1.8760108*y+.0415560*z,bl=.0556434*x-.2040259*y+1.0572252*z;if(!Double.isFinite(r)||!Double.isFinite(g)||!Double.isFinite(bl))throw new IllegalArgumentException("Lab вне численного диапазона");return Цвет.из_rgba(Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(r)))),Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(g)))),Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(bl)))),alpha);}
    public static double различие_E76(Цвет a,Цвет b){double[] x=в_lab(a),y=в_lab(b);return Math.hypot(Math.hypot(x[0]-y[0],x[1]-y[1]),x[2]-y[2]);}
    /** Воспринимаемое цветовое различие по стандарту CIEDE2000 (kL = kC = kH = 1). */
    public static double цветовое_различие_2000(Цвет a,Цвет b){Objects.requireNonNull(a);Objects.requireNonNull(b);return ciede2000Lab(в_lab(a),в_lab(b));}
    /** Воспринимаемое цветовое различие CIEDE2000 для готовых координат CIE Lab. */
    public static double различие_лаб_2000(double[] lab1,double[] lab2){if(lab1==null||lab2==null||lab1.length<3||lab2.length<3)throw new IllegalArgumentException("Ожидаются три компоненты Lab");return ciede2000Lab(lab1,lab2);}
    private static double ciede2000Lab(double[] lab1,double[] lab2){double l1=lab1[0],a1=lab1[1],b1=lab1[2],l2=lab2[0],a2=lab2[1],b2=lab2[2];double c1=Math.hypot(a1,b1),c2=Math.hypot(a2,b2),cBar=0.5*(c1+c2),cBar7=Math.pow(cBar,7),p25=6103515625.0;double g=0.5*(1.0-Math.sqrt(cBar7/(cBar7+p25))),ap1=(1.0+g)*a1,ap2=(1.0+g)*a2,cp1=Math.hypot(ap1,b1),cp2=Math.hypot(ap2,b2);double hp1=hueDeg(b1,ap1,cp1),hp2=hueDeg(b2,ap2,cp2),dLp=l2-l1,dCp=cp2-cp1;double dhp=0.0;if(cp1*cp2!=0.0){double d=hp2-hp1;dhp=Math.abs(d)<=180.0?d:(d>180.0?d-360.0:d+360.0);}double dHp=2.0*Math.sqrt(cp1*cp2)*Math.sin(Math.toRadians(0.5*dhp));double lBarP=0.5*(l1+l2),cBarP=0.5*(cp1+cp2),hBarP;if(cp1*cp2==0.0)hBarP=hp1+hp2;else if(Math.abs(hp1-hp2)<=180.0)hBarP=0.5*(hp1+hp2);else hBarP=(hp1+hp2<360.0)?0.5*(hp1+hp2+360.0):0.5*(hp1+hp2-360.0);double t=1.0-0.17*Math.cos(Math.toRadians(hBarP-30.0))+0.24*Math.cos(Math.toRadians(2.0*hBarP))+0.32*Math.cos(Math.toRadians(3.0*hBarP+6.0))-0.20*Math.cos(Math.toRadians(4.0*hBarP-63.0));double dTheta=30.0*Math.exp(-Math.pow((hBarP-275.0)/25.0,2));double cBarP7=Math.pow(cBarP,7),rC=2.0*Math.sqrt(cBarP7/(cBarP7+p25));double l50=lBarP-50.0,l50Sq=l50*l50,sL=1.0+(0.015*l50Sq)/Math.sqrt(20.0+l50Sq),sC=1.0+0.045*cBarP,sH=1.0+0.015*cBarP*t;double rT=-Math.sin(Math.toRadians(2.0*dTheta))*rC;double termL=dLp/sL,termC=dCp/sC,termH=dHp/sH;return Math.sqrt(Math.max(0.0,termL*termL+termC*termC+termH*termH+rT*termC*termH));}
    private static double hueDeg(double b,double ap,double cp){if(cp==0.0)return 0.0;double deg=Math.toDegrees(Math.atan2(b,ap));return deg<0.0?deg+360.0:deg;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static double[] в_оклаб(Цвет c){Objects.requireNonNull(c);double r=Цвет.decode(c.красный()/255d),g=Цвет.decode(c.зелёный()/255d),b=Цвет.decode(c.синий()/255d);double l=Math.cbrt(0.4122214708*r+0.5363325363*g+0.0514459929*b),m=Math.cbrt(0.2119034982*r+0.6806995451*g+0.1073969566*b),s=Math.cbrt(0.0883024619*r+0.2817188376*g+0.6299787005*b);return new double[]{0.2104542553*l+0.7936177850*m-0.0040720468*s,1.9779984951*l-2.4285922050*m+0.4505937099*s,0.0259040371*l+0.7827717662*m-0.8086757660*s};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Цвет из_оклаб(double L,double a,double b,int alpha){if(!(Double.isFinite(L)&&Double.isFinite(a)&&Double.isFinite(b)))throw new IllegalArgumentException("OKLab");double l_=L+0.3963377774*a+0.2158037573*b,m_=L-0.1055613458*a-0.0638541728*b,s_=L-0.0894841775*a-1.2914855480*b;double l=l_*l_*l_,m=m_*m_*m_,s=s_*s_*s_;double r=+4.0767416621*l-3.3077115913*m+0.2309699292*s,g=-1.2684380046*l+2.6097574011*m-0.3413193965*s,bl=-0.0041960863*l-0.7034186147*m+1.7076147010*s;return Цвет.из_rgba(Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(r)))),Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(g)))),Цвет.quantize(Цвет.clip(Цвет.encode(Цвет.clip(bl)))),alpha);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет смешать_оклаб(Цвет first,Цвет second,double t){Objects.requireNonNull(first);Objects.requireNonNull(second);if(!(t>=0&&t<=1))throw new IllegalArgumentException("Доля смешивания 0..1");double[] x=в_оклаб(first),y=в_оклаб(second);double a=(1.0-t)*first.альфа()+t*second.альфа();return из_оклаб(x[0]+(y[0]-x[0])*t,x[1]+(y[1]-x[1])*t,x[2]+(y[2]-x[2])*t,(int)Math.round(a));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет дополнительный(Цвет c){double[] h=c.в_hsl();return Цвет.из_hsl(h[0]+180,h[1],h[2],c.альфа());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static List<Цвет> триада(Цвет c){double[] h=c.в_hsl();return List.of(c,Цвет.из_hsl(h[0]+120,h[1],h[2],c.альфа()),Цвет.из_hsl(h[0]+240,h[1],h[2],c.альфа()));}
}
