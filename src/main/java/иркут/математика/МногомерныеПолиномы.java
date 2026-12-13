package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class МногомерныеПолиномы {
    private МногомерныеПолиномы() {}
    private static int power(double v){if(v<0||v>Integer.MAX_VALUE||v!=Math.rint(v))throw new IllegalArgumentException("Степень");return (int)v;}
    private static void check(Матрица a){if(a.cols()<2)throw new IllegalArgumentException("Мономы");for(int i=0;i<a.rows();i++){if(!Double.isFinite(a.get(i,0)))throw new IllegalArgumentException("Коэффициент");for(int j=1;j<a.cols();j++)power(a.get(i,j));}}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Переполнение");return x;}

    public static double вычислить(Матрица terms, Вектор point) {
        check(terms);if(terms.cols()!=point.size()+1)throw new IllegalArgumentException("Размер точки");double sum=0;for(int i=0;i<terms.rows();i++){double v=terms.get(i,0);for(int j=0;j<point.size();j++)v*=Math.pow(finite(point.get(j)),power(terms.get(i,j+1)));sum+=v;}return finite(sum);
    }
    public static double evaluate(Матрица terms, Вектор point) { return вычислить(terms, point); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица производная(Матрица terms, int variable) {
        check(terms);int cols=terms.cols(),rows=terms.rows();Objects.checkIndex(variable,cols-1);double[] a=terms.data();for(int r=0;r<rows;r++){int base=r*cols;int p=power(a[base+variable+1]);a[base]=finite(a[base]*p);a[base+variable+1]=Math.max(0,p-1);}return new Матрица(rows,cols,a,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица derivative(Матрица terms, int variable) { return производная(terms, variable); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица умножить(Матрица a, Матрица b) {
        check(a);check(b);int cols=a.cols(),ar=a.rows(),br=b.rows();if(cols!=b.cols())throw new IllegalArgumentException("Размер мономов");int rr=Math.multiplyExact(ar,br);double[] out=new double[Math.multiplyExact(rr,cols)],ad=a.raw(),bd=b.raw();int k=0;for(int i=0;i<ar;i++){int ia=i*cols;for(int j=0;j<br;j++){int jb=j*cols,ko=k*cols;out[ko]=finite(ad[ia]*bd[jb]);for(int l=1;l<cols;l++)out[ko+l]=Math.addExact(power(ad[ia+l]),power(bd[jb+l]));k++;}}return new Матрица(rr,cols,out,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица mul(Матрица a, Матрица b) { return умножить(a, b); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица нормализовать(Матрица terms){return ПолиномиальнаяАлгебра.canonical(terms);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица canonical(Матрица terms){return нормализовать(terms);}

}
