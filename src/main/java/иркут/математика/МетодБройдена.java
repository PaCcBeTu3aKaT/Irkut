package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МетодБройдена {
    private МетодБройдена() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(ВекторноеПоле f, Вектор initial, double tol, int max) { require(tol>0&&Double.isFinite(tol)&&max>0);int n=initial.size();Вектор x=initial,r=f.evaluate(0,x);require(r.size()==n);double[][] h=new double[n][n];for(int i=0;i<n;i++)h[i][i]=1;for(int it=0;it<max;it++){double rn=r.norm();finite(rn);if(rn<=tol)return x;double[] dir=new double[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++)dir[i]-=h[i][j]*r.get(j);Вектор next=null,fr=null;for(double a=1;a>=1.0/4096;a*=.5){Вектор z=x.add(new Вектор(dir).mul(a));Вектор q=f.evaluate(0,z);require(q.size()==n);if(q.norm()<rn){next=z;fr=q;break;}}if(next==null)throw new ArithmeticException("Бройден: нет убывания");Вектор s=next.sub(x),y=fr.sub(r);double[] hy=new double[n],sh=new double[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++){hy[i]+=h[i][j]*y.get(j);sh[j]+=s.get(i)*h[i][j];}double den=s.dot(new Вектор(hy));if(Math.abs(den)>Math.ulp(1.0)*s.norm()*new Вектор(hy).norm()){for(int i=0;i<n;i++)for(int j=0;j<n;j++)h[i][j]+=(s.get(i)-hy[i])*sh[j]/den;}x=next;r=fr;}if(r.norm()<=tol)return x;throw new ArithmeticException("Лимит Бройдена"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(ВекторноеПоле f, Вектор initial, double tol, int max) { return решить(f, initial, tol, max); }
}
