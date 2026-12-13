package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КинетикаРеакций {
    private КинетикаРеакций() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Матрица reactants, Матрица products, Вектор rates, double dt, int steps) {
        int n=initial.size(),r=rates.size();finite(dt);require(dt>=0&&steps>=0&&reactants.rows()==r&&products.rows()==r&&reactants.cols()==n&&products.cols()==n);double[] a=initial.data(),k=rates.data();for(double q:a)require(Double.isFinite(q)&&q>=0);for(double q:k)require(Double.isFinite(q)&&q>=0);for(double[] z:new double[][]{reactants.data(),products.data()})for(double q:z)require(Double.isFinite(q)&&q>=0&&q==Math.rint(q));for(int t=0;t<steps;t++){иркут.наука.внутреннее.Ядро.cancel();double[] p=rhs(a,reactants,products,k),q=rhs(stage(a,p,dt/2),reactants,products,k),s=rhs(stage(a,q,dt/2),reactants,products,k),u=rhs(stage(a,s,dt),reactants,products,k);for(int j=0;j<n;j++){a[j]+=dt*(p[j]+2*q[j]+2*s[j]+u[j])/6;if(!Double.isFinite(a[j])||a[j]<0)throw new ArithmeticException("Уменьшите шаг");}}return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Матрица reactants, Матрица products, Вектор rates, double dt, int steps) { return эволюция(initial, reactants, products, rates, dt, steps); }
    private static double[] stage(double[] a,double[] b,double dt){double[] z=a.clone();for(int i=0;i<z.length;i++){z[i]+=dt*b[i];if(!Double.isFinite(z[i])||z[i]<0)throw new ArithmeticException("Уменьшите шаг");}return z;}
    private static double[] rhs(double[] a,Матрица reactants,Матрица products,double[] k){double[] d=new double[a.length];for(int r=0;r<k.length;r++){double rate=k[r];if(rate==0)continue;for(int j=0;j<a.length;j++)rate*=Math.pow(a[j],reactants.get(r,j));if(!Double.isFinite(rate))throw new ArithmeticException("Скорость реакции");for(int j=0;j<a.length;j++)d[j]+=(products.get(r,j)-reactants.get(r,j))*rate;}return d;}

}
