package иркут.математика;

import иркут.рантайм.IrkutMetadata;

public final class ДифференциальнаяГеометрия {
    private ДифференциальнаяГеометрия() {}
    private static int dimension(Матрица g) {
        int n=g.rows();if(n!=g.cols())throw new IllegalArgumentException("Метрика должна быть квадратной");
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)if(!Double.isFinite(g.get(i,j))||g.get(i,j)!=g.get(j,i))throw new IllegalArgumentException("Метрика должна быть конечной и симметричной");return n;
    }
    private static void shape(Матрица a,int r,int c) {if(a.rows()!=r||a.cols()!=c)throw new IllegalArgumentException("Размер производных");for(double x:a.data())if(!Double.isFinite(x))throw new IllegalArgumentException("Неконечная производная");}
    private static double[] inverse(Матрица g) {
        int n=dimension(g);double[] a=g.raw(), out=new double[Math.multiplyExact(n,n)], e=new double[n];
        for(int j=0;j<n;j++){if(j>0)e[j-1]=0;e[j]=1;double[] x=СистемыУравнений.gaussFlat(a,e,n);for(int i=0;i<n;i++)out[i*n+j]=x[i];}return out;
    }
    private static Матрица checked(int r,int c,double[] a) {for(double x:a)if(!Double.isFinite(x))throw new ArithmeticException("Переполнение");return new Матрица(r,c,a,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица кристоффель(Матрица metric, Матрица derivatives) {
        int n=dimension(metric), n2=Math.multiplyExact(n,n);shape(derivatives,n,n2);double[] inv=inverse(metric), d=derivatives.raw(), out=new double[Math.multiplyExact(n,n2)];
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)for(int k=0;k<n;k++){double sum=0;for(int l=0;l<n;l++)sum+=.5*inv[i*n+l]*(d[j*n2+l*n+k]+d[k*n2+l*n+j]-d[l*n2+j*n+k]);out[i*n2+j*n+k]=sum;}
        return checked(n,n2,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица christoffel(Матрица metric, Матрица derivatives) { return кристоффель(metric, derivatives); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица риччи(Матрица connection, Матрица derivatives) {
        int n=connection.rows(),n2=Math.multiplyExact(n,n),n3=Math.multiplyExact(n2,n);shape(connection,n,n2);shape(derivatives,n,n3);double[] c=connection.raw(), d=derivatives.raw(), out=new double[n2];
        for(int j=0;j<n;j++)for(int k=0;k<n;k++){double sum=0;for(int i=0;i<n;i++){
            sum+=d[i*n3+i*n2+j*n+k]-d[k*n3+i*n2+j*n+i];
            for(int l=0;l<n;l++)sum+=c[i*n2+i*n+l]*c[l*n2+j*n+k]-c[i*n2+k*n+l]*c[l*n2+j*n+i];
        }out[j*n+k]=sum;}return checked(n,n,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица ricci(Матрица connection, Матрица derivatives) { return риччи(connection, derivatives); }
    public static double скалярная_кривизна(Матрица metric, Матрица ricci) {
        int n=dimension(metric);shape(ricci,n,n);double[] inv=inverse(metric), r=ricci.raw();double s=0;for(int i=0;i<inv.length;i++)s+=inv[i]*r[i];if(!Double.isFinite(s))throw new ArithmeticException("Переполнение");return s;
    }
    public static double scalarCurvature(Матрица metric, Матрица ricci) { return скалярная_кривизна(metric, ricci); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица производные_метрики(java.util.function.Function<Вектор,Матрица> metric,Вектор point,double relativeStep){
        if(!(relativeStep>0&&Double.isFinite(relativeStep)))throw new IllegalArgumentException("Шаг дифференцирования");int n=point.size(),n2=Math.multiplyExact(n,n);double[] x=point.data(),d=new double[Math.multiplyExact(n,n2)];
        for(int k=0;k<n;k++){double h=relativeStep*Math.max(1,Math.abs(x[k]));double[] lo=x.clone(),hi=x.clone();lo[k]-=h;hi[k]+=h;if(!Double.isFinite(hi[k])||!Double.isFinite(lo[k])||!(hi[k]>lo[k]))throw new IllegalArgumentException("Шаг ниже точности");Матрица a=metric.apply(new Вектор(lo,true)),b=metric.apply(new Вектор(hi,true));if(dimension(a)!=n||dimension(b)!=n)throw new IllegalArgumentException("Размер метрики");double[] ad=a.raw(),bd=b.raw();double invStep=1.0/(hi[k]-lo[k]);int base=k*n2;for(int m=0;m<n2;m++)d[base+m]=(bd[m]-ad[m])*invStep;}
        return checked(n,n2,d);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица metricDerivatives(java.util.function.Function<Вектор,Матрица> metric,Вектор point,double relativeStep){return производные_метрики(metric,point,relativeStep);}
}
