package иркут.математика;

import org.apache.commons.math3.linear.*;
public final class ЛинейнаяАлгебра {
    private ЛинейнаяАлгебра(){}
    public static double определитель(double[][] a){return new LUDecomposition(new Array2DRowRealMatrix(a)).getDeterminant();}
    public static double[] решить(double[][] a,double[] b){return new LUDecomposition(new Array2DRowRealMatrix(a)).getSolver().solve(new ArrayRealVector(b)).toArray();}
    public static double[][] обратная(double[][] a){return new LUDecomposition(new Array2DRowRealMatrix(a)).getSolver().getInverse().getData();}
    public static double[] решить_мнк(double[][] a,double[] b){return new QRDecomposition(new Array2DRowRealMatrix(a)).getSolver().solve(new ArrayRealVector(b)).toArray();}
    public static double[] сингулярные_числа(double[][] a){return new SingularValueDecomposition(new Array2DRowRealMatrix(a)).getSingularValues();}
    public static double[] собственные_значения_вещественные(double[][] a){return new EigenDecomposition(new Array2DRowRealMatrix(a)).getRealEigenvalues();}
    public static double[] собственные_значения_мнимые(double[][] a){return new EigenDecomposition(new Array2DRowRealMatrix(a)).getImagEigenvalues();}
    public static double[][] холецкий(double[][] a){return new CholeskyDecomposition(new Array2DRowRealMatrix(a)).getL().getData();}
    private static Array2DRowRealMatrix toMatrix(Матрица a){int r=a.rows(),c=a.cols();double[] raw=a.raw();double[][] d=new double[r][c];for(int i=0;i<r;i++)System.arraycopy(raw,i*c,d[i],0,c);return new Array2DRowRealMatrix(d,false);}
    public static double определитель(Матрица a){return new LUDecomposition(toMatrix(a)).getDeterminant();}
    public static Матрица обратная(Матрица a){RealMatrix inv=new LUDecomposition(toMatrix(a)).getSolver().getInverse();int r=inv.getRowDimension(),c=inv.getColumnDimension();double[] out=new double[r*c];double[][] d=inv instanceof Array2DRowRealMatrix m?m.getDataRef():inv.getData();for(int i=0;i<r;i++)System.arraycopy(d[i],0,out,i*c,c);return new Матрица(r,c,out,true);}

    public static double det(double[][] a){return определитель(a);}
    public static double[] solve(double[][] a, double[] b){return решить(a,b);}
    public static double[][] inv(double[][] a){return обратная(a);}
    public static double[] lstsq(double[][] a, double[] b){return решить_мнк(a,b);}
    public static double[] svdValues(double[][] a){return сингулярные_числа(a);}
    public static double[] eigenRe(double[][] a){return собственные_значения_вещественные(a);}
    public static double[] eigenIm(double[][] a){return собственные_значения_мнимые(a);}
    public static double[][] cholesky(double[][] a){return холецкий(a);}
    public static double det(иркут.математика.Матрица a){return определитель(a);}
    public static иркут.математика.Матрица inv(иркут.математика.Матрица a){return обратная(a);}

    public static double[][] псевдообратная(double[][] a){return new SingularValueDecomposition(new Array2DRowRealMatrix(a)).getSolver().getInverse().getData();}
    public static double[][] pinv(double[][] a){return псевдообратная(a);}
    public static int ранг(double[][] a){return new SingularValueDecomposition(new Array2DRowRealMatrix(a)).getRank();}
    public static int rank(double[][] a){return ранг(a);}
    public static double[] решить_мнк_свд(double[][] a,double[] b){return new SingularValueDecomposition(new Array2DRowRealMatrix(a)).getSolver().solve(new ArrayRealVector(b)).toArray();}
    public static double[] lstsqSvd(double[][] a,double[] b){return решить_мнк_свд(a,b);}
}
