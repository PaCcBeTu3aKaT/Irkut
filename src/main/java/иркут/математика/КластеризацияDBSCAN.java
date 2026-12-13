package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КластеризацияDBSCAN {
    private КластеризацияDBSCAN() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор кластеры(Матрица data, double radius, int minPoints) {
        finite(radius);require(radius>0&&minPoints>=1);int n=data.rows();double[] x=data.data(),labels=new double[n];finite(x);Arrays.fill(labels,-2);int cid=0;boolean[] queued=new boolean[n];for(int i=0;i<n;i++){if(labels[i]!=-2)continue;int[] near=neighbors(data,i,radius);if(near.length<minPoints){labels[i]=-1;continue;}Arrays.fill(queued,false);ArrayDeque<Integer> q=new ArrayDeque<>();labels[i]=cid;for(int j:near)if(j!=i){q.add(j);queued[j]=true;}while(!q.isEmpty()){int j=q.remove();if(labels[j]==-1)labels[j]=cid;if(labels[j]!=-2)continue;labels[j]=cid;int[] ns=neighbors(data,j,radius);if(ns.length>=minPoints)for(int z:ns)if(!queued[z]&&labels[z]<0){q.add(z);queued[z]=true;}}cid++;}return new Вектор(labels);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор cluster(Матрица data, double radius, int minPoints) { return кластеры(data, radius, minPoints); }
    private static int[] neighbors(Матрица data,int i,double r){int[] a=new int[data.rows()];int n=0;for(int j=0;j<data.rows();j++){double d=0;for(int k=0;k<data.cols();k++)d=Math.hypot(d,data.get(i,k)-data.get(j,k));if(d<=r)a[n++]=j;}return Arrays.copyOf(a,n);}

}
