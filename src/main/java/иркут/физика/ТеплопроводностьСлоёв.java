package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ТеплопроводностьСлоёв {
    private ТеплопроводностьСлоёв() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор conductivity, Вектор capacity, double dx, double dt, int steps) {
        int n=initial.size();require(conductivity.size()==n&&capacity.size()==n&&dx>0&&dt>=0&&steps>=0);finite(dx,dt);double[] u=initial.data(),k=conductivity.data(),c=capacity.data(),g=new double[Math.max(0,n-1)],next=new double[n];finite(u);finite(k);finite(c);for(int i=0;i<n;i++)require(k[i]>0&&c[i]>0);for(int i=0;i<n-1;i++){double a=Math.min(k[i],k[i+1]),b=Math.max(k[i],k[i+1]);g[i]=2*(a/(1+a/b))/dx/dx;}for(int i=0;i<n;i++){double ratio=dt*((i>0?g[i-1]:0)+(i<n-1?g[i]:0))/c[i];require(Double.isFinite(ratio)&&ratio<=1);}for(int t=0;t<steps;t++){иркут.наука.внутреннее.Ядро.cancel();System.arraycopy(u,0,next,0,n);for(int i=0;i<n-1;i++){double q=dt*g[i]*(u[i+1]-u[i]);next[i]+=q/c[i];next[i+1]-=q/c[i+1];}double[] tmp=u;u=next;next=tmp;}finite(u);return new Вектор(u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор conductivity, Вектор capacity, double dx, double dt, int steps) { return эволюция(initial, conductivity, capacity, dx, dt, steps); }

}
