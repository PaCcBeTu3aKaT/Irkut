package иркут.математика;

import иркут.рантайм.IrkutMetadata;

public final class РядТейлора {
    private final double[] a;
    private РядТейлора(double[] a) {
        for (double x:a) if (!Double.isFinite(x)) throw new ArithmeticException("Неконечный коэффициент ряда");
        this.a=a;
    }
    private static double[] coefficients(double x,int n) {
        if(n<0||n>32||!Double.isFinite(x)) throw new IllegalArgumentException("Порядок 0–32, конечное значение");
        double[] a=new double[n+1]; a[0]=x; return a;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static РядТейлора константа(double x,int n){return new РядТейлора(coefficients(x,n));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static РядТейлора переменная(double x,int n){double[] a=coefficients(x,n);if(n>0)a[1]=1;return new РядТейлора(a);}
    public int порядок(){return a.length-1;}
    public double значение(){return a[0];}
    public double коэффициент(int n){return a[java.util.Objects.checkIndex(n,a.length)];}
    public double производная(int n){double v=коэффициент(n);for(int k=2;k<=n;k++)v*=k;if(!Double.isFinite(v))throw new ArithmeticException("Переполнение производной");return v;}
    private void check(РядТейлора b){if(a.length!=b.a.length)throw new IllegalArgumentException("Разные порядки рядов");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора сложить(РядТейлора b){check(b);double[] c=a.clone();for(int i=0;i<c.length;i++)c[i]+=b.a[i];return new РядТейлора(c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора вычесть(РядТейлора b){check(b);double[] c=a.clone();for(int i=0;i<c.length;i++)c[i]-=b.a[i];return new РядТейлора(c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора умножить(РядТейлора b){check(b);double[] c=new double[a.length];for(int i=0;i<c.length;i++)for(int j=0;j<=i;j++)c[i]+=a[j]*b.a[i-j];return new РядТейлора(c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора разделить(РядТейлора b){check(b);if(b.a[0]==0)throw new ArithmeticException("Деление на ноль");double[] c=new double[a.length];for(int i=0;i<c.length;i++){double s=a[i];for(int j=1;j<=i;j++)s-=b.a[j]*c[i-j];c[i]=s/b.a[0];}return new РядТейлора(c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора экспонента(){double[] c=new double[a.length];c[0]=Math.exp(a[0]);for(int i=1;i<c.length;i++){for(int j=1;j<=i;j++)c[i]+=j*a[j]*c[i-j];c[i]/=i;}return new РядТейлора(c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора логарифм(){if(a[0]<=0)throw new IllegalArgumentException("Логарифм требует положительного значения");double[] c=new double[a.length];c[0]=Math.log(a[0]);for(int i=1;i<c.length;i++){double s=i*a[i];for(int j=1;j<i;j++)s-=j*c[j]*a[i-j];c[i]=s/(i*a[0]);}return new РядТейлора(c);}
    private РядТейлора trig(boolean sine){double[] s=new double[a.length],c=new double[a.length];s[0]=Math.sin(a[0]);c[0]=Math.cos(a[0]);for(int i=1;i<a.length;i++){for(int j=1;j<=i;j++){s[i]+=j*a[j]*c[i-j];c[i]-=j*a[j]*s[i-j];}s[i]/=i;c[i]/=i;}return new РядТейлора(sine?s:c);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора синус(){return trig(true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора косинус(){return trig(false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора степень(int n){long p=n;РядТейлора r=константа(1,порядок()),b=this;if(p<0){b=r.разделить(b);p=-p;}while(p>0){if((p&1)!=0)r=r.умножить(b);p>>=1;if(p>0)b=b.умножить(b);}return r;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static РядТейлора constant(double x,int n){return константа(x,n);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static РядТейлора varOf(double x,int n){return переменная(x,n);}
    public int order(){return порядок();}
    public double value(){return значение();}
    public double coeff(int n){return коэффициент(n);}
    public double derivative(int n){return производная(n);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора add(РядТейлора b){return сложить(b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора sub(РядТейлора b){return вычесть(b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора mul(РядТейлора b){return умножить(b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора div(РядТейлора b){return разделить(b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора exp(){return экспонента();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора ln(){return логарифм();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора sin(){return синус();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора cos(){return косинус();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РядТейлора pow(int n){return степень(n);}
}
