package иркут.физика;
import java.util.Arrays;
public final class Размерность {
    private final int[] e;
    public Размерность(int м,int кг,int с,int А,int К,int моль,int кд){e=new int[]{м,кг,с,А,К,моль,кд};}
    private Размерность(int[] e){this.e=e;}
    public static final Размерность БЕЗРАЗМЕРНАЯ=new Размерность(0,0,0,0,0,0,0), ДЛИНА=new Размерность(1,0,0,0,0,0,0), МАССА=new Размерность(0,1,0,0,0,0,0), ВРЕМЯ=new Размерность(0,0,1,0,0,0,0), ТОК=new Размерность(0,0,0,1,0,0,0), ТЕМПЕРАТУРА=new Размерность(0,0,0,0,1,0,0), КОЛИЧЕСТВО=new Размерность(0,0,0,0,0,1,0), СКОРОСТЬ=new Размерность(1,0,-1,0,0,0,0), УСКОРЕНИЕ=new Размерность(1,0,-2,0,0,0,0), СИЛА=new Размерность(1,1,-2,0,0,0,0), ЭНЕРГИЯ=new Размерность(2,1,-2,0,0,0,0), ДАВЛЕНИЕ=new Размерность(-1,1,-2,0,0,0,0), МОЩНОСТЬ=new Размерность(2,1,-3,0,0,0,0);
    public Размерность умножить(Размерность b){int[] r=new int[7];for(int i=0;i<7;i++)r[i]=Math.addExact(e[i],b.e[i]);return new Размерность(r);}
    public Размерность разделить(Размерность b){int[] r=new int[7];for(int i=0;i<7;i++)r[i]=Math.subtractExact(e[i],b.e[i]);return new Размерность(r);}
    public Размерность степень(int n){int[] r=new int[7];for(int i=0;i<7;i++)r[i]=Math.multiplyExact(e[i],n);return new Размерность(r);}
    @Override public boolean equals(Object b){return b instanceof Размерность d&&Arrays.equals(e,d.e);}
    @Override public int hashCode(){return Arrays.hashCode(e);}
    @Override public String toString(){return Arrays.toString(e);}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Размерность mul(иркут.физика.Размерность b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Размерность div(иркут.физика.Размерность b){return разделить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.физика.Размерность pow(int n){return степень(n);}

    public static final Размерность DIMLESS=БЕЗРАЗМЕРНАЯ;
    public static final Размерность LENGTH=ДЛИНА;
    public static final Размерность MASS=МАССА;
    public static final Размерность TIME=ВРЕМЯ;
    public static final Размерность CURRENT=ТОК;
    public static final Размерность TEMP=ТЕМПЕРАТУРА;
    public static final Размерность AMOUNT=КОЛИЧЕСТВО;
    public static final Размерность SPEED=СКОРОСТЬ;
    public static final Размерность ACCEL=УСКОРЕНИЕ;
    public static final Размерность FORCE=СИЛА;
    public static final Размерность ENERGY=ЭНЕРГИЯ;
    public static final Размерность PRESSURE=ДАВЛЕНИЕ;
    public static final Размерность POWER=МОЩНОСТЬ;
}
