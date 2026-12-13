package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class МодельТайтБайндинг {
    private МодельТайтБайндинг() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица гамильтониан(Вектор onsite, Вектор hopping, boolean periodic) { int n=onsite.size();Ядро.require(n>=2&&hopping.size()==(periodic?n:n-1)&&(!periodic||n>=3));double[] a=new double[Math.multiplyExact(n,n)];Ядро.finite(onsite.data());Ядро.finite(hopping.data());for(int i=0;i<n;i++)a[i*n+i]=onsite.get(i);for(int i=0;i<hopping.size();i++){int j=(i+1)%n;double v=-hopping.get(i);a[i*n+j]=a[j*n+i]=v;}return new Матрица(n,n,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица hamiltonian(Вектор onsite, Вектор hopping, boolean periodic) { return гамильтониан(onsite, hopping, periodic); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор спектр_цепочки(int sites, double onsite, double hopping) { Ядро.finite(onsite,hopping);Ядро.require(sites>0);double[] e=new double[sites];for(int k=0;k<sites;k++)e[k]=onsite-2*hopping*Math.cos(Math.PI*(k+1)/(sites+1.0));Arrays.sort(e);return new Вектор(e); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор chainSpectrum(int sites, double onsite, double hopping) { return спектр_цепочки(sites, onsite, hopping); }
}
