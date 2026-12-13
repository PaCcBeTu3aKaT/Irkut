package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class Категории {
    private Категории() {}
    private static int index(double x,int n){if(x!=(int)x||x<0||x>=n)throw new IllegalArgumentException("Индекс морфизма");return (int)x;}

    public static boolean проверить(Матрица arrows, Вектор identities, Матрица composition) {
        int n=arrows.rows(), objects=identities.size();
        if(arrows.cols()!=2||composition.rows()!=n||composition.cols()!=n)throw new IllegalArgumentException("Размер таблиц");
        int[] from=new int[n],to=new int[n],id=new int[objects];int[][] c=new int[n][n];
        for(int i=0;i<n;i++){from[i]=index(arrows.get(i,0),objects);to[i]=index(arrows.get(i,1),objects);}
        for(int i=0;i<objects;i++){id[i]=index(identities.get(i),n);if(from[id[i]]!=i||to[id[i]]!=i)return false;}
        for(int a=0;a<n;a++)for(int b=0;b<n;b++){double v=composition.get(a,b);if(to[a]!=from[b]){if(v!=-1)return false;c[a][b]=-1;}else{int k=index(v,n);if(from[k]!=from[a]||to[k]!=to[b])return false;c[a][b]=k;}}
        for(int a=0;a<n;a++){if(c[id[from[a]]][a]!=a||c[a][id[to[a]]]!=a)return false;for(int b=0;b<n;b++)if(c[a][b]>=0)for(int d=0;d<n;d++)if(c[b][d]>=0&&c[c[a][b]][d]!=c[a][c[b][d]])return false;}
        return true;
    }
    public static boolean validate(Матрица arrows, Вектор identities, Матрица composition) { return проверить(arrows, identities, composition); }
}
