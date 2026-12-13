package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class ТетраэдральныеЭлементы {
    private ТетраэдральныеЭлементы() {}
    private static int index(double x,int n){if(x<0||x>=n||x!=Math.rint(x))throw new IllegalArgumentException("Узел");return (int)x;}
    private static void elementFlat(double[] p,double e,double nu,double[] k){Физика.положительное(e);if(!(nu>-1&&nu<.5))throw new IllegalArgumentException("Коэффициент Пуассона");double[] jac=new double[9],jt=new double[9],grad=new double[12];for(int i=0;i<3;i++)for(int j=0;j<3;j++)jac[i*3+j]=p[(j+1)*3+i]-p[i];double det=jac[0]*(jac[4]*jac[8]-jac[5]*jac[7])-jac[1]*(jac[3]*jac[8]-jac[5]*jac[6])+jac[2]*(jac[3]*jac[7]-jac[4]*jac[6]);if(det==0||!Double.isFinite(det))throw new IllegalArgumentException("Вырожденный тетраэдр");for(int i=0;i<3;i++)for(int j=0;j<3;j++)jt[i*3+j]=jac[j*3+i];for(int i=0;i<3;i++){double[] rhs=new double[3];rhs[i]=1;double[] g=иркут.наука.внутреннее.Ядро.gaussFlat(jt,rhs,3);for(int j=0;j<3;j++){grad[(i+1)*3+j]=g[j];grad[j]-=g[j];}}double mu=e/(2*(1+nu)),lam=e*nu/((1+nu)*(1-2*nu)),volume=Math.abs(det)/6;for(int a=0;a<4;a++)for(int b=0;b<4;b++){double dot=0;for(int l=0;l<3;l++)dot+=grad[a*3+l]*grad[b*3+l];for(int i=0;i<3;i++){int ro=(3*a+i)*12;for(int j=0;j<3;j++)k[ro+3*b+j]=Физика.конечное(volume*(lam*grad[a*3+i]*grad[b*3+j]+mu*(grad[a*3+j]*grad[b*3+i]+(i==j?dot:0))));}}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица жёсткость(Матрица points, double e, double nu) {
        if(points.rows()!=4||points.cols()!=3)throw new IllegalArgumentException("Четыре вершины");double[] k=new double[144];elementFlat(points.data(),e,nu,k);return new Матрица(12,12,k);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица stiffness(Матрица points, double e, double nu) { return жёсткость(points, e, nu); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица points, Матрица elements, Вектор forces, Вектор fixed, double e, double nu) {
        int n=points.rows(),d=Math.multiplyExact(n,3);if(points.cols()!=3||elements.cols()!=4||forces.size()!=d||fixed.size()!=d)throw new IllegalArgumentException("Размер МКЭ");double[] global=new double[Math.multiplyExact(d,d)],p=new double[12],k=new double[144];int[] ids=new int[4];for(int t=0;t<elements.rows();t++){for(int i=0;i<4;i++){ids[i]=index(elements.get(t,i),n);for(int j=0;j<3;j++)p[i*3+j]=points.get(ids[i],j);}elementFlat(p,e,nu,k);for(int i=0;i<12;i++){int ro=(3*ids[i/3]+i%3)*d;for(int j=0;j<12;j++)global[ro+3*ids[j/3]+j%3]+=k[i*12+j];}}double[] f=forces.data();for(int i=0;i<d;i++){Физика.конечное(f[i]);double v=fixed.get(i);if(v!=0&&v!=1)throw new IllegalArgumentException("Закрепление");if(v==1){int ro=i*d;Arrays.fill(global,ro,ro+d,0);for(int j=0;j<d;j++)global[j*d+i]=0;global[ro+i]=1;f[i]=0;}}return new Вектор(иркут.наука.внутреннее.Ядро.gaussFlat(global,f,d));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица points, Матрица elements, Вектор forces, Вектор fixed, double e, double nu) { return решить(points, elements, forces, fixed, e, nu); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить_разреженно(Матрица points,Матрица elements,Вектор forces,Вектор fixed,double e,double nu,double tolerance,int maxIterations){
        int n=points.rows(),d=Math.multiplyExact(n,3);if(points.cols()!=3||elements.cols()!=4||forces.size()!=d||fixed.size()!=d||!(tolerance>0&&tolerance<1)||maxIterations<1)throw new IllegalArgumentException("Размер МКЭ");Физика.положительное(e);if(!(nu>-1&&nu<.5))throw new IllegalArgumentException("Коэффициент Пуассона");
        int[] free=new int[d];int nf=0;for(int i=0;i<d;i++){double f=fixed.get(i);if(f!=0&&f!=1)throw new IllegalArgumentException("Закрепление");Физика.конечное(forces.get(i));free[i]=f==0?nf++:-1;}
        var rows=new ArrayList<TreeMap<Integer,Double>>(nf);for(int i=0;i<nf;i++)rows.add(new TreeMap<>());
        int[] ids=new int[12];double[] pts=new double[12],k=new double[144];for(int t=0;t<elements.rows();t++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<4;i++){int v=index(elements.get(t,i),n);for(int j=0;j<3;j++){pts[i*3+j]=points.get(v,j);ids[3*i+j]=3*v+j;}}elementFlat(pts,e,nu,k);for(int i=0;i<12;i++)if(free[ids[i]]>=0)for(int j=0;j<12;j++)if(free[ids[j]]>=0){double v=.5*k[i*12+j]+.5*k[j*12+i];if(v!=0)rows.get(free[ids[i]]).merge(free[ids[j]],v,Double::sum);}}
        double[] out=new double[d];if(nf==0)return new Вектор(out);int nnz=0;int[] ptr=new int[nf+1];for(int i=0;i<nf;i++){var row=rows.get(i);row.values().removeIf(x->x==0);if(!(row.getOrDefault(i,0.0)>0))throw new ArithmeticException("Не закреплена степень свободы");nnz=Math.addExact(nnz,row.size());ptr[i+1]=nnz;}int[] col=new int[nnz];double[] values=new double[nnz],rhs=new double[nf];int p=0;for(var row:rows)for(var v:row.entrySet()){col[p]=v.getKey();values[p++]=Физика.конечное(v.getValue());}for(int i=0;i<d;i++)if(free[i]>=0)rhs[free[i]]=forces.get(i);
        double[] x=new РазреженнаяМатрица(nf,nf,ptr,col,values).cg(rhs,tolerance,maxIterations);for(int i=0;i<d;i++)if(free[i]>=0)out[i]=x[free[i]];return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solveSparse(Матрица points,Матрица elements,Вектор forces,Вектор fixed,double e,double nu,double tolerance,int maxIterations){return решить_разреженно(points,elements,forces,fixed,e,nu,tolerance,maxIterations);}
}
