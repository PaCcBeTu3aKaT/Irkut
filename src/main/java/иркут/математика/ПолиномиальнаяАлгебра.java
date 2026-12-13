package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class ПолиномиальнаяАлгебра {
    private ПолиномиальнаяАлгебра() {}
    private static void collect(Матрица a,Map<List<Integer>,Double> map){if(a.cols()<2)throw new IllegalArgumentException("Мономы");for(int i=0;i<a.rows();i++){List<Integer> k=new ArrayList<>();for(int j=1;j<a.cols();j++){double v=a.get(i,j);if(v<0||v>Integer.MAX_VALUE||v!=Math.rint(v))throw new IllegalArgumentException("Степень");k.add((int)v);}double v=a.get(i,0);if(!Double.isFinite(v))throw new IllegalArgumentException("Коэффициент");map.merge(k,v,ПолиномиальнаяАлгебра::sum);}}
    private static double sum(double a,double b){double s=a+b;if(!Double.isFinite(s))throw new ArithmeticException("Коэффициент");return s;}
    private static Map<List<Integer>,Double> ordered(){return new TreeMap<>((a,b)->{for(int i=0;i<a.size();i++){int c=Integer.compare(b.get(i),a.get(i));if(c!=0)return c;}return 0;});}
    private static Матрица emit(Map<List<Integer>,Double> map,int cols){map.values().removeIf(x->x==0);int rows=Math.max(1,map.size());double[] a=new double[Math.multiplyExact(rows,cols)];int i=0;for(var e:map.entrySet()){int base=i*cols;a[base]=e.getValue();for(int j=1;j<cols;j++)a[base+j]=e.getKey().get(j-1);i++;}return new Матрица(rows,cols,a,true);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица нормализовать(Матрица a) {
        var map=ordered();collect(a,map);return emit(map,a.cols());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица canonical(Матрица a) { return нормализовать(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица сложить(Матрица a, Матрица b) {
        if(a.cols()!=b.cols())throw new IllegalArgumentException("Размер");var map=ordered();collect(a,map);collect(b,map);return emit(map,a.cols());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица add(Матрица a, Матрица b) { return сложить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица умножить(Матрица a, Матрица b) {
        if(a.cols()!=b.cols())throw new IllegalArgumentException("Размер");var left=ordered();var right=ordered();var out=ordered();collect(a,left);collect(b,right);left.values().removeIf(x->x==0);right.values().removeIf(x->x==0);
        for(var x:left.entrySet())for(var y:right.entrySet()){List<Integer> k=new ArrayList<>();for(int i=0;i<x.getKey().size();i++)k.add(Math.addExact(x.getKey().get(i),y.getKey().get(i)));out.merge(k,sum(x.getValue()*y.getValue(),0),ПолиномиальнаяАлгебра::sum);}return emit(out,a.cols());
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица mul(Матрица a, Матрица b) { return умножить(a, b); }
}
