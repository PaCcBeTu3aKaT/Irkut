package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МолекулярныеСвязи {
    private МолекулярныеСвязи() {}

    private static int index(double x,int n){if(!(x>=0&&x<n&&x==Math.rint(x)))throw new IllegalArgumentException("Индекс связи");return (int)x;}
    private static double computeFlat(double[] p,int n,Матрица bonds,double[] f){if(bonds.cols()!=4)throw new IllegalArgumentException("Размер");for(double x:p)Физика.конечное(x);double energy=0;double[] d=new double[3];for(int b=0;b<bonds.rows();b++){int i=index(bonds.get(b,0),n),j=index(bonds.get(b,1),n);if(i==j)throw new IllegalArgumentException("Самосвязь");double k=Физика.неотрицательное(bonds.get(b,2)),l=Физика.неотрицательное(bonds.get(b,3));double r=0;int oi=i*3,oj=j*3;for(int a=0;a<3;a++){d[a]=Физика.конечное(p[oi+a]-p[oj+a]);r=Math.hypot(r,d[a]);}double dr=r-l;energy+=.5*k*dr*dr;if(f!=null){if(r==0&&k*l!=0)throw new ArithmeticException("Направление силы не определено");if(r!=0)for(int a=0;a<3;a++){double x=-k*dr*(d[a]/r);f[oi+a]+=x;f[oj+a]-=x;}}}return Физика.конечное(energy);}

    public static double энергия(Матрица points, Матрица bonds) { if(points.cols()!=3)throw new IllegalArgumentException("Размер");return computeFlat(points.data(),points.rows(),bonds,null); }
    public static double energy(Матрица points, Матрица bonds) { return энергия(points, bonds); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица силы(Матрица points, Матрица bonds) { if(points.cols()!=3)throw new IllegalArgumentException("Размер");int n=points.rows();double[] f=new double[n*3];computeFlat(points.data(),n,bonds,f);for(double x:f)Физика.конечное(x);return new Матрица(n,3,f); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица forces(Матрица points, Матрица bonds) { return силы(points, bonds); }

    private static void positionsFlat(double[] a,int n,double[] p){for(int i=0;i<n;i++)System.arraycopy(a,i*6,p,i*3,3);}
    private static void combinedFlat(double[] a,int n,double[] p,double[] q,Матрица bonds,double soft,double[] f){positionsFlat(a,n,p);КулоновскаяСистема.forcesFlat(p,q,n,soft,f);computeFlat(p,n,bonds,f);for(double x:f)Физика.конечное(x);}
    private static double[] validateStateFlat(Матрица initial,Вектор masses,Вектор charges){if(initial.cols()!=6||masses.size()!=initial.rows()||charges.size()!=initial.rows())throw new IllegalArgumentException("Размер");for(double m:masses.data())Физика.положительное(m);for(double q:charges.data())Физика.конечное(q);double[] a=initial.data();for(double x:a)Физика.конечное(x);return a;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица верле(Матрица initial,Вектор masses,Вектор charges,Матрица bonds,double softening,double dt,int steps){if(steps<0)throw new IllegalArgumentException("Шаги");Физика.конечное(dt);int n=initial.rows();double[] a=validateStateFlat(initial,masses,charges),q=charges.data(),m=masses.data(),p=new double[n*3],f=new double[n*3];combinedFlat(a,n,p,q,bonds,softening,f);for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mi=m[i];for(int j=0;j<3;j++){a[o+j+3]=Физика.конечное(a[o+j+3]+.5*dt*f[fo+j]/mi);a[o+j]=Физика.конечное(a[o+j]+dt*a[o+j+3]);}}combinedFlat(a,n,p,q,bonds,softening,f);for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mi=m[i];for(int j=0;j<3;j++)a[o+j+3]=Физика.конечное(a[o+j+3]+.5*dt*f[fo+j]/mi);}}return new Матрица(n,6,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица verlet(Матрица initial,Вектор masses,Вектор charges,Матрица bonds,double softening,double dt,int steps){return верле(initial,masses,charges,bonds,softening,dt,steps);}
    public static double полная_энергия(Матрица state,Вектор masses,Вектор charges,Матрица bonds,double softening){int n=state.rows();double[] a=validateStateFlat(state,masses,charges),p=new double[n*3],q=charges.data(),m=masses.data();positionsFlat(a,n,p);double e=КулоновскаяСистема.energyFlat(p,q,n,softening)+computeFlat(p,n,bonds,null);for(int i=0;i<n;i++){int o=i*6;double mi=m[i];for(int j=3;j<6;j++)e+=.5*mi*a[o+j]*a[o+j];}return Физика.конечное(e);}
    public static double totalEnergy(Матрица state,Вектор masses,Вектор charges,Матрица bonds,double softening){return полная_энергия(state,masses,charges,bonds,softening);}


    private static Вектор pointFlat(double[] p,int i){int o=i*3;return new Вектор(new double[]{p[o],p[o+1],p[o+2]});}
    private static double extraFlat(double[] p,int n,Матрица angles,Матрица torsions,double[] f){
        if(angles.cols()!=5||torsions.cols()!=7)throw new IllegalArgumentException("Топология связей");double energy=0;
        for(int i=0;i<angles.rows();i++){double k=Физика.неотрицательное(angles.get(i,3));if(k==0)continue;int[] ids={index(angles.get(i,0),n),index(angles.get(i,1),n),index(angles.get(i,2),n)};if(ids[0]==ids[1]||ids[0]==ids[2]||ids[1]==ids[2])throw new IllegalArgumentException("Самосвязь");Вектор a=pointFlat(p,ids[0]),b=pointFlat(p,ids[1]),c=pointFlat(p,ids[2]);double eq=angles.get(i,4);energy+=УгловыеСвязи.energy(a,b,c,k,eq);if(f!=null){Матрица force=УгловыеСвязи.forces(a,b,c,k,eq);for(int j=0;j<3;j++){int fo=ids[j]*3;for(int q=0;q<3;q++)f[fo+q]+=force.get(j,q);}}}
        for(int i=0;i<torsions.rows();i++){double k=Физика.неотрицательное(torsions.get(i,4));if(k==0)continue;int[] ids={index(torsions.get(i,0),n),index(torsions.get(i,1),n),index(torsions.get(i,2),n),index(torsions.get(i,3),n)};for(int j=0;j<4;j++)for(int q=0;q<j;q++)if(ids[j]==ids[q])throw new IllegalArgumentException("Самосвязь");double order=torsions.get(i,5),phase=torsions.get(i,6);if(!(order>=1&&order<=Integer.MAX_VALUE&&order==Math.rint(order)))throw new IllegalArgumentException("Порядок");Вектор a=pointFlat(p,ids[0]),b=pointFlat(p,ids[1]),c=pointFlat(p,ids[2]),d=pointFlat(p,ids[3]);energy+=ТорсионныеСвязи.energy(a,b,c,d,k,(int)order,phase);if(f!=null){Матрица force=ТорсионныеСвязи.forces(a,b,c,d,k,(int)order,phase);for(int j=0;j<4;j++){int fo=ids[j]*3;for(int q=0;q<3;q++)f[fo+q]+=force.get(j,q);}}}
        return Физика.конечное(energy);
    }
    private static void combinedFullFlat(double[] a,int n,double[] p,double[] q,Матрица bonds,Матрица angles,Матрица torsions,double soft,double[] f){combinedFlat(a,n,p,q,bonds,soft,f);extraFlat(p,n,angles,torsions,f);for(double x:f)Физика.конечное(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица верле_полный(Матрица initial,Вектор masses,Вектор charges,Матрица bonds,Матрица angles,Матрица torsions,double softening,double dt,int steps){if(steps<0)throw new IllegalArgumentException("Шаги");Физика.конечное(dt);int n=initial.rows();double[] a=validateStateFlat(initial,masses,charges),q=charges.data(),m=masses.data(),p=new double[n*3],f=new double[n*3];combinedFullFlat(a,n,p,q,bonds,angles,torsions,softening,f);for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mi=m[i];for(int j=0;j<3;j++){a[o+j+3]=Физика.конечное(a[o+j+3]+.5*dt*f[fo+j]/mi);a[o+j]=Физика.конечное(a[o+j]+dt*a[o+j+3]);}}combinedFullFlat(a,n,p,q,bonds,angles,torsions,softening,f);for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mi=m[i];for(int j=0;j<3;j++)a[o+j+3]=Физика.конечное(a[o+j+3]+.5*dt*f[fo+j]/mi);}}return new Матрица(n,6,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица verletFull(Матрица initial,Вектор masses,Вектор charges,Матрица bonds,Матрица angles,Матрица torsions,double softening,double dt,int steps){return верле_полный(initial,masses,charges,bonds,angles,torsions,softening,dt,steps);}
    public static double полная_энергия_связей(Матрица state,Вектор masses,Вектор charges,Матрица bonds,Матрица angles,Матрица torsions,double softening){double e=totalEnergy(state,masses,charges,bonds,softening);int n=state.rows();double[] a=state.data(),p=new double[n*3];positionsFlat(a,n,p);return Физика.конечное(e+extraFlat(p,n,angles,torsions,null));}
    public static double bondedEnergy(Матрица state,Вектор masses,Вектор charges,Матрица bonds,Матрица angles,Матрица torsions,double softening){return полная_энергия_связей(state,masses,charges,bonds,angles,torsions,softening);}
}
