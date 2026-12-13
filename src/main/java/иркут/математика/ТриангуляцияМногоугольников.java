package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ТриангуляцияМногоугольников {
    private ТриангуляцияМногоугольников() {}
    private static BigDecimal bd(double x){return new BigDecimal(x);}
    private static int orient(double[] p,int ai,int bi,int ci){int a=ai*2,b=bi*2,c=ci*2;return bd(p[b]).subtract(bd(p[a])).multiply(bd(p[c+1]).subtract(bd(p[a+1]))).subtract(bd(p[b+1]).subtract(bd(p[a+1])).multiply(bd(p[c]).subtract(bd(p[a])))).signum();}
    private static boolean on(double[] p,int ai,int bi,int ci){int a=ai*2,b=bi*2,c=ci*2;return p[c]>=Math.min(p[a],p[b])&&p[c]<=Math.max(p[a],p[b])&&p[c+1]>=Math.min(p[a+1],p[b+1])&&p[c+1]<=Math.max(p[a+1],p[b+1]);}
    private static boolean intersect(double[] p,int ai,int bi,int ci,int di){int w=orient(p,ai,bi,ci),q=orient(p,ai,bi,di),r=orient(p,ci,di,ai),s=orient(p,ci,di,bi);return w*q<0&&r*s<0||w==0&&on(p,ai,bi,ci)||q==0&&on(p,ai,bi,di)||r==0&&on(p,ci,di,ai)||s==0&&on(p,ci,di,bi);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица триангулировать(Матрица polygon) { int n=polygon.rows();Ядро.require(n>=3&&polygon.cols()==2);double[] a=polygon.raw();Ядро.finite(a);BigDecimal area=BigDecimal.ZERO;for(int i=0;i<n;i++){int j=(i+1)%n;Ядро.require(orient(a,(i+n-1)%n,i,j)!=0);area=area.add(bd(a[i*2]).multiply(bd(a[j*2+1])).subtract(bd(a[i*2+1]).multiply(bd(a[j*2]))));for(int k=i+1;k<n;k++){int l=(k+1)%n;if(k==j||l==i)continue;Ядро.require(!intersect(a,i,j,k,l));}}int sign=area.signum();Ядро.require(sign!=0);ArrayList<Integer> ring=new ArrayList<>();for(int i=0;i<n;i++)ring.add(i);double[] out=new double[Math.multiplyExact(n-2,3)];int count=0;while(ring.size()>3){Ядро.cancel();boolean found=false;for(int i=0;i<ring.size();i++){int x=ring.get((i+ring.size()-1)%ring.size()),y=ring.get(i),z=ring.get((i+1)%ring.size());if(orient(a,x,y,z)*sign<=0)continue;boolean inside=false;for(int k:ring)if(k!=x&&k!=y&&k!=z&&orient(a,x,y,k)*sign>=0&&orient(a,y,z,k)*sign>=0&&orient(a,z,x,k)*sign>=0){inside=true;break;}if(!inside){out[count]=x;out[count+1]=y;out[count+2]=z;count+=3;ring.remove(i);found=true;break;}}if(!found)throw new ArithmeticException("Не найдена вершина триангуляции");}if(orient(a,ring.get(0),ring.get(1),ring.get(2))*sign<=0)throw new ArithmeticException("Вырожденный треугольник");out[count]=ring.get(0);out[count+1]=ring.get(1);out[count+2]=ring.get(2);return new Матрица(n-2,3,out,true); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица triangulate(Матрица polygon) { return триангулировать(polygon); }
}
