package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;

public final class СуммыЭвальда {
    private СуммыЭвальда() {}
    private static void cancel(){иркут.наука.внутреннее.Ядро.cancel();}
    static double erfc(double x){
        if(x==0)return 1;if(x>28)return 0;double z=x*x,log=Math.log(Math.sqrt(Math.PI));
        if(z<1.5){double term=2,sum=term;for(int n=1;n<10000;n++){term*=z/(.5+n);sum+=term;if(Math.abs(term)<=Math.abs(sum)*2e-16)break;}return Math.max(0,1-sum*Math.exp(-z+.5*Math.log(z)-log));}
        double b=z+.5,c=1e300,d=1/b,h=d;for(int i=1;i<10000;i++){double a=-i*(i-.5);b+=2;d=a*d+b;if(Math.abs(d)<1e-300)d=1e-300;c=b+a/c;if(Math.abs(c)<1e-300)c=1e-300;d=1/d;double q=d*c;h*=q;if(Math.abs(q-1)<2e-15)break;}return Math.exp(-z+.5*Math.log(z)-log)*h;
    }
    private static double scaled(double x,double q,double box,boolean force){if(x==0)return 0;BigDecimal z=new BigDecimal(x).multiply(new BigDecimal(q)).multiply(new BigDecimal(q));BigDecimal den=new BigDecimal(4*Math.PI*Физика.eps0).multiply(new BigDecimal(box));if(force)den=den.multiply(new BigDecimal(box));return Физика.конечное(z.divide(den,MathContext.DECIMAL128).doubleValue());}
    private static double compute(Матрица points,Вектор charges,double box,double alpha,int realShell,int reciprocalShell,double[] f){
        int n=points.rows();if(points.cols()!=3||n!=charges.size()||realShell<0||reciprocalShell<1||realShell==Integer.MAX_VALUE||reciprocalShell==Integer.MAX_VALUE)throw new IllegalArgumentException("Параметры Эвальда");Физика.положительное(box);Физика.положительное(alpha);double aa=Физика.положительное(alpha*box);double[] p=points.data();double[] q=charges.data();double scale=0;for(int i=0;i<n;i++){scale=Math.max(scale,Math.abs(Физика.конечное(q[i])));int o=i*3;for(int j=0;j<3;j++){Физика.конечное(p[o+j]);p[o+j]=(p[o+j]%box)/box;if(p[o+j]<0)p[o+j]+=1;}}if(scale==0)return 0;double net=0,abs=0,sq=0;for(int i=0;i<n;i++){q[i]/=scale;net+=q[i];abs+=Math.abs(q[i]);sq+=q[i]*q[i];}if(Math.abs(net)>1e-12*abs)throw new IllegalArgumentException("Нейтральная ячейка");double real=0,recip=0;
        for(int x=-realShell;x<=realShell;x++)for(int y=-realShell;y<=realShell;y++)for(int z=-realShell;z<=realShell;z++){
            cancel();if(x!=0||y!=0||z!=0){double self=Math.hypot(Math.hypot(x,y),z);real+=.5*sq*erfc(aa*self)/self;}
            for(int i=0;i<n;i++)for(int j=0;j<i;j++){double qq=q[i]*q[j];if(qq==0)continue;int oi=i*3,oj=j*3;double dx=p[oi]-p[oj]+x,dy=p[oi+1]-p[oj+1]+y,dz=p[oi+2]-p[oj+2]+z,rr=Math.hypot(Math.hypot(dx,dy),dz);if(rr==0)throw new ArithmeticException("Совпадающие заряды");double ar=aa*rr,ec=erfc(ar);real+=qq*ec/rr;if(f!=null){double coeff=qq*(ec+(ar>28?0:2*ar/Math.sqrt(Math.PI)*Math.exp(-ar*ar)))/rr/rr;double vx=coeff*(dx/rr),vy=coeff*(dy/rr),vz=coeff*(dz/rr);f[oi]+=vx;f[oj]-=vx;f[oi+1]+=vy;f[oj+1]-=vy;f[oi+2]+=vz;f[oj+2]-=vz;}}
        }
        double[] cos=new double[n],sin=new double[n];
        for(int x=-reciprocalShell;x<=reciprocalShell;x++)for(int y=-reciprocalShell;y<=reciprocalShell;y++)for(int z=-reciprocalShell;z<=reciprocalShell;z++){
            cancel();if(x==0&&y==0&&z==0)continue;double kx=2*Math.PI*x,ky=2*Math.PI*y,kz=2*Math.PI*z,k2=kx*kx+ky*ky+kz*kz,re=0,im=0;for(int i=0;i<n;i++){int o=i*3;double a=kx*p[o]+ky*p[o+1]+kz*p[o+2];cos[i]=Math.cos(a);sin[i]=Math.sin(a);re+=q[i]*cos[i];im+=q[i]*sin[i];}double t=Math.sqrt(k2)/(2*aa),coef=2*Math.PI*Math.exp(-t*t)/k2;recip+=coef*(re*re+im*im);if(f!=null)for(int i=0;i<n;i++){double g=2*coef*q[i]*(re*sin[i]-im*cos[i]);int o=i*3;f[o]+=g*kx;f[o+1]+=g*ky;f[o+2]+=g*kz;}
        }
        if(f!=null)for(int i=0;i<f.length;i++)f[i]=scaled(f[i],scale,box,true);
        return scaled(real+recip-aa/Math.sqrt(Math.PI)*sq,scale,box,false);
    }
    public static double энергия(Матрица points,Вектор charges,double box,double alpha,int realShell,int reciprocalShell){return compute(points,charges,box,alpha,realShell,reciprocalShell,null);}
    public static double energy(Матрица points,Вектор charges,double box,double alpha,int realShell,int reciprocalShell){return энергия(points,charges,box,alpha,realShell,reciprocalShell);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица силы(Матрица points,Вектор charges,double box,double alpha,int realShell,int reciprocalShell){int n=points.rows();double[] f=new double[n*3];compute(points,charges,box,alpha,realShell,reciprocalShell,f);return new Матрица(n,3,f);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица forces(Матрица points,Вектор charges,double box,double alpha,int realShell,int reciprocalShell){return силы(points,charges,box,alpha,realShell,reciprocalShell);}
}
