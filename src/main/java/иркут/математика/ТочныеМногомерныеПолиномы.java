package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТочныеМногомерныеПолиномы {
    private ТочныеМногомерныеПолиномы() {}

    record Q(BigInteger a, BigInteger b) {
        Q {if(b.signum()==0)throw new ArithmeticException("Нулевой знаменатель");BigInteger g=a.gcd(b);if(b.signum()<0)g=g.negate();a=a.divide(g);b=b.divide(g);}
        Q add(Q x){return new Q(a.multiply(x.b).add(x.a.multiply(b)),b.multiply(x.b));}
        Q mul(Q x){return new Q(a.multiply(x.a),b.multiply(x.b));}
        Q div(Q x){return new Q(a.multiply(x.b),b.multiply(x.a));}
        Q neg(){return new Q(a.negate(),b);}
        boolean zero(){return a.signum()==0;}
        public String toString(){return b.equals(BigInteger.ONE)?a.toString():a+"/"+b;}
    }
    static final Q ONE=new Q(BigInteger.ONE,BigInteger.ONE);
    static Q q(String s){String[] a=s.trim().split("/",-1);if(a.length>2)throw new IllegalArgumentException("Дробь");return new Q(new BigInteger(a[0]),a.length==1?BigInteger.ONE:new BigInteger(a[1]));}
    static final Comparator<List<Integer>> ORDER=(a,b)->{for(int i=0;i<a.size();i++){int c=Integer.compare(a.get(i),b.get(i));if(c!=0)return c;}return 0;};
    static TreeMap<List<Integer>,Q> empty(){return new TreeMap<>(ORDER);}
    static void put(Map<List<Integer>,Q> p,List<Integer> e,Q c){if(c.zero())return;p.merge(e,c,Q::add);if(p.get(e).zero())p.remove(e);}
    static TreeMap<List<Integer>,Q> parse(int n,String s){if(n<1)throw new IllegalArgumentException("Размерность");var p=empty();if(s.trim().equals("0"))return p;for(String term:s.split(";",-1)){String[] a=term.split(":",-1);if(a.length!=2)throw new IllegalArgumentException("Моном");String[] es=a[1].split(",",-1);if(es.length!=n)throw new IllegalArgumentException("Размерность");var e=new ArrayList<Integer>();for(String v:es){int k=Integer.parseInt(v.trim());if(k<0)throw new IllegalArgumentException("Степень");e.add(k);}put(p,List.copyOf(e),q(a[0]));}return p;}
    static String format(NavigableMap<List<Integer>,Q> p){if(p.isEmpty())return "0";StringJoiner out=new StringJoiner(";");for(var e:p.descendingMap().entrySet()){StringJoiner ex=new StringJoiner(",");for(int k:e.getKey())ex.add(Integer.toString(k));out.add(e.getValue()+":"+ex);}return out.toString();}
    static List<Integer> shift(List<Integer> a,List<Integer> b,int sign){var e=new ArrayList<Integer>();for(int i=0;i<a.size();i++)e.add(sign==1?Math.addExact(a.get(i),b.get(i)):a.get(i)-b.get(i));return List.copyOf(e);}
    static void addShift(Map<List<Integer>,Q> out,Map<List<Integer>,Q> p,List<Integer> e,Q c){for(var t:p.entrySet())put(out,shift(t.getKey(),e,1),t.getValue().mul(c));}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String нормализовать(int n, String p) { return format(parse(n,p)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String canonical(int n, String p) { return нормализовать(n, p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String сложить(int n, String a, String b) { var p=parse(n,a);parse(n,b).forEach((e,c)->put(p,e,c));return format(p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String add(int n, String a, String b) { return сложить(n, a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String умножить(int n, String a, String b) { var p=empty();var y=parse(n,b);for(var e:parse(n,a).entrySet())addShift(p,y,e.getKey(),e.getValue());return format(p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String mul(int n, String a, String b) { return умножить(n, a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String производная(int n, String a, int axis) { Objects.checkIndex(axis,n);var p=empty();for(var e:parse(n,a).entrySet()){int k=e.getKey().get(axis);if(k==0)continue;var x=new ArrayList<>(e.getKey());x.set(axis,k-1);put(p,List.copyOf(x),e.getValue().mul(new Q(BigInteger.valueOf(k),BigInteger.ONE)));}return format(p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String derivative(int n, String a, int axis) { return производная(n, a, axis); }
}
