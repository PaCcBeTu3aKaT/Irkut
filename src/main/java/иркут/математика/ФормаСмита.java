package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ФормаСмита {

    private ФормаСмита() {}
    static BigInteger[][] integer(Матрица a){BigInteger[][] b=new BigInteger[a.rows()][a.cols()];for(int i=0;i<a.rows();i++)for(int j=0;j<a.cols();j++){double v=a.get(i,j);if(!Double.isFinite(v)||v!=Math.rint(v)||Math.abs(v)>9007199254740991d)throw new IllegalArgumentException("Точный целый коэффициент");b[i][j]=BigInteger.valueOf((long)v);}return b;}
    static String format(BigInteger[] a){StringJoiner s=new StringJoiner(",");for(var v:a)s.add(v.toString());return s.toString();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String диагональ(Матрица a) {
        return format(Топология.smith(integer(a),a.cols()));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String diagonal(Матрица a) { return диагональ(a); }
}
