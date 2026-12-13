package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ПараметрыГинзбургаЛандау {
    private ПараметрыГинзбургаЛандау(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор параметры(double alpha, double beta, double stiffness, double magnetic){Ядро.require(alpha<0&&beta>0&&stiffness>0&&magnetic>0);Ядро.finite(alpha,beta,stiffness,magnetic);double density=-alpha/beta,xi=Math.sqrt(-stiffness/alpha),lambda=Math.sqrt(magnetic/(2*stiffness*density));return new Вектор(new double[]{Math.sqrt(density),xi,lambda,lambda/xi});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор parameters(double alpha, double beta, double stiffness, double magnetic){return параметры(alpha, beta, stiffness, magnetic);}
}
