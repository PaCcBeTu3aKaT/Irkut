package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class Регуляризация {
    private Регуляризация() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор тихонов(Матрица a, Вектор b, double lambda) {
        if(a.rows()!=b.size()||!(lambda>0&&Double.isFinite(lambda)))throw new IllegalArgumentException("Параметры регуляризации");int n=a.cols(),m=Math.addExact(a.rows(),n);double[][] q=new double[m][n];double[] rhs=new double[m];for(int i=0;i<a.rows();i++){rhs[i]=b.get(i);if(!Double.isFinite(rhs[i]))throw new IllegalArgumentException("Правая часть");for(int j=0;j<n;j++){q[i][j]=a.get(i,j);if(!Double.isFinite(q[i][j]))throw new IllegalArgumentException("Матрица");}}for(int j=0;j<n;j++)q[a.rows()+j][j]=Math.sqrt(lambda);
        for(int k=0;k<n;k++){double norm=0;for(int i=k;i<m;i++)norm=Math.hypot(norm,q[i][k]);if(!(norm>0&&Double.isFinite(norm)))throw new ArithmeticException("QR");double sign=Math.copySign(1,q[k][k]);double[] v=new double[m-k];for(int i=k;i<m;i++)v[i-k]=q[i][k]/norm;v[0]+=sign;double vv=0;for(double x:v)vv+=x*x;for(int j=k;j<n;j++){double dot=0;for(int i=k;i<m;i++)dot+=v[i-k]*q[i][j];for(int i=k;i<m;i++)q[i][j]-=2*v[i-k]*(dot/vv);}double dot=0;for(int i=k;i<m;i++)dot+=v[i-k]*rhs[i];for(int i=k;i<m;i++)rhs[i]-=2*v[i-k]*(dot/vv);q[k][k]=-sign*norm;}
        double[] x=new double[n];for(int i=n-1;i>=0;i--){double v=rhs[i];for(int j=i+1;j<n;j++)v-=q[i][j]*x[j];x[i]=v/q[i][i];if(!Double.isFinite(x[i]))throw new ArithmeticException("Решение QR");}return new Вектор(x);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор tikhonov(Матрица a, Вектор b, double lambda) { return тихонов(a, b, lambda); }

    private static double discrepancy(Матрица a,Вектор b,double lambda){Вектор x=тихонов(a,b,lambda);double sum=0;for(int i=0;i<a.rows();i++){double v=-b.get(i);for(int j=0;j<a.cols();j++)v=Math.fma(a.get(i,j),x.get(j),v);sum=Math.hypot(sum,v);}if(!Double.isFinite(sum))throw new ArithmeticException("Неконечная невязка");return sum;}
    public static double параметр_морозова(Матрица a,Вектор b,double noiseNorm,double lower,double upper,double tolerance,int maxIterations){
        if(!(noiseNorm>0&&Double.isFinite(noiseNorm)&&lower>0&&upper>lower&&Double.isFinite(upper)&&tolerance>0&&tolerance<1)||maxIterations<1)throw new IllegalArgumentException("Параметры принципа невязки");double lo=discrepancy(a,b,lower)/noiseNorm,hi=discrepancy(a,b,upper)/noiseNorm;if(Math.abs(lo-1)<=tolerance)return lower;if(Math.abs(hi-1)<=tolerance)return upper;if(!(lo<1&&hi>1))throw new IllegalArgumentException("Целевая невязка не заключена в заданном интервале");
        double l=Math.log(lower),h=Math.log(upper);for(int i=0;i<maxIterations;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double m=l+(h-l)/2,lambda=Math.exp(m),v=discrepancy(a,b,lambda)/noiseNorm;if(Math.abs(v-1)<=tolerance)return lambda;if(m==l||m==h)break;if(v<1)l=m;else h=m;}throw new ArithmeticException("Не достигнута целевая невязка");
    }
    public static double morozovParameter(Матрица a,Вектор b,double noiseNorm,double lower,double upper,double tolerance,int maxIterations){return параметр_морозова(a,b,noiseNorm,lower,upper,tolerance,maxIterations);}
}
