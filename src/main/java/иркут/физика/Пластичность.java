package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class Пластичность {
    private Пластичность() {}
    private static double mises(double[] s){double mean=s[0]/3+s[1]/3+s[2]/3;double a=0;for(int i=0;i<6;i++)a=Math.hypot(a,(i<3?s[i]-mean:Math.sqrt(2)*s[i]));return Физика.конечное(Math.sqrt(1.5)*a);}
    public static double мизес(Вектор stress) {
        if(stress.size()!=6)throw new IllegalArgumentException("Тензор напряжений");return mises(stress.data());
    }
    public static double vonMises(Вектор stress) { return мизес(stress); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор радиальный_возврат(Вектор stress, Вектор strainIncrement, double young, double poisson, double yieldStress, double hardening, double equivalentPlasticStrain) {
        if(stress.size()!=6||strainIncrement.size()!=6||!(poisson>-1&&poisson<.5))throw new IllegalArgumentException("Параметры J2");Физика.положительное(young);Физика.неотрицательное(yieldStress);Физика.неотрицательное(hardening);Физика.неотрицательное(equivalentPlasticStrain);double g=young/(2*(1+poisson)),k=young/(3*(1-2*poisson));double[] s=stress.data(),de=strainIncrement.data();double tr=de[0]+de[1]+de[2];for(int i=0;i<6;i++)s[i]=Физика.конечное(s[i]+2*g*(de[i]-(i<3?tr/3:0))+(i<3?k*tr:0));double q=mises(s),y=Физика.конечное(yieldStress+hardening*equivalentPlasticStrain),dp=0;if(q>y){dp=(q-y)/(3*g+hardening);double mean=s[0]/3+s[1]/3+s[2]/3,factor=1-3*g*dp/q;for(int i=0;i<6;i++)s[i]=(i<3?mean:0)+factor*(s[i]-(i<3?mean:0));}double[] out=Arrays.copyOf(s,7);out[6]=Физика.конечное(equivalentPlasticStrain+dp);return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор radialReturn(Вектор stress, Вектор strainIncrement, double young, double poisson, double yieldStress, double hardening, double equivalentPlasticStrain) { return радиальный_возврат(stress, strainIncrement, young, poisson, yieldStress, hardening, equivalentPlasticStrain); }

}
