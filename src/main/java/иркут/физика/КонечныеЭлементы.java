package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class КонечныеЭлементы {
    private КонечныеЭлементы() {}
    private static int node(double v,int n){if(v<0||v>=n||v!=(int)v)throw new IllegalArgumentException("Индекс узла");return (int)v;}
    private static void elementFlat(double x1,double y1,double x2,double y2,double x3,double y3,double e,double nu,double thickness,double[] k){Физика.положительное(e);Физика.положительное(thickness);if(!(nu>-1&&nu<.5))throw new IllegalArgumentException("Коэффициент Пуассона");double det=(x2-x1)*(y3-y1)-(x3-x1)*(y2-y1);if(det==0||!Double.isFinite(det))throw new IllegalArgumentException("Вырожденный треугольник");double[] bx={(y2-y3)/det,(y3-y1)/det,(y1-y2)/det},by={(x3-x2)/det,(x1-x3)/det,(x2-x1)/det},b=new double[18];for(int i=0;i<3;i++){b[2*i]=bx[i];b[6+2*i+1]=by[i];b[12+2*i]=by[i];b[12+2*i+1]=bx[i];}double d=e/(1-nu*nu),scale=Math.abs(det)*.5*thickness,c00=d,c01=d*nu,c22=d*(1-nu)/2;for(int i=0;i<6;i++)for(int j=0;j<6;j++){double q=b[i]*(c00*b[j]+c01*b[6+j])+b[6+i]*(c01*b[j]+c00*b[6+j])+b[12+i]*c22*b[12+j];k[i*6+j]=Физика.конечное(q*scale);}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица жёсткость_треугольника(Матрица points, double e, double nu, double thickness) {
        if(points.rows()!=3||points.cols()!=2)throw new IllegalArgumentException("Три вершины");double[] k=new double[36];elementFlat(points.get(0,0),points.get(0,1),points.get(1,0),points.get(1,1),points.get(2,0),points.get(2,1),e,nu,thickness,k);return new Матрица(6,6,k);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица triangleStiffness(Матрица points, double e, double nu, double thickness) { return жёсткость_треугольника(points, e, nu, thickness); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица points, Матрица triangles, Вектор forces, Вектор fixed, double e, double nu, double thickness) {
        int n=points.rows(),dof=Math.multiplyExact(n,2);if(points.cols()!=2||triangles.cols()!=3||forces.size()!=dof||fixed.size()!=dof)throw new IllegalArgumentException("Размер МКЭ");double[] global=new double[Math.multiplyExact(dof,dof)],k=new double[36];for(int t=0;t<triangles.rows();t++){int a=node(triangles.get(t,0),n),b=node(triangles.get(t,1),n),c=node(triangles.get(t,2),n);elementFlat(points.get(a,0),points.get(a,1),points.get(b,0),points.get(b,1),points.get(c,0),points.get(c,1),e,nu,thickness,k);int[] ids={2*a,2*a+1,2*b,2*b+1,2*c,2*c+1};for(int i=0;i<6;i++){int ro=ids[i]*dof;for(int j=0;j<6;j++)global[ro+ids[j]]+=k[i*6+j];}}double[] f=forces.data();for(int i=0;i<dof;i++){Физика.конечное(f[i]);double v=fixed.get(i);if(v!=0&&v!=1)throw new IllegalArgumentException("Маска закрепления");if(v==1){int ro=i*dof;Arrays.fill(global,ro,ro+dof,0);for(int j=0;j<dof;j++)global[j*dof+i]=0;global[ro+i]=1;f[i]=0;}}return new Вектор(иркут.наука.внутреннее.Ядро.gaussFlat(global,f,dof));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица points, Матрица triangles, Вектор forces, Вектор fixed, double e, double nu, double thickness) { return решить(points, triangles, forces, fixed, e, nu, thickness); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить_разреженно(Матрица points,Матрица triangles,Вектор forces,Вектор fixed,double e,double nu,double thickness,double tolerance,int maxIterations){
        int n=points.rows(),d=Math.multiplyExact(n,2);if(points.cols()!=2||triangles.cols()!=3||forces.size()!=d||fixed.size()!=d||!(tolerance>0&&tolerance<1)||maxIterations<1)throw new IllegalArgumentException("Размер МКЭ");
        int[] free=new int[d];int nf=0;for(int i=0;i<d;i++){double v=fixed.get(i);if(v!=0&&v!=1)throw new IllegalArgumentException("Маска закрепления");Физика.конечное(forces.get(i));free[i]=v==0?nf++:-1;}
        var rows=new ArrayList<TreeMap<Integer,Double>>(nf);for(int i=0;i<nf;i++)rows.add(new TreeMap<>());
        double[] k=new double[36];for(int t=0;t<triangles.rows();t++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();int a=node(triangles.get(t,0),n),b=node(triangles.get(t,1),n),c=node(triangles.get(t,2),n);elementFlat(points.get(a,0),points.get(a,1),points.get(b,0),points.get(b,1),points.get(c,0),points.get(c,1),e,nu,thickness,k);int[] ids={2*a,2*a+1,2*b,2*b+1,2*c,2*c+1};for(int i=0;i<6;i++)if(free[ids[i]]>=0)for(int j=0;j<6;j++)if(free[ids[j]]>=0){double v=.5*k[i*6+j]+.5*k[j*6+i];if(v!=0)rows.get(free[ids[i]]).merge(free[ids[j]],v,Double::sum);}}
        double[] out=new double[d];if(nf==0)return new Вектор(out);int nnz=0;int[] ptr=new int[nf+1];for(int i=0;i<nf;i++){var row=rows.get(i);row.values().removeIf(x->x==0);if(!(row.getOrDefault(i,0.0)>0))throw new ArithmeticException("Не закреплена степень свободы");nnz=Math.addExact(nnz,row.size());ptr[i+1]=nnz;}int[] col=new int[nnz];double[] values=new double[nnz],rhs=new double[nf];int p=0;for(var row:rows)for(var v:row.entrySet()){col[p]=v.getKey();values[p++]=Физика.конечное(v.getValue());}for(int i=0;i<d;i++)if(free[i]>=0)rhs[free[i]]=forces.get(i);
        double[] x=new РазреженнаяМатрица(nf,nf,ptr,col,values).cg(rhs,tolerance,maxIterations);for(int i=0;i<d;i++)if(free[i]>=0)out[i]=x[free[i]];return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solveSparse(Матрица points,Матрица triangles,Вектор forces,Вектор fixed,double e,double nu,double thickness,double tolerance,int maxIterations){return решить_разреженно(points,triangles,forces,fixed,e,nu,thickness,tolerance,maxIterations);}

}
