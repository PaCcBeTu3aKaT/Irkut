package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.Матрица;
import иркут.математика.Вектор;

public final class УпругаяСреда {
    private УпругаяСреда() {}
    private static void check(double e,double nu){Физика.положительное(e);if(!(nu>-1&&nu<.5))throw new IllegalArgumentException("Коэффициент Пуассона вне области устойчивости");}
    private static void symmetric(Матрица a){if(a.rows()!=3||a.cols()!=3)throw new IllegalArgumentException("Тензор 3x3");for(int i=0;i<3;i++)for(int j=0;j<3;j++)if(!Double.isFinite(a.get(i,j))||a.get(i,j)!=a.get(j,i))throw new IllegalArgumentException("Симметричный конечный тензор");}
    public static double модуль_сдвига(double e, double nu) {
        check(e,nu);return Физика.конечное(e/(2*(1+nu)));
    }
    public static double shearModulus(double e, double nu) { return модуль_сдвига(e, nu); }
    public static double объёмный_модуль(double e, double nu) {
        check(e,nu);return Физика.конечное(e/(3*(1-2*nu)));
    }
    public static double bulkModulus(double e, double nu) { return объёмный_модуль(e, nu); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица напряжение(Матрица strain, double e, double nu, double alpha, double deltaT) {
        symmetric(strain);double thermal=Физика.конечное(Физика.конечное(alpha)*Физика.конечное(deltaT)),mu=модуль_сдвига(e,nu),lambda=объёмный_модуль(e,nu)-2*mu/3;double tr=strain.get(0,0)+strain.get(1,1)+strain.get(2,2)-3*thermal;double[] out=new double[9];for(int i=0;i<3;i++)for(int j=0;j<3;j++)out[i*3+j]=Физика.конечное(2*mu*(strain.get(i,j)-(i==j?thermal:0))+(i==j?lambda*tr:0));return new Матрица(3,3,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица stress(Матрица strain, double e, double nu, double alpha, double deltaT) { return напряжение(strain, e, nu, alpha, deltaT); }
    public static double плотность_энергии(Матрица strain, double e, double nu, double alpha, double deltaT) {
        Матрица s=напряжение(strain,e,nu,alpha,deltaT);double sum=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++)sum+=.5*s.get(i,j)*(strain.get(i,j)-(i==j?alpha*deltaT:0));return Физика.конечное(sum);
    }
    public static double energyDensity(Матрица strain, double e, double nu, double alpha, double deltaT) { return плотность_энергии(strain, e, nu, alpha, deltaT); }
}
