package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УгловыеСвязи {

    private УгловыеСвязи() {}

    public static double угол(Вектор a, Вектор center, Вектор b) {
        if(a.size()!=3||center.size()!=3||b.size()!=3)throw new IllegalArgumentException("3D");Вектор u=a.sub(center).normalize(),v=b.sub(center).normalize();return Math.acos(Math.max(-1,Math.min(1,u.dot(v))));
    }
    public static double angle(Вектор a, Вектор center, Вектор b) { return угол(a, center, b); }
    public static double энергия(Вектор a, Вектор center, Вектор b, double stiffness, double equilibrium) {
        Физика.неотрицательное(stiffness);if(!(equilibrium>=0&&equilibrium<=Math.PI))throw new IllegalArgumentException("Угол");double d=angle(a,center,b)-equilibrium;return Физика.конечное(.5*stiffness*d*d);
    }
    public static double energy(Вектор a, Вектор center, Вектор b, double stiffness, double equilibrium) { return энергия(a, center, b, stiffness, equilibrium); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица силы(Вектор a, Вектор center, Вектор b, double stiffness, double equilibrium) {
        Физика.неотрицательное(stiffness);if(!(equilibrium>=0&&equilibrium<=Math.PI)||a.size()!=3||center.size()!=3||b.size()!=3)throw new IllegalArgumentException("Угол/размер");Вектор x=a.sub(center),y=b.sub(center);double r=Физика.положительное(x.norm()),s=Физика.положительное(y.norm());Вектор u=x.normalize(),v=y.normalize();double c=Math.max(-1,Math.min(1,u.dot(v))),sin=Math.sqrt(Math.max(0,1-c*c));if(sin<1e-12)throw new ArithmeticException("Вырожденный угол");double k=stiffness*(Math.acos(c)-equilibrium)/sin;double[] fa=u.mul(-c).add(v).mul(k/r).data(),fb=v.mul(-c).add(u).mul(k/s).data(),out=new double[9];for(int i=0;i<3;i++){Физика.конечное(fa[i]);Физика.конечное(fb[i]);double fci=-fa[i]-fb[i];Физика.конечное(fci);out[i]=fa[i];out[3+i]=fci;out[6+i]=fb[i];}return new Матрица(3,3,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица forces(Вектор a, Вектор center, Вектор b, double stiffness, double equilibrium) { return силы(a, center, b, stiffness, equilibrium); }
}
