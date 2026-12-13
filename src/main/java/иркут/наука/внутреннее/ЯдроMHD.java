package иркут.наука.внутреннее;

public final class ЯдроMHD {
    private ЯдроMHD() {}

    public static double[] flux(double[] u, double gamma, double bx) {
        double[] out = new double[8];
        fluxInto(u, 0, gamma, bx, out);
        return out;
    }

    public static void fluxInto(double[] u, int off, double gamma, double bx, double[] out) {
        double r = u[off];
        double x = u[off + 1] / r;
        double y = u[off + 2] / r;
        double z = u[off + 3] / r;
        double by = u[off + 5];
        double bz = u[off + 6];
        double b2 = bx * bx + by * by + bz * bz;
        double p = (gamma - 1) * (u[off + 4] - 0.5 * r * (x * x + y * y + z * z) - 0.5 * b2);
        if (!(r > 0 && p > 0 && Double.isFinite(p))) {
            throw new ArithmeticException("Нефизическое состояние MHD");
        }
        double pt = p + 0.5 * b2;
        double va = b2 / r;
        double a = gamma * p / r;
        double cf = Math.sqrt(0.5 * (a + va + Math.sqrt(Math.max(0, (a + va) * (a + va) - 4 * a * bx * bx / r))));
        out[0] = u[off + 1];
        out[1] = u[off + 1] * x + pt - bx * bx;
        out[2] = u[off + 2] * x - bx * by;
        out[3] = u[off + 3] * x - bx * bz;
        out[4] = (u[off + 4] + pt) * x - bx * (x * bx + y * by + z * bz);
        out[5] = x * by - y * bx;
        out[6] = x * bz - z * bx;
        out[7] = Math.abs(x) + cf;
    }

    public static double[] hllMhd(double[] l, double[] r, double gamma, double bx, double ratio) {
        double[] f = new double[7];
        double[] a = new double[8];
        double[] b = new double[8];
        hllMhdInto(l, r, gamma, bx, ratio, a, b, f);
        return f;
    }

    private static void hllMhdInto(
            double[] l, double[] r, double gamma, double bx, double ratio,
            double[] a, double[] b, double[] f) {
        fluxInto(l, 0, gamma, bx, a);
        fluxInto(r, 0, gamma, bx, b);
        double vl = l[1] / l[0];
        double vr = r[1] / r[0];
        double cl = a[7] - Math.abs(vl);
        double cr = b[7] - Math.abs(vr);
        double sl = Math.min(0, Math.min(vl - cl, vr - cr));
        double sr = Math.max(0, Math.max(vl + cl, vr + cr));
        if (ratio * Math.max(-sl, sr) > 0.5) {
            throw new IllegalArgumentException("CFL MHD <= 0.5");
        }
        for (int j = 0; j < 7; j++) {
            f[j] = sl == 0 ? a[j] : sr == 0 ? b[j] : (sr * a[j] - sl * b[j] + sl * sr * (r[j] - l[j])) / (sr - sl);
        }
    }

    public static double weno(double[] a) {
        if (a.length != 5) {
            throw new IllegalArgumentException();
        }
        double scale = 0;
        for (double v : a) {
            if (!Double.isFinite(v)) {
                throw new IllegalArgumentException();
            }
            scale = Math.max(scale, Math.abs(v));
        }
        if (scale == 0) {
            return 0;
        }
        if (a[0] == a[1] && a[1] == a[2] && a[2] == a[3] && a[3] == a[4]) {
            return a[2];
        }
        double u = a[0] / scale, v = a[1] / scale, w = a[2] / scale, x = a[3] / scale, y = a[4] / scale;
        double b0 = 13.0 / 12 * sq(u - 2 * v + w) + 0.25 * sq(u - 4 * v + 3 * w);
        double b1 = 13.0 / 12 * sq(v - 2 * w + x) + 0.25 * sq(v - x);
        double b2 = 13.0 / 12 * sq(w - 2 * x + y) + 0.25 * sq(3 * w - 4 * x + y);
        double eps = 1e-12;
        double p = 0.1 / sq(eps + b0);
        double q = 0.6 / sq(eps + b1);
        double r = 0.3 / sq(eps + b2);
        double result = scale * ((p * (2 * u - 7 * v + 11 * w) / 6 + q * (-v + 5 * w + 2 * x) / 6 + r * (2 * w + 5 * x - y) / 6) / (p + q + r));
        if (!Double.isFinite(result)) {
            throw new ArithmeticException();
        }
        return result;
    }

    private static double sq(double x) {
        return x * x;
    }

    private static int index(int i, int n, boolean periodic) {
        return periodic ? Math.floorMod(i, n) : Math.max(0, Math.min(n - 1, i));
    }

