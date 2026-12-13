package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class АлгоритмБеллманаФорда {
    private АлгоритмБеллманаФорда() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор расстояния(int vertices, Матрица edges, int source) {
        require(vertices>=1&&source>=0&&source<vertices&&edges.cols()==3);finite(edges.data());double[] d=new double[vertices];Arrays.fill(d,Double.POSITIVE_INFINITY);d[source]=0;for(int i=0;i<edges.rows();i++)for(int k=0;k<2;k++){double a=edges.get(i,k);require(a>=0&&a<vertices&&a==Math.rint(a));}for(int pass=0;pass<vertices;pass++){boolean changed=false;for(int i=0;i<edges.rows();i++){int u=(int)edges.get(i,0),v=(int)edges.get(i,1);if(!Double.isFinite(d[u]))continue;double z=d[u]+edges.get(i,2);if(!Double.isFinite(z))throw new ArithmeticException("Переполнение расстояния");if(z<d[v]){if(pass==vertices-1)throw new ArithmeticException("Отрицательный цикл");d[v]=z;changed=true;}}if(!changed)break;}return new Вектор(d);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор distances(int vertices, Матрица edges, int source) { return расстояния(vertices, edges, source); }

}
