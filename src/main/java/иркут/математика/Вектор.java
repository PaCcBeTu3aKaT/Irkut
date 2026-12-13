package иркут.математика;

public final class Вектор {
    private final double[] a;
    Вектор(double[] a, boolean trusted){this.a=a;}
    double[] raw(){return a;}
    public Вектор(double[] a){if(a.length==0)throw new IllegalArgumentException("Пустой вектор");this.a=a.clone();}
    public int размер(){return a.length;}
    public double получить(int i){return a[i];}
    public double[] данные(){return a.clone();}
    private void check(Вектор b){if(a.length!=b.a.length)throw new IllegalArgumentException("Размерность вектора");}
    public Вектор сложить(Вектор b){check(b);double[] r=new double[a.length];иркут.наука.внутреннее.Ядро.addScaledInto(a,1,b.a,r);return new Вектор(r,true);}
    public Вектор вычесть(Вектор b){check(b);double[] r=new double[a.length];иркут.наука.внутреннее.Ядро.addScaledInto(a,-1,b.a,r);return new Вектор(r,true);}
    public Вектор умножить(double k){double[] r=new double[a.length];for(int i=0;i<r.length;i++)r[i]=k*a[i];return new Вектор(r,true);}
    public double скалярное(Вектор b){check(b);return иркут.наука.внутреннее.Ядро.dot(a,b.a);}
    public double длина(){return иркут.наука.внутреннее.Ядро.norm(a);}
    public Вектор нормализовать(){double scale=0;for(double x:a){if(!Double.isFinite(x))throw new ArithmeticException("Нельзя нормализовать вектор");scale=Math.max(scale,Math.abs(x));}if(scale==0)throw new ArithmeticException("Нельзя нормализовать вектор");double[] r=a.clone();for(int i=0;i<r.length;i++)r[i]/=scale;double n=иркут.наука.внутреннее.Ядро.norm(r);for(int i=0;i<r.length;i++)r[i]/=n;return new Вектор(r,true);}

    public int size(){return размер();}
    public double get(int i){return получить(i);}
    public double[] data(){return данные();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор add(иркут.математика.Вектор b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор sub(иркут.математика.Вектор b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор mul(double k){return умножить(k);}
    public double dot(иркут.математика.Вектор b){return скалярное(b);}
    public double norm(){return длина();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Вектор normalize(){return нормализовать();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор из_списка(иркут.коллекции.Список<?> values){double[] a=new double[values.размер()];for(int i=0;i<a.length;i++){if(!(values.получить(i) instanceof Number v))throw new IllegalArgumentException("Элемент вектора должен быть числом");a[i]=v.doubleValue();}return new Вектор(a);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ofList(иркут.коллекции.Список<?> values){return из_списка(values);}
}