    private static void eulerInto(
            double[][] a, double[][] lo, double[][] hi, double[][] f, double[][] out,
            double[] stencil, double[] fScratchA, double[] fScratchB,
            double gamma, double bx, double ratio, boolean periodic) {
        int n = a.length;
        for (int i = 0; i < n; i++) {
            Ядро.cancel();
            fluxInto(a[i], 0, gamma, bx, fScratchA);
            for (int j = 0; j < 7; j++) {
                for (int k = 0; k < 5; k++) {
                    stencil[k] = a[index(i + k - 2, n, periodic)][j];
                }
                hi[i][j] = weno(stencil);
                for (int k = 0; k < 5; k++) {
                    stencil[k] = a[index(i + 2 - k, n, periodic)][j];
                }
                lo[i][j] = weno(stencil);
            }
            try {
                fluxInto(lo[i], 0, gamma, bx, fScratchA);
                fluxInto(hi[i], 0, gamma, bx, fScratchB);
            } catch (ArithmeticException ex) {
                System.arraycopy(a[i], 0, lo[i], 0, 7);
                System.arraycopy(a[i], 0, hi[i], 0, 7);
            }
        }
        for (int i = 1; i < n; i++) {
            hllMhdInto(hi[i - 1], lo[i], gamma, bx, ratio, fScratchA, fScratchB, f[i]);
        }
        if (periodic) {
            hllMhdInto(hi[n - 1], lo[0], gamma, bx, ratio, fScratchA, fScratchB, f[0]);
            System.arraycopy(f[0], 0, f[n], 0, 7);
        } else {
            hllMhdInto(a[0], lo[0], gamma, bx, ratio, fScratchA, fScratchB, f[0]);
            hllMhdInto(hi[n - 1], a[n - 1], gamma, bx, ratio, fScratchA, fScratchB, f[n]);
        }
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < 7; j++) {
                out[i][j] = a[i][j] - ratio * (f[i + 1][j] - f[i][j]);
            }
            fluxInto(out[i], 0, gamma, bx, fScratchA);
        }
    }

    public static double[][] evolve(double[][] a, double gamma, double bx, double dx, double dt, int steps, boolean periodic) {
        if (a.length == 0 || !(gamma > 1 && dx > 0 && dt >= 0 && Double.isFinite(gamma) && Double.isFinite(dx) && Double.isFinite(dt) && Double.isFinite(bx)) || steps < 0) {
            throw new IllegalArgumentException();
        }
        double[] fScratchA = new double[8];
        double[] fScratchB = new double[8];
        for (double[] row : a) {
            if (row.length != 7) {
                throw new IllegalArgumentException();
            }
            for (double q : row) {
                if (!Double.isFinite(q)) {
                    throw new IllegalArgumentException();
                }
            }
            fluxInto(row, 0, gamma, bx, fScratchA);
        }
        if (dt == 0 || steps == 0) {
            return a;
        }
        int n = a.length;
        double[][] lo = new double[n][7];
        double[][] hi = new double[n][7];
        double[][] f = new double[n + 1][7];
        double[][] b = new double[n][7];
        double[][] c = new double[n][7];
        double[][] cur = new double[n][7];
        for (int i = 0; i < n; i++) {
            System.arraycopy(a[i], 0, cur[i], 0, 7);
        }
        double[] stencil = new double[5];
        double ratio = dt / dx;
        for (int k = 0; k < steps; k++) {
            eulerInto(cur, lo, hi, f, b, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            eulerInto(b, lo, hi, f, c, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < 7; j++) {
                    c[i][j] = cur[i][j] + 0.25 * (c[i][j] - cur[i][j]);
                }
            }
            eulerInto(c, lo, hi, f, b, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < 7; j++) {
                    cur[i][j] = cur[i][j] + (2.0 / 3.0) * (b[i][j] - cur[i][j]);
                }
                fluxInto(cur[i], 0, gamma, bx, fScratchA);
            }
        }
        return cur;
    }

    public static void hllMhdIntoAt(
            double[] l, int lOff, double[] r, int rOff, double gamma, double bx, double ratio,
            double[] a, double[] b, double[] f, int fOff) {
        fluxInto(l, lOff, gamma, bx, a);
        fluxInto(r, rOff, gamma, bx, b);
        double vl = l[lOff + 1] / l[lOff];
        double vr = r[rOff + 1] / r[rOff];
        double cl = a[7] - Math.abs(vl);
        double cr = b[7] - Math.abs(vr);
        double sl = Math.min(0, Math.min(vl - cl, vr - cr));
        double sr = Math.max(0, Math.max(vl + cl, vr + cr));
        if (ratio * Math.max(-sl, sr) > 0.5) {
            throw new IllegalArgumentException("CFL MHD <= 0.5");
        }
        for (int j = 0; j < 7; j++) {
            f[fOff + j] = sl == 0 ? a[j] : sr == 0 ? b[j] : (sr * a[j] - sl * b[j] + sl * sr * (r[rOff + j] - l[lOff + j])) / (sr - sl);
        }
    }

    private static void eulerIntoFlat(
            double[] a, int n, double[] lo, double[] hi, double[] f, double[] out,
            double[] stencilSerial, double[] fScratchASerial, double[] fScratchBSerial,
            double gamma, double bx, double ratio, boolean periodic) {
        ПараллельныеВычисления.forBlocks(n,256,(start,end)->{
            double[] stencil= n<=256?stencilSerial:new double[5], fScratchA=n<=256?fScratchASerial:new double[8], fScratchB=n<=256?fScratchBSerial:new double[8];
            for(int i=start;i<end;i++){Ядро.cancel();
            int off = i * 7;
            fluxInto(a, off, gamma, bx, fScratchA);
            int m2=index(i-2,n,periodic)*7,m1=index(i-1,n,periodic)*7;
            int p1=index(i+1,n,periodic)*7,p2=index(i+2,n,periodic)*7;
            for (int j = 0; j < 7; j++) {
                double u=a[m2+j],v=a[m1+j],w=a[off+j],x=a[p1+j],y=a[p2+j];
                stencil[0]=u;stencil[1]=v;stencil[2]=w;stencil[3]=x;stencil[4]=y;
                hi[off + j] = weno(stencil);
                stencil[0]=y;stencil[1]=x;stencil[3]=v;stencil[4]=u;
                lo[off + j] = weno(stencil);
            }
            try {
                fluxInto(lo, off, gamma, bx, fScratchA);
                fluxInto(hi, off, gamma, bx, fScratchB);
            } catch (ArithmeticException ex) {
                System.arraycopy(a, off, lo, off, 7);
                System.arraycopy(a, off, hi, off, 7);
            }
        }
        });
        ПараллельныеВычисления.forBlocks(n-1,256,(start,end)->{
            double[] fScratchA=n<=256?fScratchASerial:new double[8], fScratchB=n<=256?fScratchBSerial:new double[8];
            for(int i=start + 1;i<end + 1;i++){Ядро.cancel();
            hllMhdIntoAt(hi, (i - 1) * 7, lo, i * 7, gamma, bx, ratio, fScratchA, fScratchB, f, i * 7);
        }
        });
        if (periodic) {
            hllMhdIntoAt(hi, (n - 1) * 7, lo, 0, gamma, bx, ratio, fScratchASerial, fScratchBSerial, f, 0);
            System.arraycopy(f, 0, f, n * 7, 7);
        } else {
            hllMhdIntoAt(a, 0, lo, 0, gamma, bx, ratio, fScratchASerial, fScratchBSerial, f, 0);
            hllMhdIntoAt(hi, (n - 1) * 7, a, (n - 1) * 7, gamma, bx, ratio, fScratchASerial, fScratchBSerial, f, n * 7);
        }
        ПараллельныеВычисления.forBlocks(n,256,(start,end)->{
            double[] fScratchA=n<=256?fScratchASerial:new double[8];
            for(int i=start;i<end;i++){Ядро.cancel();
            int off = i * 7;
            int nextOff = (i + 1) * 7;
            for (int j = 0; j < 7; j++) {
                out[off + j] = a[off + j] - ratio * (f[nextOff + j] - f[off + j]);
            }
            fluxInto(out, off, gamma, bx, fScratchA);
        }
        });
    }

    public static double[] evolveFlat(double[] a, int n, double gamma, double bx, double dx, double dt, int steps, boolean periodic) {
        if (n == 0 || a.length != Math.multiplyExact(n, 7)
                || !(gamma > 1 && dx > 0 && dt >= 0 && Double.isFinite(gamma) && Double.isFinite(dx) && Double.isFinite(dt) && Double.isFinite(bx))
                || steps < 0) {
            throw new IllegalArgumentException();
        }
        double[] fScratchA = new double[8];
        double[] fScratchB = new double[8];
        for (double q : a) {
            if (!Double.isFinite(q)) {
                throw new IllegalArgumentException();
            }
        }
        for (int i = 0; i < n; i++) {
            fluxInto(a, i * 7, gamma, bx, fScratchA);
        }
        if (dt == 0 || steps == 0) {
            return a.clone();
        }
        double[] lo = new double[n * 7];
        double[] hi = new double[n * 7];
        double[] f = new double[(n + 1) * 7];
        double[] b = new double[n * 7];
        double[] c = new double[n * 7];
        double[] cur = a.clone();
        double[] stencil = new double[5];
        double ratio = dt / dx;
        for (int k = 0; k < steps; k++) {
            eulerIntoFlat(cur, n, lo, hi, f, b, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            eulerIntoFlat(b, n, lo, hi, f, c, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            for (int i = 0; i < cur.length; i++) {
                c[i] = cur[i] + 0.25 * (c[i] - cur[i]);
            }
            eulerIntoFlat(c, n, lo, hi, f, b, stencil, fScratchA, fScratchB, gamma, bx, ratio, periodic);
            for (int i = 0; i < cur.length; i++) {
                cur[i] = cur[i] + (2.0 / 3.0) * (b[i] - cur[i]);
            }
            for (int i = 0; i < n; i++) {
                fluxInto(cur, i * 7, gamma, bx, fScratchA);
            }
        }
        return cur;
    }
}
