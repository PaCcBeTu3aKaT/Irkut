package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КолебанияРешётки {

    private КолебанияРешётки() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор частоты(int cells, double massA, double massB, double stiffness) {
        if(cells<1)throw new IllegalArgumentException("Ячейки");Физика.положительное(massA);Физика.положительное(massB);Физика.неотрицательное(stiffness);double a=stiffness/massA,b=stiffness/massB,sum=a+b;double[] f=new double[Math.multiplyExact(2,cells)];for(int i=0;i<cells;i++){double s=Math.sin(Math.PI*i/cells),disc=Math.hypot(a-b,2*Math.sqrt(a)*Math.sqrt(b)*Math.cos(Math.PI*i/cells));double hi=sum+disc;double lo=hi==0?0:4*(a/hi)*b*s*s;f[2*i]=Физика.конечное(Math.sqrt(Math.max(0,lo)));f[2*i+1]=Физика.конечное(Math.sqrt(hi));}return new Вектор(f);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор frequencies(int cells, double massA, double massB, double stiffness) { return частоты(cells, massA, massB, stiffness); }
}
