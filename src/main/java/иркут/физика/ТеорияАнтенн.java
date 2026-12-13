package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТеорияАнтенн {
    private ТеорияАнтенн() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор фактор_решётки(Матрица positions, Матрица weights, Вектор direction, double waveNumber) { require(positions.cols()==3&&weights.cols()==2&&weights.rows()==positions.rows()&&direction.size()==3);finite(positions.data());finite(weights.data());finite(direction.data());finite(waveNumber);require(Math.abs(direction.norm()-1)<=1e-10&&waveNumber>=0);double r=0,v=0;for(int i=0;i<positions.rows();i++){double a=0;for(int j=0;j<3;j++)a+=positions.get(i,j)*direction.get(j);double c=Math.cos(waveNumber*a),s=Math.sin(waveNumber*a);r+=weights.get(i,0)*c-weights.get(i,1)*s;v+=weights.get(i,0)*s+weights.get(i,1)*c;}return new Вектор(new double[]{r,v}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор arrayFactor(Матрица positions, Матрица weights, Вектор direction, double waveNumber) { return фактор_решётки(positions, weights, direction, waveNumber); }
    public static double диполь(double theta) { finite(theta);require(theta>=0&&theta<=Math.PI);double s=Math.sin(theta);if(s<1e-8)return 0;double f=Math.cos(Math.PI/2*Math.cos(theta))/s;return f*f; }
    public static double halfWaveDipole(double theta) { return диполь(theta); }
}
