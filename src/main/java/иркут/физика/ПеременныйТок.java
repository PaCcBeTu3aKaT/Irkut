package иркут.физика;

import иркут.математика.Комплексное;
import иркут.рантайм.IrkutMetadata;

public final class ПеременныйТок {
    private ПеременныйТок(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное импеданс(double R,double L,double C,double частота){double w=2*Math.PI*Физика.положительное(частота);return new Комплексное(Физика.неотрицательное(R),Физика.конечное(w*Физика.неотрицательное(L)-1/(w*Физика.положительное(C))));}
    public static double резонанс(double L,double C){return 1/(2*Math.PI*Math.sqrt(Физика.положительное(L))*Math.sqrt(Физика.положительное(C)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное ток(Комплексное U,Комплексное Z){return U.div(Z);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное мощность(Комплексное U,Комплексное I){return U.mul(I.conj());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное impedance(double R,double L,double C,double f){return импеданс(R,L,C,f);}
    public static double resonance(double L,double C){return резонанс(L,C);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное current(Комплексное U,Комплексное Z){return ток(U,Z);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Комплексное power(Комплексное U,Комплексное I){return мощность(U,I);}
}
