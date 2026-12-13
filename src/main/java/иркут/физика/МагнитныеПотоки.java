package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МагнитныеПотоки {
    private МагнитныеПотоки() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор step(Вектор flux, Матрица faces, Матрица cells, Вектор emf, double dt) { return new Вектор(иркут.наука.внутреннее.ТопологияCT.createFlat(faces.data(),faces.rows(),faces.cols(),cells.data(),cells.rows()).step(flux.data(),emf.data(),dt)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор шаг(Вектор flux, Матрица faces, Матрица cells, Вектор emf, double dt) { return step(flux, faces, cells, emf, dt); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор divergence(Вектор flux, Матрица cells) { if(cells.cols()!=flux.size())throw new IllegalArgumentException();double[] out=new double[cells.rows()];for(int i=0;i<out.length;i++)for(int j=0;j<flux.size();j++)out[i]+=cells.get(i,j)*flux.get(j);return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор дивергенция(Вектор flux, Матрица cells) { return divergence(flux, cells); }
}
