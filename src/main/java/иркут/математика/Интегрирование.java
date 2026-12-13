package иркут.математика;

import java.util.function.DoubleUnaryOperator;

public final class Интегрирование {
    private Интегрирование(){}
    public static double адаптивное(DoubleUnaryOperator f,double a,double b,double точность,int лимит){
        if(!Double.isFinite(a)||!Double.isFinite(b)||!(точность>0&&Double.isFinite(точность))||лимит<5)throw new IllegalArgumentException("Границы, точность или лимит");
        if(a==b)return 0;if(a>b)return -адаптивное(f,b,a,точность,лимит);
        Budget q=new Budget(f,лимит);double m=a/2+b/2,fa=q.eval(a),fm=q.eval(m),fb=q.eval(b);return step(q,a,b,fa,fm,fb,simp(a,b,fa,fm,fb),точность,0);
    }
    private static double simp(double a,double b,double x,double y,double z){double s=(b-a)*(x/6+2*y/3+z/6);if(!Double.isFinite(s))throw new ArithmeticException("Неконечный интеграл");return s;}
    private static double step(Budget q,double a,double b,double fa,double fm,double fb,double old,double eps,int depth){
        double m=a/2+b/2,l=a/2+m/2,r=m/2+b/2;
        if(depth>=50||l==a||l==m||r==m||r==b||eps==0)throw new ArithmeticException("Предел точности интеграла");
        double fl=q.eval(l),fr=q.eval(r),left=simp(a,m,fa,fl,fm),right=simp(m,b,fm,fr,fb),delta=left+right-old;
        if(Math.abs(delta)<=15*eps)return left+right+delta/15;
        return step(q,a,m,fa,fl,fm,left,eps/2,depth+1)+step(q,m,b,fm,fr,fb,right,eps/2,depth+1);
    }
    private static final class Budget {
        final DoubleUnaryOperator f;int left;
        Budget(DoubleUnaryOperator f,int left){this.f=java.util.Objects.requireNonNull(f);this.left=left;}
        double eval(double x){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(left--<=0)throw new ArithmeticException("Исчерпан лимит вычислений");double y=f.applyAsDouble(x);if(!Double.isFinite(y))throw new ArithmeticException("Неконечное значение функции");return y;}
    }

    public static double adaptive(java.util.function.DoubleUnaryOperator f, double a, double b, double точность, int лимит){return адаптивное(f,a,b,точность,лимит);}
}
