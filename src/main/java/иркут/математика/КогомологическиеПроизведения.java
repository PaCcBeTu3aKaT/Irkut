package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КогомологическиеПроизведения {

    private КогомологическиеПроизведения() {}
    private static List<Integer> row(Матрица m,int i){var v=new ArrayList<Integer>();for(int j=0;j<m.cols();j++){double x=m.get(i,j);if(x<0||x>Integer.MAX_VALUE||x!=(int)x||j>0&&x<=v.get(j-1))throw new IllegalArgumentException("Упорядоченный симплекс");v.add((int)x);}return v;}
    private static Map<List<Integer>,Integer> index(Матрица m,Вектор v,int p){var a=new HashMap<List<Integer>,Integer>();for(int i=0;i<m.rows();i++)if(a.put(row(m,i),МодульнаяАлгебра.residue(v.get(i),p))!=null)throw new IllegalArgumentException("Повтор симплекса");return a;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор чашечное(Матрица leftFaces, Вектор left, Матрица rightFaces, Вектор right, Матрица simplices, int p) {
        МодульнаяАлгебра.prime(p);if(leftFaces.rows()!=left.size()||rightFaces.rows()!=right.size()||simplices.cols()!=leftFaces.cols()+rightFaces.cols()-1)throw new IllegalArgumentException("Размер коцепей");var a=index(leftFaces,left,p);var b=index(rightFaces,right,p);double[] result=new double[simplices.rows()];for(int i=0;i<result.length;i++){var s=row(simplices,i);var x=a.get(s.subList(0,leftFaces.cols()));var y=b.get(s.subList(leftFaces.cols()-1,s.size()));if(x==null||y==null)throw new IllegalArgumentException("Нет грани");result[i]=(long)x*y%p;}return new Вектор(result);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор cup(Матрица leftFaces, Вектор left, Матрица rightFaces, Вектор right, Матрица simplices, int p) { return чашечное(leftFaces, left, rightFaces, right, simplices, p); }
}
