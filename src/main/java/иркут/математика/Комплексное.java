package иркут.математика;

import иркут.рантайм.IrkutMetadata;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.математика")
public final class Комплексное {
    private final double re,im;
    public Комплексное(double действительная,double мнимая){re=действительная;im=мнимая;}
    public double действительная(){return re;} public double мнимая(){return im;}
    public double модуль(){return Math.hypot(re,im);} public double аргумент(){return Math.atan2(im,re);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Комплексное сложить(Комплексное b){return new Комплексное(re+b.re,im+b.im);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Комплексное вычесть(Комплексное b){return new Комплексное(re-b.re,im-b.im);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Комплексное умножить(Комплексное b){return new Комплексное(re*b.re-im*b.im,re*b.im+im*b.re);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Комплексное сопряжённое(){return new Комплексное(re,-im);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Комплексное разделить(Комплексное b){double s=Math.max(Math.abs(b.re),Math.abs(b.im));if(s==0)throw new ArithmeticException("Деление на ноль");double r=b.re/s,i=b.im/s,d=r*r+i*i;return new Комплексное((re/s*r+im/s*i)/d,(im/s*r-re/s*i)/d);}

    public double re(){return действительная();}
    public double im(){return мнимая();}
    public double abs(){return модуль();}
    public double arg(){return аргумент();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Комплексное add(иркут.математика.Комплексное b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Комплексное sub(иркут.математика.Комплексное b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Комплексное mul(иркут.математика.Комплексное b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Комплексное conj(){return сопряжённое();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Комплексное div(иркут.математика.Комплексное b){return разделить(b);}
}
