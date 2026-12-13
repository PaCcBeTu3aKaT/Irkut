package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
public final class Единица {
    private final String знак;private final Размерность dim;private final double factor,offset;private final boolean absoluteTemperature;
    public Единица(String знак,Размерность dim,double factor){this(знак,dim,factor,0,false);}
    public Единица(String знак,Размерность dim,double factor,double offset){this(знак,dim,factor,offset,true);}
    private Единица(String знак,Размерность dim,double factor,double offset,boolean absolute){if(absolute&&!Размерность.ТЕМПЕРАТУРА.equals(dim))throw new IllegalArgumentException("Смещение только для абсолютной температуры");this.absoluteTemperature=absolute;if(!(factor>0&&Double.isFinite(factor)&&Double.isFinite(offset)))throw new IllegalArgumentException();this.знак=Objects.requireNonNull(знак);this.dim=Objects.requireNonNull(dim);this.factor=factor;this.offset=offset;}
    public boolean абсолютная_температура(){return absoluteTemperature;}
    public Размерность размерность(){return dim;}
    public double в_си(double x){return x*factor+offset;}
    public double из_си(double x){return (x-offset)/factor;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Величина значение(double x){return new Величина(в_си(x),dim,absoluteTemperature);}
    @Override public String toString(){return знак;}

    public boolean isAbsoluteTemp(){return абсолютная_температура();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Размерность dim(){return размерность();}
    public double toSI(double x){return в_си(x);}
    public double fromSI(double x){return из_си(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Величина value(double x){return значение(x);}
}
