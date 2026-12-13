package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class Функторы {
    private Функторы() {}
    private static int idx(double x,int n){if(x<0||x>=n||x!=Math.rint(x))throw new IllegalArgumentException("Индекс");return (int)x;}

    public static boolean проверить(Матрица a, Вектор ai, Матрица ac, Матрица b, Вектор bi, Матрица bc, Вектор objects, Вектор arrows) {
        if(!Категории.validate(a,ai,ac)||!Категории.validate(b,bi,bc))return false;
        if(objects.size()!=ai.size()||arrows.size()!=a.rows())throw new IllegalArgumentException("Размер отображения");
        int[] o=new int[objects.size()],m=new int[arrows.size()];for(int i=0;i<o.length;i++)o[i]=idx(objects.get(i),bi.size());for(int i=0;i<m.length;i++)m[i]=idx(arrows.get(i),b.rows());
        for(int i=0;i<o.length;i++)if(m[idx(ai.get(i),m.length)]!=idx(bi.get(o[i]),b.rows()))return false;
        for(int i=0;i<m.length;i++){if(b.get(m[i],0)!=o[idx(a.get(i,0),o.length)]||b.get(m[i],1)!=o[idx(a.get(i,1),o.length)])return false;for(int j=0;j<m.length;j++)if(ac.get(i,j)>=0&&bc.get(m[i],m[j])!=m[idx(ac.get(i,j),m.length)])return false;}return true;
    }
    public static boolean validate(Матрица a, Вектор ai, Матрица ac, Матрица b, Вектор bi, Матрица bc, Вектор objects, Вектор arrows) { return проверить(a, ai, ac, b, bi, bc, objects, arrows); }
}
