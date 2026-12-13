package иркут.графика.векторная;
import иркут.графика.Путь;
import иркут.рантайм.IrkutMetadata;
import java.util.regex.Pattern;
/** Разбор геометрии SVG path: абсолютные и относительные команды, гладкие кривые, эллиптические дуги. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.векторная")
public final class КонтурSvg {
    private КонтурSvg(){}
    private static final Pattern ЧИСЛО=Pattern.compile("[-+]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][-+]?[0-9]+)?");
    private static final class Чтение {
        final String s; int i;
        Чтение(String s){this.s=java.util.Objects.requireNonNull(s);if(s.length()>1_000_000)throw new IllegalArgumentException("Бюджет SVG path");}
        void пробел(){while(i<s.length()&&" \t\r\n".indexOf(s.charAt(i))>=0)i++;}
        void разделитель(){пробел();if(i<s.length()&&s.charAt(i)==','){i++;пробел();}}
        double число(){разделитель();var m=ЧИСЛО.matcher(s);m.region(i,s.length());if(!m.lookingAt())throw ошибка();i=m.end();double d=Double.parseDouble(m.group());if(!Double.isFinite(d)||Math.abs(d)>1e12)throw ошибка();return d;}
        boolean флаг(){разделитель();if(i>=s.length()||(s.charAt(i)!='0'&&s.charAt(i)!='1'))throw ошибка();return s.charAt(i++)=='1';}
        IllegalArgumentException ошибка(){return new IllegalArgumentException("Некорректный SVG path, позиция "+i);}
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Путь разобрать(String команды){
        var r=new Чтение(команды);var p=new Путь();char cmd=0,prev=0;double x=0,y=0,sx=0,sy=0,kx=0,ky=0;int n=0;boolean begun=false;
        while(true){r.пробел();if(r.i==r.s.length())break;if(++n>100000)throw r.ошибка();char c=r.s.charAt(r.i);boolean explicit=Character.isLetter(c);if(explicit){cmd=c;r.i++;}else if(cmd==0)throw r.ошибка();char u=Character.toUpperCase(cmd);boolean rel=Character.isLowerCase(cmd);if(!begun&&u!='M')throw r.ошибка();double ox=rel?x:0,oy=rel?y:0;
            switch(u){
                case 'M'->{x=r.число()+ox;y=r.число()+oy;p.начало(x,y);sx=x;sy=y;begun=true;cmd=rel?'l':'L';}
                case 'L'->{x=r.число()+ox;y=r.число()+oy;p.линия(x,y);}
                case 'H'->{x=r.число()+ox;p.линия(x,y);}
                case 'V'->{y=r.число()+oy;p.линия(x,y);}
                case 'C'->{double a=r.число()+ox,b=r.число()+oy;kx=r.число()+ox;ky=r.число()+oy;x=r.число()+ox;y=r.число()+oy;p.кубическая(a,b,kx,ky,x,y);}
                case 'S'->{double a=prev=='C'||prev=='S'?2*x-kx:x,b=prev=='C'||prev=='S'?2*y-ky:y;kx=r.число()+ox;ky=r.число()+oy;x=r.число()+ox;y=r.число()+oy;p.кубическая(a,b,kx,ky,x,y);}
                case 'Q'->{kx=r.число()+ox;ky=r.число()+oy;x=r.число()+ox;y=r.число()+oy;p.квадратичная(kx,ky,x,y);}
                case 'T'->{kx=prev=='Q'||prev=='T'?2*x-kx:x;ky=prev=='Q'||prev=='T'?2*y-ky:y;x=r.число()+ox;y=r.число()+oy;p.квадратичная(kx,ky,x,y);}
                case 'A'->{double rx=r.число(),ry=r.число(),phi=r.число();boolean large=r.флаг(),sweep=r.флаг();double nx=r.число()+ox,ny=r.число()+oy;дуга(p,x,y,nx,ny,rx,ry,phi,large,sweep);x=nx;y=ny;}
                case 'Z'->{if(!explicit)throw r.ошибка();p.замкнуть();x=sx;y=sy;cmd=0;}
                default->throw r.ошибка();
            }prev=u;
        }return p;
    }
    private static void дуга(Путь p,double x,double y,double nx,double ny,double rx,double ry,double degrees,boolean large,boolean sweep){
        if(x==nx&&y==ny)return;rx=Math.abs(rx);ry=Math.abs(ry);if(rx==0||ry==0){p.линия(nx,ny);return;}double phi=Math.toRadians(degrees%360),c=Math.cos(phi),s=Math.sin(phi);double dx=(x-nx)/2,dy=(y-ny)/2,u=c*dx+s*dy,v=-s*dx+c*dy;
        double scale=Math.hypot(u/rx,v/ry);if(scale>1){rx*=scale;ry*=scale;}if(!Double.isFinite(rx)||!Double.isFinite(ry))throw new IllegalArgumentException("Радиусы дуги вне диапазона");double a=u/rx,b=v/ry,den=a*a+b*b;if(den==0){p.линия(nx,ny);return;}double f=(large==sweep?-1:1)*Math.sqrt(Math.max(0,(1-den)/den));double cu=f*rx*b,cv=-f*ry*a,cx=c*cu-s*cv+(x+nx)/2,cy=s*cu+c*cv+(y+ny)/2;double t=Math.atan2((v-cv)/ry,(u-cu)/rx),end=Math.atan2((-v-cv)/ry,(-u-cu)/rx),delta=end-t;if(sweep&&delta<0)delta+=2*Math.PI;if(!sweep&&delta>0)delta-=2*Math.PI;int parts=Math.max(1,(int)Math.ceil(Math.abs(delta)/(Math.PI/2)));double step=delta/parts;
        for(int i=0;i<parts;i++){double z=t+step,k=4d/3*Math.tan(step/4);double ca=Math.cos(t),sa=Math.sin(t),cb=Math.cos(z),sb=Math.sin(z);double x1=rx*(ca-k*sa),y1=ry*(sa+k*ca),x2=rx*(cb+k*sb),y2=ry*(sb-k*cb);double ex=i==parts-1?nx:cx+c*rx*cb-s*ry*sb,ey=i==parts-1?ny:cy+s*rx*cb+c*ry*sb;p.кубическая(cx+c*x1-s*y1,cy+s*x1+c*y1,cx+c*x2-s*y2,cy+s*x2+c*y2,ex,ey);t=z;}
    }
}
