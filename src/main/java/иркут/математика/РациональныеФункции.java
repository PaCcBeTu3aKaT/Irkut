package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class РациональныеФункции {

    private РациональныеФункции() {}
    private static String[] pair(String s){String[] a=s.split(";",-1);if(a.length!=2)throw new IllegalArgumentException("Числитель;знаменатель");return canonical(a[0],a[1]).split(";",-1);}
    private static String canonical(String a,String b){String g=ТочныеПолиномы.gcd(a,b);if(ТочныеПолиномы.add(b,"0").equals("0"))throw new ArithmeticException("Нулевой знаменатель");a=ТочныеПолиномы.quotientExact(a,g);b=ТочныеПолиномы.quotientExact(b,g);String[] q=b.split(",");String inv=ТочныеМногомерныеПолиномы.ONE.div(ТочныеМногомерныеПолиномы.q(q[q.length-1])).toString();return ТочныеПолиномы.mul(a,inv)+";"+ТочныеПолиномы.mul(b,inv);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String сократить(String numerator, String denominator) {
        return canonical(numerator,denominator);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String reduce(String numerator, String denominator) { return сократить(numerator, denominator); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String сложить(String a, String b) {
        String[] x=pair(a),y=pair(b);return canonical(ТочныеПолиномы.add(ТочныеПолиномы.mul(x[0],y[1]),ТочныеПолиномы.mul(y[0],x[1])),ТочныеПолиномы.mul(x[1],y[1]));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String add(String a, String b) { return сложить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String умножить(String a, String b) {
        String[] x=pair(a),y=pair(b);return canonical(ТочныеПолиномы.mul(x[0],y[0]),ТочныеПолиномы.mul(x[1],y[1]));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String mul(String a, String b) { return умножить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String производная(String a) {
        String[] x=pair(a);return canonical(ТочныеПолиномы.add(ТочныеПолиномы.mul(ТочныеПолиномы.derivative(x[0]),x[1]),ТочныеПолиномы.mul("-1",ТочныеПолиномы.mul(x[0],ТочныеПолиномы.derivative(x[1])))),ТочныеПолиномы.mul(x[1],x[1]));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String derivative(String a) { return производная(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String значение(String a, String at) {
        String[] x=pair(a);return ТочныеМногомерныеПолиномы.q(ТочныеПолиномы.evaluate(x[0],at)).div(ТочныеМногомерныеПолиномы.q(ТочныеПолиномы.evaluate(x[1],at))).toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String evaluate(String a, String at) { return значение(a, at); }
}
