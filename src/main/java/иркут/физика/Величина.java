package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
public final class Величина {
    private final double si;private final Размерность dim;private final boolean absoluteTemperature;
    public Величина(double значение_си,Размерность размерность){this(значение_си,размерность,false);}
    Величина(double значение_си,Размерность размерность,boolean абсолютная){if(!Double.isFinite(значение_си))throw new IllegalArgumentException("Неконечная величина");if(абсолютная&&значение_си<0)throw new IllegalArgumentException("Температура ниже абсолютного нуля");si=значение_си;dim=Objects.requireNonNull(размерность);absoluteTemperature=абсолютная;}
    public boolean абсолютная_температура(){return absoluteTemperature;}
    private void линейная(){if(absoluteTemperature)throw new IllegalArgumentException("Абсолютная температура: используйте разность или явное значение в Кельвинах");}
    public double си(){return si;}
    public Размерность размерность(){return dim;}
    public double в(Единица e){check(e.размерность());if(e.абсолютная_температура()!=absoluteTemperature)throw new IllegalArgumentException("Абсолютная температура и разность температур различаются");return e.из_си(si);}
    public double требовать(Размерность d){check(d);return si;}
    private void check(Размерность d){if(!dim.equals(d))throw new IllegalArgumentException("Несовместимые размерности: "+dim+" и "+d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина сложить(Величина b){check(b.dim);if(absoluteTemperature&&b.absoluteTemperature)throw new IllegalArgumentException("Сумма абсолютных температур");return new Величина(si+b.si,dim,absoluteTemperature||b.absoluteTemperature);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина вычесть(Величина b){check(b.dim);if(!absoluteTemperature&&b.absoluteTemperature)throw new IllegalArgumentException("Разность: перепад минус абсолютная температура");return new Величина(si-b.si,dim,absoluteTemperature&&!b.absoluteTemperature);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина умножить(Величина b){линейная();b.линейная();return new Величина(si*b.si,dim.умножить(b.dim));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина разделить(Величина b){линейная();b.линейная();if(b.si==0)throw new ArithmeticException("Деление на ноль");return new Величина(si/b.si,dim.разделить(b.dim));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина умножить(double k){линейная();return new Величина(si*k,dim);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина степень(int n){линейная();return new Величина(Math.pow(si,n),dim.степень(n));}

    public boolean isAbsoluteTemp(){return абсолютная_температура();}
    public double si(){return си();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Размерность dim(){return размерность();}
    public double to(иркут.физика.Единица e){return в(e);}
    public double require(иркут.физика.Размерность d){return требовать(d);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина add(иркут.физика.Величина b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина sub(иркут.физика.Величина b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина mul(иркут.физика.Величина b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина div(иркут.физика.Величина b){return разделить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина mul(double k){return умножить(k);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина pow(int n){return степень(n);}
}
