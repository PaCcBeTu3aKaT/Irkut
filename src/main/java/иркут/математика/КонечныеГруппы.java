package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class КонечныеГруппы {
    private КонечныеГруппы() {}
    private static int idx(double x,int n){if(!(x>=0&&x<n&&x==Math.rint(x)))throw new IllegalArgumentException("Индекс группы");return (int)x;}
    private static int[][] table(Матрица m){int n=m.rows();if(n!=m.cols())throw new IllegalArgumentException("Таблица Кэли");int[][] a=new int[n][n];for(int i=0;i<n;i++)for(int j=0;j<n;j++)a[i][j]=idx(m.get(i,j),n);return a;}
    private static int identity(int[][] a){int n=a.length;for(int e=0;e<n;e++){boolean ok=true;for(int i=0;i<n;i++)if(a[e][i]!=i||a[i][e]!=i){ok=false;break;}if(ok)return e;}return -1;}
    private static int[] inv(int[][] a,int e){int[] inv=new int[a.length];for(int i=0;i<a.length;i++){inv[i]=-1;for(int j=0;j<a.length;j++)if(a[i][j]==e&&a[j][i]==e){inv[i]=j;break;}if(inv[i]<0)return null;}return inv;}
    private static int[] check(int[][] a){int e=identity(a);if(e<0)return null;int[] inv=inv(a,e);if(inv==null)return null;for(int i=0;i<a.length;i++)for(int j=0;j<a.length;j++)for(int k=0;k<a.length;k++)if(a[a[i][j]][k]!=a[i][a[j][k]])return null;return inv;}
    public static boolean проверить(Матрица m) {
        return check(table(m))!=null;
    }
    public static boolean validate(Матрица m) { return проверить(m); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор порождённая(Матрица m, Вектор generators) {
        int[][] a=table(m);if(check(a)==null)throw new IllegalArgumentException("Не группа");int n=a.length;boolean[] seen=new boolean[n];int[] queue=new int[n];int count=1;queue[0]=identity(a);seen[queue[0]]=true;int[] g=new int[generators.size()];for(int i=0;i<g.length;i++)g[i]=idx(generators.get(i),n);for(int i=0;i<count;i++)for(int v:g){int j=a[queue[i]][v];if(!seen[j]){seen[j]=true;queue[count++]=j;}}double[] r=new double[count];for(int i=0,j=0;i<n;i++)if(seen[i])r[j++]=i;return new Вектор(r);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор generated(Матрица m, Вектор generators) { return порождённая(m, generators); }
    public static boolean нормальная(Матрица m, Вектор subgroup) {
        int[][] a=table(m);int[] inv=check(a);if(inv==null)throw new IllegalArgumentException("Не группа");int n=a.length;boolean[] s=new boolean[n];for(double x:subgroup.data())s[idx(x,n)]=true;if(!s[identity(a)])return false;for(int i=0;i<n;i++)if(s[i])for(int j=0;j<n;j++){if(s[j]&&!s[a[i][j]])return false;if(!s[a[a[j][i]][inv[j]]])return false;}return true;
    }
    public static boolean isNormal(Матрица m, Вектор subgroup) { return нормальная(m, subgroup); }

}
