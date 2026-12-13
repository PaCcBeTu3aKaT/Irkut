package иркут.наука.внутреннее;

public final class Ядро {
    private Ядро() {}

    public static final ВычислительныйBackend CPU = new ПоследовательныйCPU();
    public static final ВычислительныйBackend BACKEND = detectBackend();

    private static ВычислительныйBackend detectBackend() {
        ВычислительныйBackend cpu = detectCpuBackend();
        String mode = System.getProperty("irkut.science.backend", "cpu");
        boolean vulkan = "vulkan".equalsIgnoreCase(mode);
        boolean llvm = "llvm".equalsIgnoreCase(mode);
        if (!vulkan && !llvm) return cpu;
        String id = vulkan ? "vulkan" : "llvm";
        String label = vulkan ? "Vulkan" : "LLVM";
        boolean strict = Boolean.getBoolean("irkut.science." + id + ".strict");
        try {
            Class<?> type = Class.forName("иркут.наука.внутреннее." + (vulkan ? "VulkanBackend" : "LLVMBackend"));
            ВычислительныйBackend backend = (ВычислительныйBackend) type
                    .getDeclaredConstructor(ВычислительныйBackend.class, boolean.class)
                    .newInstance(cpu, strict);
            if (backend instanceof AutoCloseable closeable) {
                try {
                    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                        try { closeable.close(); }
                        catch (Exception e) { System.err.println("Irkut " + label + " shutdown: " + e); }
                    }, "irkut-" + id + "-shutdown"));
                } catch (RuntimeException e) {
                    try { closeable.close(); } catch (Exception closeError) { e.addSuppressed(closeError); }
                    throw e;
                }
            }
            return backend;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            if (strict) throw new IllegalStateException("Irkut " + label + " unavailable", e);
            return cpu;
        }
    }

    private static ВычислительныйBackend detectCpuBackend() {
        try {
            if (ModuleLayer.boot().findModule("jdk.incubator.vector").isPresent()) {
                return (ВычислительныйBackend) Class.forName("иркут.наука.внутреннее.ВекторныйSIMD")
                        .getDeclaredConstructor()
                        .newInstance();
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
        return CPU;
    }

    public static ВычислительныйBackend activeBackend() {
        return BACKEND;
    }

    public static boolean simdActive() {
        return BACKEND.isSimdAvailable();
    }

    public static void require(boolean ok) {
        ВычислительныйBackend.require(ok);
    }

    public static void finite(double... a) {
        ВычислительныйBackend.finite(a);
    }

    public static void cancel() {
        if (Thread.currentThread().isInterrupted()) {
            throw new java.util.concurrent.CancellationException();
        }
    }

    public static double norm(double[] a) {
        double max=0;
        boolean nan=false;
        for(double x:a){double v=Math.abs(x);if(Double.isInfinite(v))return v;if(Double.isNaN(v))nan=true;else max=Math.max(max,v);}
        if(nan)return Double.NaN;
        if(max==0)return 0;
        int exp=Math.getExponent(max);
        double scale=Math.scalb(1.0,exp);
        double sum=0,comp=0;
        for(double x:a){double y=x/scale;double term=y*y-comp,t=sum+term;comp=(t-sum)-term;sum=t;}
        return Math.sqrt(sum)*scale;
    }

    public static double normSq(double[] a) {
        return BACKEND.normSq(a);
    }

    public static double dot(double[] a, double[] b) {
        return BACKEND.dot(a, b);
    }

    public static double dotSimd(double[] a, double[] b) {
        return BACKEND.dotSimd(a, b);
    }

    public static void axpyInto(double alpha, double[] x, double[] y) {
        BACKEND.axpyInto(alpha, x, y);
    }

    public static void scaleInto(double alpha, double[] x, double[] out) {
        BACKEND.scaleInto(alpha, x, out);
    }

    public static void addScaledInto(double[] a, double alpha, double[] b, double[] out) {
        BACKEND.addScaledInto(a, alpha, b, out);
    }

    public static double[] multiply(int r, int k, int c, double[] a, double[] b) {
        return BACKEND.multiply(r, k, c, a, b);
    }

    public static void multiplyInto(int r, int k, int c, double[] a, double[] b, double[] out) {
        BACKEND.multiplyInto(r, k, c, a, b, out);
    }

    public static void periodicLaplacianInto(double[] a, int[] shape, double[] spacing, double[] out) {
        BACKEND.periodicLaplacianInto(a, shape, spacing, out);
    }

    public static double maxAbs(double[] a) {
        double v = 0;
        for (double x : a) {
            v = Math.max(v, Math.abs(x));
        }
        return v;
    }

    public static double checkedFinite(double x, String message) {
        if (!Double.isFinite(x)) {
            throw new ArithmeticException(message);
        }
        return x;
    }

    public static double[] copyFinite(double[] a, int n, String message) {
        if (a == null || a.length != n) {
            throw new IllegalArgumentException("Размер поля");
        }
        double[] b = a.clone();
        for (double x : b) {
            checkedFinite(x, message);
        }
        return b;
    }

    public static void center(double[] a, String message) {
        double m = 0;
        for (double x : a) {
            m += x / a.length;
        }
        checkedFinite(m, message);
        for (int k = 0; k < a.length; k++) {
            a[k] = checkedFinite(a[k] - m, message);
        }
    }

    public static double soundSignalSpeed(double velocity, double gamma, double pressure, double density) {
        return Math.abs(velocity) + Math.sqrt(gamma * pressure / density);
    }

    public static void tridiagonalQL(double[] d, double[] e, double[] vT, int n) {
        require(n>0 && d.length==n && e.length==n && vT.length==Math.multiplyExact(n,n) && e[n-1]==0);
        finite(d);finite(e);finite(vT);
        double maxOff=maxAbs(e);
        if(maxOff==0)return;
        double max=Math.max(maxAbs(d),maxOff);
        double scale=Math.scalb(1.0,Math.getExponent(max));
        for(int i=0;i<n;i++){d[i]/=scale;e[i]/=scale;}
        tridiagonalQLScaled(d,e,vT,n);
        for(int i=0;i<n;i++){d[i]=checkedFinite(d[i]*scale,"Переполнение спектра");e[i]*=scale;}
        for(double x:vT)checkedFinite(x,"Неконечный собственный вектор");
    }

    private static void tridiagonalQLScaled(double[] d, double[] e, double[] vT, int n) {
        double f = 0.0;
        double tst1 = 0.0;
        double eps = 0x1.0p-52;
        for (int l = 0; l < n; l++) {
            tst1 = Math.max(tst1, Math.abs(d[l]) + Math.abs(e[l]));
            int m = l;
            while (m < n) {
                if (Math.abs(e[m]) <= eps * tst1) {
                    break;
                }
                m++;
            }
            if (m == n) throw new ArithmeticException("QL не сошёлся");
            if (m > l) {
                int iter = 0;
                do {
                    if (++iter > 60) {
                        throw new ArithmeticException("Якоби не сошёлся");
                    }
                    double g = d[l];
                    double p = (d[l + 1] - g) / (2.0 * e[l]);
                    double r = Math.hypot(p, 1.0);
                    if (p < 0) {
                        r = -r;
                    }
                    d[l] = e[l] / (p + r);
                    d[l + 1] = e[l] * (p + r);
                    double dl1 = d[l + 1];
                    double h = g - d[l];
                    for (int i = l + 2; i < n; i++) {
                        d[i] -= h;
                    }
                    f += h;
                    p = d[m];
                    double c = 1.0, c2 = 1.0, c3 = 1.0;
                    double el1 = e[l + 1];
                    double s = 0.0, s2 = 0.0;
                    for (int i = m - 1; i >= l; i--) {
                        c3 = c2;
                        c2 = c;
                        s2 = s;
                        g = c * e[i];
                        h = c * p;
                        r = Math.hypot(p, e[i]);
                        e[i + 1] = s * r;
                        s = e[i] / r;
                        c = p / r;
                        p = c * d[i] - s * g;
                        d[i + 1] = h + s * (c * g + s * d[i]);
                        int rI = i * n;
                        int rI1 = rI + n;
                        for (int k = 0; k < n; k++) {
                            double vk = vT[rI + k];
                            double hk = vT[rI1 + k];
                            vT[rI1 + k] = s * vk + c * hk;
                            vT[rI + k] = c * vk - s * hk;
                        }
                    }
                    p = -s * s2 * c3 * el1 * e[l] / dl1;
                    e[l] = s * p;
                    d[l] = c * p;
                } while (Math.abs(e[l]) > eps * tst1);
            }
            d[l] += f;
            e[l] = 0.0;
        }
    }

    public static void jacobiSymmetricFlat(double[] x, double[] v, int n, double tol, int sweeps) {
        require(n >= 1 && x != v && x.length == Math.multiplyExact(n,n) && v.length == x.length && tol > 0 && Double.isFinite(tol) && sweeps >= 1);
        for (int i=0;i<n;i++) for (int j=i;j<n;j++) {
            double a=x[i*n+j];
            if (!Double.isFinite(a) || a!=x[j*n+i]) throw new IllegalArgumentException("Симметрия");
        }
        java.util.Arrays.fill(v,0);
        for(int i=0;i<n;i++)v[i*n+i]=1;
        for(int sweep=0;sweep<sweeps;sweep++) {
            cancel();
            double off=0;
            for(int i=0;i<n;i++)for(int j=i+1;j<n;j++) {
                double q=x[i*n+j];off=Math.max(off,Math.abs(q));
                if(Math.abs(q)<=tol)continue;
                double a=x[i*n+i],b=x[j*n+j],diff=b-a;
                // Scale each rotation rather than the whole matrix: unrelated tiny blocks must survive.
                boolean swap=b<a;
                double ad=Math.abs(diff),h=Double.isFinite(diff)?ad*0.5:Math.abs(b*0.5-a*0.5);
                double aq=Math.abs(q),ratio,rotation;
                if(h>=aq){ratio=Double.isFinite(diff)?2*(aq/ad):aq/h;rotation=ratio/(1+Math.sqrt(1+ratio*ratio));}
                else{ratio=Double.isFinite(diff)?(ad/aq)*.5:h/aq;rotation=1/(ratio+Math.sqrt(1+ratio*ratio));}
                rotation=Math.copySign(rotation,swap?-q:q);
                double c=1/Math.sqrt(1+rotation*rotation),t=rotation*c,delta=rotation*q;
                double u=checkedFinite(a-delta,"Переполнение спектра"),w=checkedFinite(b+delta,"Переполнение спектра");
                if(swap){double sign=Math.copySign(1,q),old=c;c=-sign*t;t=sign*old;x[i*n+i]=w;x[j*n+j]=u;}
                else{x[i*n+i]=u;x[j*n+j]=w;}
                x[i*n+j]=0;
                int ri=i*n,rj=j*n;
                for(int k=0;k<i;k++){double f=x[k*n+i],g=x[k*n+j];x[k*n+i]=checkedFinite(c*f-t*g,"Переполнение спектра");x[k*n+j]=checkedFinite(t*f+c*g,"Переполнение спектра");}
                for(int k=i+1;k<j;k++){double f=x[ri+k],g=x[k*n+j];x[ri+k]=checkedFinite(c*f-t*g,"Переполнение спектра");x[k*n+j]=checkedFinite(t*f+c*g,"Переполнение спектра");}
                for(int k=j+1;k<n;k++){double f=x[ri+k],g=x[rj+k];x[ri+k]=checkedFinite(c*f-t*g,"Переполнение спектра");x[rj+k]=checkedFinite(t*f+c*g,"Переполнение спектра");}
                for(int k=0;k<n;k++){double f=v[ri+k],g=v[rj+k];v[ri+k]=c*f-t*g;v[rj+k]=t*f+c*g;}
            }
            if(off<=tol){for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){x[j*n+i]=x[i*n+j];double q=v[i*n+j];v[i*n+j]=v[j*n+i];v[j*n+i]=q;}return;}
        }
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++)x[j*n+i]=x[i*n+j];
        throw new ArithmeticException("Якоби не сошёлся");
    }

    public static void householderQLNormalized(double[] x,double[] v,int n) {
        require(n>=1 && x!=v && x.length==Math.multiplyExact(n,n) && v.length==x.length);
        for(int i=0;i<n;i++)for(int j=i;j<n;j++){
            double q=x[i*n+j];require(Double.isFinite(q)&&Math.abs(q)<=2&&q==x[j*n+i]);
        }
        System.arraycopy(x, 0, v, 0, n * n);
        double[] d = new double[n];
        double[] e = new double[n];
        for (int i = n - 1; i > 0; i--) {
            cancel();
            int l = i - 1;
            int rowI = i * n;
            double h = 0.0;
            double scale = 0.0;
            for (int k = 0; k <= l; k++) {
                scale += Math.abs(v[rowI + k]);
            }
            if (scale == 0.0 || l == 0) {
                e[i] = v[rowI + l];
            } else {
                for (int k = 0; k <= l; k++) {
                    double uk = v[rowI + k] / scale;
                    v[rowI + k] = uk;
                    h += uk * uk;
                }
                double f = v[rowI + l];
                double g = f >= 0.0 ? -Math.sqrt(h) : Math.sqrt(h);
                e[i] = scale * g;
                h -= f * g;
                v[rowI + l] = f - g;
                f = 0.0;
                for (int j = 0; j <= l; j++) {
                    int rowJ = j * n;
                    v[rowJ + i] = v[rowI + j] / h;
                    g = 0.0;
                    for (int k = 0; k <= j; k++) {
                        g += v[rowJ + k] * v[rowI + k];
                    }
                    for (int k = j + 1; k <= l; k++) {
                        g += v[k * n + j] * v[rowI + k];
                    }
                    e[j] = g / h;
                    f += e[j] * v[rowI + j];
                }
                double hh = f / (h + h);
                for (int j = 0; j <= l; j++) {
                    int rowJ = j * n;
                    f = v[rowI + j];
                    g = e[j] - hh * f;
                    e[j] = g;
                    for (int k = 0; k <= j; k++) {
                        v[rowJ + k] -= f * e[k] + g * v[rowI + k];
                    }
                }
            }
            d[i] = h;
        }
        d[0] = 0.0;
        e[0] = 0.0;
        for (int i = 0; i < n; i++) {
            int l = i - 1;
            int rowI = i * n;
            if (d[i] != 0.0) {
                for (int j = 0; j <= l; j++) {
                    double g = 0.0;
                    for (int k = 0; k <= l; k++) {
                        g += v[rowI + k] * v[k * n + j];
                    }
                    for (int k = 0; k <= l; k++) {
                        v[k * n + j] -= g * v[k * n + i];
                    }
                }
            }
            d[i] = v[rowI + i];
            v[rowI + i] = 1.0;
            for (int j = 0; j <= l; j++) {
                v[j * n + i] = 0.0;
                v[rowI + j] = 0.0;
            }
        }
        for (int i = 1; i < n; i++) {
            e[i - 1] = e[i];
        }
        e[n - 1] = 0.0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double t = v[i * n + j];
                v[i * n + j] = v[j * n + i];
                v[j * n + i] = t;
            }
        }
        tridiagonalQL(d, e, v, n);
        for (int i = 0; i < n; i++) {
            x[i * n + i] = d[i];
            for (int j = i + 1; j < n; j++) {
                double t = v[i * n + j];
                v[i * n + j] = v[j * n + i];
                v[j * n + i] = t;
            }
        }
    }
    public static double[] gaussFlat(double[] a,double[] b,int n) {
        require(n>0&&(long)n*n==a.length&&b.length==n);
        try{return gaussUnscaled(a,b,n);}catch(ArithmeticException initial){
            double[] m=a.clone(), rhs=b.clone();boolean changed=false;
            for(int i=0;i<n;i++){
                double max=0;for(int j=0;j<n;j++)max=Math.max(max,Math.abs(m[i*n+j]));
                if(max==0)throw initial;
                int exp=Math.getExponent(max);if(exp==0)continue;changed=true;
                for(int j=0;j<n;j++){int idx=i*n+j;double q=Math.scalb(m[idx],-exp);if(!Double.isFinite(q)||(q==0&&m[idx]!=0))throw initial;m[idx]=q;}
                double q=Math.scalb(rhs[i],-exp);if(!Double.isFinite(q)||(q==0&&rhs[i]!=0))throw initial;rhs[i]=q;
            }
            if(!changed)throw initial;
            return gaussUnscaled(m,rhs,n);
        }
    }

    private static double[] gaussUnscaled(double[] a, double[] b, int n) {
        if (n <= 0 || a.length != Math.multiplyExact(n, n) || b.length != n) {
            throw new IllegalArgumentException("Размер системы");
        }
        double[] m = a.clone();
        double[] x = b.clone();
        double[] scale = new double[n];
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(x[i])) {
                throw new IllegalArgumentException("Размер или правая часть");
            }
            int row = i * n;
            double sc = 0;
            for (int j = 0; j < n; j++) {
                double v = m[row + j];
                if (!Double.isFinite(v)) {
                    throw new IllegalArgumentException("Неконечный коэффициент");
                }
                sc = Math.max(sc, Math.abs(v));
            }
            if (sc == 0) {
                throw new ArithmeticException("Вырожденная система");
            }
            scale[i] = sc;
        }
        for (int k = 0; k < n; k++) {
            int p = k;
            double best = Math.abs(m[k * n + k]) / scale[k];
            for (int i = k + 1; i < n; i++) {
                double cand = Math.abs(m[i * n + k]) / scale[i];
                if (cand > best) {
                    best = cand;
                    p = i;
                }
            }
            if (p != k) {
                int rk = k * n;
                int rp = p * n;
                for (int j = 0; j < n; j++) {
                    double t = m[rk + j];
                    m[rk + j] = m[rp + j];
                    m[rp + j] = t;
                }
                double z = x[k];
                x[k] = x[p];
                x[p] = z;
                z = scale[k];
                scale[k] = scale[p];
                scale[p] = z;
            }
            int rk = k * n;
            double piv = m[rk + k];
            if (piv == 0 || !Double.isFinite(piv) || Math.abs(piv) / scale[k] <= Math.ulp(1.0) * n) {
                throw new ArithmeticException("Вырожденная или плохо обусловленная система");
            }
            for (int i = k + 1; i < n; i++) {
                int ri = i * n;
                double f = m[ri + k] / piv;
                m[ri + k] = 0;
                for (int j = k + 1; j < n; j++) {
                    m[ri + j] -= f * m[rk + j];
                }
                x[i] -= f * x[k];
            }
        }
        for (int i = n - 1; i >= 0; i--) {
            int ri = i * n;
            for (int j = i + 1; j < n; j++) {
                x[i] -= m[ri + j] * x[j];
            }
            x[i] /= m[ri + i];
            if (!Double.isFinite(x[i])) {
                throw new ArithmeticException("Неконечное решение");
            }
        }
        return x;
    }
}
