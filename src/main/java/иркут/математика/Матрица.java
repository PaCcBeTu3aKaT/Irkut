package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
public final class Матрица {
    private final int r,c;private final double[] a;
    Матрица(int строки,int столбцы,double[] значения,boolean trusted){r=строки;c=столбцы;a=значения;}
    double[] raw(){return a;}
    public Матрица(int строки,int столбцы,double[] значения){if(строки<=0||столбцы<=0||Math.multiplyExact(строки,столбцы)!=значения.length)throw new IllegalArgumentException("Размер матрицы");r=строки;c=столбцы;a=значения.clone();}
    public Матрица(иркут.коллекции.Список строки){Матрица m=из_списка(строки);r=m.r;c=m.c;a=m.a;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица из_строк(double[][] v){if(v.length==0||v[0].length==0)throw new IllegalArgumentException();int c=v[0].length;double[] a=new double[Math.multiplyExact(v.length,c)];for(int i=0;i<v.length;i++){if(v[i].length!=c)throw new IllegalArgumentException("Неровные строки");System.arraycopy(v[i],0,a,i*c,c);}return new Матрица(v.length,c,a,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица из_списка(иркут.коллекции.Список строки){
        if(строки.пустой())throw new IllegalArgumentException("Пустая матрица");
        if(!(строки.получить(0) instanceof иркут.коллекции.Список first)||first.пустой())throw new IllegalArgumentException("Пустая строка");
        int c=first.размер(),r=строки.размер();double[] v=new double[Math.multiplyExact(r,c)];
        for(int i=0;i<r;i++){if(!(строки.получить(i) instanceof иркут.коллекции.Список row)||row.размер()!=c)throw new IllegalArgumentException("Неровные строки");for(int j=0;j<c;j++){if(!(row.получить(j) instanceof Number n))throw new IllegalArgumentException("Элемент матрицы должен быть числом");v[i*c+j]=n.doubleValue();}}
        return new Матрица(r,c,v,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица матрица2(double a,double b,double c,double d){return new Матрица(2,2,new double[]{a,b,c,d},true);}
    public int строки(){return r;}public int столбцы(){return c;}
    public double получить(int i,int j){Objects.checkIndex(i,r);Objects.checkIndex(j,c);return a[i*c+j];}
    public double[] данные(){return a.clone();}
    public double[][] строки_данных(){double[][] v=new double[r][c];for(int i=0;i<r;i++)System.arraycopy(a,i*c,v[i],0,c);return v;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица сложить(Матрица b){return combine(b,1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица вычесть(Матрица b){return combine(b,-1);}
    private Матрица combine(Матрица b,double k){if(r!=b.r||c!=b.c)throw new IllegalArgumentException("Размерности");double[] v=new double[a.length];иркут.наука.внутреннее.Ядро.addScaledInto(a,k,b.a,v);return new Матрица(r,c,v,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица умножить(double k){double[] v=new double[a.length];for(int i=0;i<v.length;i++)v[i]=k*a[i];return new Матрица(r,c,v,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица умножить(Матрица b){if(c!=b.r)throw new IllegalArgumentException("Размерности");return new Матрица(r,b.c,иркут.наука.внутреннее.Ядро.multiply(r,c,b.c,a,b.a),true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Матрица транспонировать(){double[] v=new double[a.length];for(int i=0;i<r;i++)for(int j=0;j<c;j++)v[j*r+i]=a[i*c+j];return new Матрица(c,r,v,true);}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица ofRows(double[][] v){return из_строк(v);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица ofList(иркут.коллекции.Список строки){return из_списка(строки);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица mat2(double a, double b, double c, double d){return матрица2(a,b,c,d);}
    public int rows(){return строки();}
    public int cols(){return столбцы();}
    public double get(int i, int j){return получить(i,j);}
    public double[] data(){return данные();}
    public double[][] rowData(){return строки_данных();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица add(иркут.математика.Матрица b){return сложить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица sub(иркут.математика.Матрица b){return вычесть(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица mul(double k){return умножить(k);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица mul(иркут.математика.Матрица b){return умножить(b);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Матрица T(){return транспонировать();}
}
