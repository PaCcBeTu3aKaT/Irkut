package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class Угол {
    private final double rad;
    private Угол(double rad){if(!Double.isFinite(rad))throw new IllegalArgumentException("Неконечный угол");this.rad=rad;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Угол из_радиан(double x){return new Угол(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Угол из_градусов(double x){return new Угол(Math.toRadians(x));}
    public double радианы(){return rad;}
    public double градусы(){return Math.toDegrees(rad);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Угол сложить(Угол b){return new Угол(rad+b.rad);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Угол вычесть(Угол b){return new Угол(rad-b.rad);}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Угол fromRad(double x){return из_радиан(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Угол fromDeg(double x){return из_градусов(x);}
    public double rad(){return радианы();}
    public double deg(){return градусы();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Угол add(иркут.математика.Угол b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Угол sub(иркут.математика.Угол b){return вычесть(b);}
}
