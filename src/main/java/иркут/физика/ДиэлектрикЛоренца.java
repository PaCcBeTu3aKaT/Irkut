package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ДиэлектрикЛоренца {
    private ДиэлектрикЛоренца() {}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проницаемость(double omega, double resonance, double damping, double strength, double epsilonInfinity) {
        Физика.положительное(resonance);Физика.положительное(epsilonInfinity);if(!(omega>=0&&Double.isFinite(omega)&&damping>=0&&Double.isFinite(damping)&&strength>=0&&Double.isFinite(strength)))throw new IllegalArgumentException();double a=resonance*resonance-omega*omega,b=damping*omega,scale=Math.max(Math.abs(a),Math.abs(b));if(scale==0)throw new ArithmeticException("Полюс Лоренца");a/=scale;b/=scale;double f=strength/scale/(a*a+b*b);return new Вектор(new double[]{Физика.конечное(epsilonInfinity+f*a),Физика.конечное(f*b)});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор permittivity(double omega, double resonance, double damping, double strength, double epsilonInfinity) { return проницаемость(omega, resonance, damping, strength, epsilonInfinity); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор осциллятор(Вектор state, double field, double resonance, double damping, double strength, double dt) {
        if(state.size()!=2||!(damping>=0&&Double.isFinite(damping)&&strength>=0&&Double.isFinite(strength)&&dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException();Физика.положительное(resonance);Физика.конечное(field);double p=state.get(0),v=state.get(1),h=dt/2,w2=resonance*resonance;double rhs=v+h*(2*strength*field-w2*(2*p+h*v)-damping*v),vn=rhs/(1+h*damping+h*h*w2);return new Вектор(new double[]{Физика.конечное(p+h*(v+vn)),Физика.конечное(vn)});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор oscillatorStep(Вектор state, double field, double resonance, double damping, double strength, double dt) { return осциллятор(state, field, resonance, damping, strength, dt); }
}
