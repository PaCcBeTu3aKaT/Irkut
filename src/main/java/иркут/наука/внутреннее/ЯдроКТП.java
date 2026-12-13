package иркут.наука.внутреннее;

import java.util.Arrays;
import java.util.Random;

public final class ЯдроКТП {
    private ЯдроКТП() {}

    public static void adjointInto(double[] a, int aOff, double[] out, int outOff) {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                int src = aOff + 2 * (3 * j + i);
                int dst = outOff + 2 * (3 * i + j);
                out[dst] = a[src];
                out[dst + 1] = -a[src + 1];
            }
        }
    }

    public static double[] adjoint(double[] a) {
        double[] b = new double[18];
        adjointInto(a, 0, b, 0);
        return b;
    }

    public static void multiplyInto(double[] a, int aOff, double[] b, int bOff, double[] out, int outOff) {
        for (int i = 0; i < 3; i++) {
            int rowA = aOff + 6 * i;
            int rowOut = outOff + 6 * i;
            for (int j = 0; j < 3; j++) {
                double re = 0;
                double im = 0;
                for (int k = 0; k < 3; k++) {
                    double ar = a[rowA + 2 * k];
                    double ai = a[rowA + 2 * k + 1];
                    double br = b[bOff + 2 * (3 * k + j)];
                    double bi = b[bOff + 2 * (3 * k + j) + 1];
                    re += ar * br - ai * bi;
                    im += ar * bi + ai * br;
                }
                out[rowOut + 2 * j] = re;
                out[rowOut + 2 * j + 1] = im;
            }
        }
    }

    public static double[] multiply(double[] a, double[] b) {
        double[] c = new double[18];
        multiplyInto(a, 0, b, 0, c, 0);
        return c;
    }

    public static void validate(double[] a) {
        validateAt(a, 0);
    }

    public static void validateAt(double[] a, int off) {
        if (a.length - off < 18 || (off == 0 && a.length != 18 && a.length % 18 != 0)) {
            throw new IllegalArgumentException("SU(3) shape");
        }
        for (int i = 0; i < 18; i++) {
            if (!Double.isFinite(a[off + i])) {
                throw new IllegalArgumentException();
            }
        }
        // Check U * U^dagger == I without heap allocations
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                double re = 0;
                double im = 0;
                for (int k = 0; k < 3; k++) {
                    double ar = a[off + 2 * (3 * i + k)];
                    double ai = a[off + 2 * (3 * i + k) + 1];
                    double br = a[off + 2 * (3 * j + k)];
                    double bi = -a[off + 2 * (3 * j + k) + 1];
                    re += ar * br - ai * bi;
                    im += ar * bi + ai * br;
                }
                double target = (i == j) ? 1.0 : 0.0;
                if (!(Math.abs(re - target) <= 1e-9 && Math.abs(im) <= 1e-9)) {
                    throw new IllegalArgumentException("Unitary");
                }
            }
        }
        double re = 0;
        double im = 0;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (i == j) {
                    continue;
                }
                int k = 3 - i - j;
                int sgn = (i == 0 && j == 1 || i == 1 && j == 2 || i == 2 && j == 0) ? 1 : -1;
                int x = off + 2 * i;
                int y = off + 2 * (3 + j);
                int z = off + 2 * (6 + k);
                double v = a[x] * a[y] - a[x + 1] * a[y + 1];
                double w = a[x] * a[y + 1] + a[x + 1] * a[y];
                re += sgn * (v * a[z] - w * a[z + 1]);
                im += sgn * (v * a[z + 1] + w * a[z]);
            }
        }
        if (!(Math.hypot(re - 1, im) <= 1e-9)) {
            throw new IllegalArgumentException("det !=1");
        }
    }

    private static void validateLinks(double[][] u, int[] sh) {
        if (u.length != Math.multiplyExact(Сетка.size(sh), sh.length)) {
            throw new IllegalArgumentException();
        }
        for (double[] row : u) {
            validate(row);
        }
    }

    private static void setIdentity(double[] a) {
        Arrays.fill(a, 0.0);
        a[0] = 1.0;
        a[8] = 1.0;
        a[16] = 1.0;
    }

    public static double[] loop(double[][] u, int[] sh, int start, double[] path) {
        validateLinks(u, sh);
        double[] cur = new double[18];
        double[] next = new double[18];
        double[] adj = new double[18];
        return loopValidated(u, sh, Сетка.stride(sh), start, path, cur, next, adj);
    }

    private static double[] loopValidated(
            double[][] u, int[] sh, int[] st, int start, double[] path,
            double[] cur, double[] next, double[] adj) {
        int n = Сетка.size(sh);
        int d = sh.length;
        if (start < 0 || start >= n) {
            throw new IllegalArgumentException();
        }
        int at = start;
        setIdentity(cur);
        for (double z : path) {
            int k = (int) z;
            if (z != k || k == 0 || k > d || k < -d) {
                throw new IllegalArgumentException("Direction");
            }
            int axis = Math.abs(k) - 1;
            if (k > 0) {
                multiplyInto(cur, 0, u[at * d + axis], 0, next, 0);
                at = Сетка.neighbor(at, axis, 1, sh, st);
            } else {
                at = Сетка.neighbor(at, axis, -1, sh, st);
                adjointInto(u[at * d + axis], 0, adj, 0);
                multiplyInto(cur, 0, adj, 0, next, 0);
            }
            double[] tmp = cur;
            cur = next;
            next = tmp;
        }
        if (at != start) {
            throw new IllegalArgumentException("Path is not closed");
        }
        return new double[]{(cur[0] + cur[8] + cur[16]) / 3, (cur[1] + cur[9] + cur[17]) / 3};
    }

    public static double[] polyakov(double[][] u, int[] sh, int axis) {
        validateLinks(u, sh);
        if (axis < 0 || axis >= sh.length) {
            throw new IllegalArgumentException();
        }
        int[] st = Сетка.stride(sh);
        double[] path = new double[sh[axis]];
        Arrays.fill(path, axis + 1);
        double[] cur = new double[18];
        double[] next = new double[18];
        double[] adj = new double[18];
        double[] a = new double[2];
        int count = 0;
        int n = Сетка.size(sh);
        for (int i = 0; i < n; i++) {
            if (i / st[axis] % sh[axis] == 0) {
                double[] q = loopValidated(u, sh, st, i, path, cur, next, adj);
                a[0] += q[0];
                a[1] += q[1];
                count++;
            }
        }
        a[0] /= count;
        a[1] /= count;
        return a;
    }

    public static double[] normal(double[][] d, double[] x) {
        int n = d.length;
        if (n < 1 || x.length != 2 * n) {
            throw new IllegalArgumentException();
        }
        double[] y = new double[2 * n];
        double[] z = new double[2 * n];
        normalInto(d, x, y, z);
        return z;
    }

    private static void normalInto(double[][] d, double[] x, double[] y, double[] z) {
        int n = d.length;
        Arrays.fill(y, 0.0);
        Arrays.fill(z, 0.0);
        for (int i = 0; i < n; i++) {
            double[] di = d[i];
            if (di.length != 2 * n) {
                throw new IllegalArgumentException();
            }
            double yr = 0;
            double yi = 0;
            for (int j = 0; j < n; j++) {
                double a = di[2 * j];
                double b = di[2 * j + 1];
                double xr = x[2 * j];
                double xi = x[2 * j + 1];
                yr += a * xr - b * xi;
                yi += a * xi + b * xr;
            }
            y[2 * i] = yr;
            y[2 * i + 1] = yi;
        }
        for (int j = 0; j < n; j++) {
            double[] dj = d[j];
            double yr = y[2 * j];
            double yi = y[2 * j + 1];
            for (int i = 0; i < n; i++) {
                double a = dj[2 * i];
                double b = dj[2 * i + 1];
                z[2 * i] += a * yr + b * yi;
                z[2 * i + 1] += a * yi - b * yr;
            }
        }
    }

    public static double[] normalSolve(double[][] d, double[] b, double tol, int iterations) {
        int n = b.length;
        if (d.length < 1 || n != 2 * d.length || !(tol > 0 && tol < 1 && Double.isFinite(tol)) || iterations < 1) {
            throw new IllegalArgumentException();
        }
        for (double[] a : d) {
            if (a.length != n) {
                throw new IllegalArgumentException();
            }
            for (double z : a) {
                if (!Double.isFinite(z)) {
                    throw new IllegalArgumentException();
                }
            }
        }
        double[] x = new double[n];
        double[] r = b.clone();
        double[] p = b.clone();
        double[] ap = new double[n];
        double[] scratchY = new double[n];
        double rr = Ядро.dotSimd(r, r);
        double target = tol * Ядро.norm(b);
        if (!Double.isFinite(rr) || !Double.isFinite(target)) {
            throw new IllegalArgumentException();
        }
        if (rr == 0) {
            if (Ядро.norm(b) == 0) {
                return x;
            }
            throw new ArithmeticException("Underflow in CG norm");
        }
        for (int k = 0; k < iterations; k++) {
            Ядро.cancel();
            normalInto(d, p, scratchY, ap);
            double pp = Ядро.dotSimd(p, ap);
            if (!(pp > 0 && Double.isFinite(pp))) {
                throw new ArithmeticException("Non-positive normal operator");
            }
            double a = rr / pp;
            Ядро.axpyInto(a, p, x);
            Ядро.axpyInto(-a, ap, r);
            if (Ядро.norm(r) <= target) {
                normalInto(d, x, scratchY, ap);
                for (int i = 0; i < n; i++) {
                    r[i] = b[i] - ap[i];
                }
                if (Ядро.norm(r) <= target) {
                    return x;
                }
                System.arraycopy(r, 0, p, 0, n);
                rr = Ядро.dotSimd(r, r);
                continue;
            }
            double next = Ядро.dotSimd(r, r);
            if (!(next > 0 && Double.isFinite(next))) {
                throw new ArithmeticException();
            }
            double beta = next / rr;
            for (int i = 0; i < n; i++) {
                p[i] = r[i] + beta * p[i];
            }
            rr = next;
        }
        throw new ArithmeticException("CG did not converge");
    }

    private static double potential(double x, double m, double l) {
        return .5 * m * x * x + l / 24 * x * x * x * x;
    }

    private static void scalarCheck(double[] x, int[] sh, double m, double l) {
        if (x.length != Сетка.size(sh) || !Double.isFinite(m) || !(l >= 0 && Double.isFinite(l)) || l == 0 && m <= 0) {
            throw new IllegalArgumentException();
        }
        for (double a : x) {
            if (!Double.isFinite(a)) {
                throw new IllegalArgumentException();
            }
        }
    }

    public static double scalarAction(double[] x, int[] sh, double m, double l) {
        scalarCheck(x, sh, m, l);
        int[] st = Сетка.stride(sh);
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += potential(x[i], m, l);
            for (int k = 0; k < sh.length; k++) {
                double a = x[Сетка.neighbor(i, k, 1, sh, st)] - x[i];
                s += .5 * a * a;
            }
        }
        return s;
    }

    public static double[] scalarMetropolis(double[] input, int[] sh, double m, double l, double proposal, int sweeps, long seed) {
        scalarCheck(input, sh, m, l);
        if (!(proposal > 0 && Double.isFinite(proposal)) || sweeps < 0) {
            throw new IllegalArgumentException();
        }
        double[] x = input.clone();
        int[] st = Сетка.stride(sh);
        Random rng = new Random(seed);
        for (int s = 0; s < sweeps; s++) {
            Ядро.cancel();
            for (int i = 0; i < x.length; i++) {
                double a = x[i];
                double b = a + proposal * rng.nextGaussian();
                double delta = potential(b, m, l) - potential(a, m, l);
                for (int k = 0; k < sh.length; k++) {
                    if (sh[k] > 1) {
                        for (int sign = -1; sign <= 1; sign += 2) {
                            double y = x[Сетка.neighbor(i, k, sign, sh, st)];
                            delta += .5 * ((b - y) * (b - y) - (a - y) * (a - y));
                        }
                    }
                }
                if (Double.isFinite(delta) && Math.log(rng.nextDouble()) < -delta) {
                    x[i] = b;
                }
            }
        }
        return x;
    }

    public static double u1(double[][] u, int[] sh, double beta, double[][] grad) {
        int n = Сетка.size(sh);
        int d = sh.length;
        if (u.length != n || d < 2 || !(beta >= 0 && Double.isFinite(beta))) {
            throw new IllegalArgumentException();
        }
        for (double[] row : u) {
            if (row.length != d) {
                throw new IllegalArgumentException();
            }
            for (double x : row) {
                if (!Double.isFinite(x)) {
                    throw new IllegalArgumentException();
                }
            }
        }
        int[] st = Сетка.stride(sh);
        double s = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < d; j++) {
                for (int k = j + 1; k < d; k++) {
                    int x = Сетка.neighbor(i, j, 1, sh, st);
                    int y = Сетка.neighbor(i, k, 1, sh, st);
                    double theta = u[i][j] + u[x][k] - u[y][j] - u[i][k];
                    s += beta * (1 - Math.cos(theta));
                    if (grad != null) {
                        double z = beta * Math.sin(theta);
                        grad[i][j] += z;
                        grad[x][k] += z;
                        grad[y][j] -= z;
                        grad[i][k] -= z;
                    }
                }
            }
        }
        return s;
    }

    public static double wilsonAction(double[][] u, int[] sh, double beta) {
        validateLinks(u, sh);
        int d = sh.length;
        int n = Сетка.size(sh);
        if (d < 2 || !(beta >= 0 && Double.isFinite(beta))) {
            throw new IllegalArgumentException();
        }
        int[] st = Сетка.stride(sh);
        double[] p1 = new double[18];
        double[] p2 = new double[18];
        double[] adj = new double[18];
        double result = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < d; j++) {
                int x = Сетка.neighbor(i, j, 1, sh, st);
                for (int k = j + 1; k < d; k++) {
                    int y = Сетка.neighbor(i, k, 1, sh, st);
                    multiplyInto(u[i * d + j], 0, u[x * d + k], 0, p1, 0);
                    adjointInto(u[y * d + j], 0, adj, 0);
                    multiplyInto(p1, 0, adj, 0, p2, 0);
                    adjointInto(u[i * d + k], 0, adj, 0);
                    multiplyInto(p2, 0, adj, 0, p1, 0);
                    result += 1.0 - (p1[0] + p1[8] + p1[16]) / 3.0;
                }
            }
        }
        return beta * result;
    }

    public static double wilsonActionFlat(double[] u, int[] sh, double beta) {
        int d = sh.length;
        int n = Сетка.size(sh);
        if (d < 2 || !(beta >= 0 && Double.isFinite(beta))) {
            throw new IllegalArgumentException();
        }
        int links = Math.multiplyExact(n, d);
        if (u.length != Math.multiplyExact(links, 18)) {
            throw new IllegalArgumentException();
        }
        for (int l = 0; l < links; l++) {
            validateAt(u, l * 18);
        }
        int[] st = Сетка.stride(sh);
        double[] sums=new double[1+(n-1)/128];
        ПараллельныеВычисления.forBlocks(n,128,(lo,hi)->{
        double[] p1 = new double[18];
        double[] p2 = new double[18];
        double[] adj = new double[18];
        double result = 0;
        for (int i = lo; i < hi; i++) {
            Ядро.cancel();
            for (int j = 0; j < d; j++) {
                int x = Сетка.neighbor(i, j, 1, sh, st);
                int off1 = (i * d + j) * 18;
                for (int k = j + 1; k < d; k++) {
                    int y = Сетка.neighbor(i, k, 1, sh, st);
                    int off2 = (x * d + k) * 18;
                    int off3 = (y * d + j) * 18;
                    int off4 = (i * d + k) * 18;
                    multiplyInto(u, off1, u, off2, p1, 0);
                    adjointInto(u, off3, adj, 0);
                    multiplyInto(p1, 0, adj, 0, p2, 0);
                    double tr0=0,tr1=0,tr2=0;
                    for(int t=0;t<6;t+=2){
                        tr0+=p2[t]*u[off4+t]-p2[t+1]*(-u[off4+t+1]);
                        tr1+=p2[6+t]*u[off4+6+t]-p2[7+t]*(-u[off4+7+t]);
                        tr2+=p2[12+t]*u[off4+12+t]-p2[13+t]*(-u[off4+13+t]);
                    }
                    result += 1.0 - (tr0 + tr1 + tr2) / 3.0;
                }
            }
        }
        sums[lo/128]=result;
        });
        double result=0;for(double part:sums)result+=part;
        return beta * result;
    }

    public static double[] gaugeTransformSU3Flat(double[] links, double[] gauge, int[] sh) {
        int d = sh.length;
        int n = Сетка.size(sh);
        if (d < 1 || gauge.length != Math.multiplyExact(n, 18) || links.length != Math.multiplyExact(Math.multiplyExact(n, d), 18)) {
            throw new IllegalArgumentException();
        }
        for (int i = 0; i < n * d; i++) {
            validateAt(links, i * 18);
        }
        for (int i = 0; i < n; i++) {
            validateAt(gauge, i * 18);
        }
        int[] st = Сетка.stride(sh);
        double[] out = new double[links.length];
        double[] tmp = new double[18];
        double[] adj = new double[18];
        for (int i = 0; i < n; i++) {
            int gi = i * 18;
            for (int k = 0; k < d; k++) {
                int linkOff = (i * d + k) * 18;
                int j = Сетка.neighbor(i, k, 1, sh, st);
                multiplyInto(gauge, gi, links, linkOff, tmp, 0);
                adjointInto(gauge, j * 18, adj, 0);
                multiplyInto(tmp, 0, adj, 0, out, linkOff);
            }
        }
        return out;
    }

    private static void validateLinksFlat(double[] u, int[] sh) {
        int links = Math.multiplyExact(Сетка.size(sh), sh.length);
        if (u.length != Math.multiplyExact(links, 18)) {
            throw new IllegalArgumentException();
        }
        for (int i = 0; i < links; i++) {
            validateAt(u, i * 18);
        }
    }

    private static double[] loopValidatedFlat(
            double[] u, int[] sh, int[] st, int start, double[] path,
            double[] cur, double[] next, double[] adj) {
        int n = Сетка.size(sh);
        int d = sh.length;
        if (start < 0 || start >= n) {
            throw new IllegalArgumentException();
        }
        int at = start;
        setIdentity(cur);
        for (double z : path) {
            int k = (int) z;
            if (z != k || k == 0 || k > d || k < -d) {
                throw new IllegalArgumentException("Direction");
            }
            int axis = Math.abs(k) - 1;
            if (k > 0) {
                multiplyInto(cur, 0, u, (at * d + axis) * 18, next, 0);
                at = Сетка.neighbor(at, axis, 1, sh, st);
            } else {
                at = Сетка.neighbor(at, axis, -1, sh, st);
                adjointInto(u, (at * d + axis) * 18, adj, 0);
                multiplyInto(cur, 0, adj, 0, next, 0);
            }
            double[] tmp = cur;
            cur = next;
            next = tmp;
        }
        if (at != start) {
            throw new IllegalArgumentException("Path is not closed");
        }
        return new double[]{(cur[0] + cur[8] + cur[16]) / 3, (cur[1] + cur[9] + cur[17]) / 3};
    }

    public static double[] loopFlat(double[] u, int[] sh, int start, double[] path) {
        validateLinksFlat(u, sh);
        double[] cur = new double[18];
        double[] next = new double[18];
        double[] adj = new double[18];
        return loopValidatedFlat(u, sh, Сетка.stride(sh), start, path, cur, next, adj);
    }

    public static double[] polyakovFlat(double[] u, int[] sh, int axis) {
        validateLinksFlat(u, sh);
        if (axis < 0 || axis >= sh.length) {
            throw new IllegalArgumentException();
        }
        int[] st = Сетка.stride(sh);
        double[] path = new double[sh[axis]];
        Arrays.fill(path, axis + 1);
        double[] cur = new double[18];
        double[] next = new double[18];
        double[] adj = new double[18];
        double[] a = new double[2];
        int count = 0;
        int n = Сетка.size(sh);
        for (int i = 0; i < n; i++) {
            if (i / st[axis] % sh[axis] == 0) {
                double[] q = loopValidatedFlat(u, sh, st, i, path, cur, next, adj);
                a[0] += q[0];
                a[1] += q[1];
                count++;
            }
        }
        a[0] /= count;
        a[1] /= count;
        return a;
    }

    public static double u1Flat(double[] u, int[] sh, double beta, double[] grad) {
        int n = Сетка.size(sh);
        int d = sh.length;
        int nd = Math.multiplyExact(n, d);
        if (u.length != nd || d < 2 || !(beta >= 0 && Double.isFinite(beta)) || (grad != null && grad.length != nd)) {
            throw new IllegalArgumentException();
        }
        for (double x : u) {
            if (!Double.isFinite(x)) {
                throw new IllegalArgumentException();
            }
        }
        int[] st = Сетка.stride(sh);
        double s = 0;
        for (int i = 0; i < n; i++) {
            int row = i * d;
            for (int j = 0; j < d; j++) {
                for (int k = j + 1; k < d; k++) {
                    int x = Сетка.neighbor(i, j, 1, sh, st);
                    int y = Сетка.neighbor(i, k, 1, sh, st);
                    double theta = u[row + j] + u[x * d + k] - u[y * d + j] - u[row + k];
                    s += beta * (1 - Math.cos(theta));
                    if (grad != null) {
                        double z = beta * Math.sin(theta);
                        grad[row + j] += z;
                        grad[x * d + k] += z;
                        grad[y * d + j] -= z;
                        grad[row + k] -= z;
                    }
                }
            }
        }
        return s;
    }

    private static void normalIntoFlat(double[] d, int n, double[] x, double[] y, double[] z) {
        int stride = 2 * n;
        Arrays.fill(z, 0.0);
        for (int i = 0; i < n; i++) {
            int row = i * stride;
            double yr = 0;
            double yi = 0;
            for (int j = 0; j < n; j++) {
                double a = d[row + 2 * j];
                double b = d[row + 2 * j + 1];
                double xr = x[2 * j];
                double xi = x[2 * j + 1];
                yr += a * xr - b * xi;
                yi += a * xi + b * xr;
            }
            y[2 * i] = yr;
            y[2 * i + 1] = yi;
        }
        for (int j = 0; j < n; j++) {
            int row = j * stride;
            double yr = y[2 * j];
            double yi = y[2 * j + 1];
            for (int i = 0; i < n; i++) {
                double a = d[row + 2 * i];
                double b = d[row + 2 * i + 1];
                z[2 * i] += a * yr + b * yi;
                z[2 * i + 1] += a * yi - b * yr;
            }
        }
    }

    public static double[] normalSolveFlat(double[] d, int n, double[] b, double tol, int iterations) {
        int len = b.length;
        if (n < 1 || len != 2 * n || d.length != Math.multiplyExact(n, len)
                || !(tol > 0 && tol < 1 && Double.isFinite(tol)) || iterations < 1) {
            throw new IllegalArgumentException();
        }
        for (double z : d) {
            if (!Double.isFinite(z)) {
                throw new IllegalArgumentException();
            }
        }
        double[] x = new double[len];
        double[] r = b.clone();
        double[] p = b.clone();
        double[] ap = new double[len];
        double[] scratchY = new double[len];
        double rr = Ядро.dotSimd(r, r);
        double target = tol * Ядро.norm(b);
        if (!Double.isFinite(rr) || !Double.isFinite(target)) {
            throw new IllegalArgumentException();
        }
        if (rr == 0) {
            if (Ядро.norm(b) == 0) {
                return x;
            }
            throw new ArithmeticException("Underflow in CG norm");
        }
        for (int k = 0; k < iterations; k++) {
            Ядро.cancel();
            normalIntoFlat(d, n, p, scratchY, ap);
            double pp = Ядро.dotSimd(p, ap);
            if (!(pp > 0 && Double.isFinite(pp))) {
                throw new ArithmeticException("Non-positive normal operator");
            }
            double a = rr / pp;
            Ядро.axpyInto(a, p, x);
            Ядро.axpyInto(-a, ap, r);
            if (Ядро.norm(r) <= target) {
                normalIntoFlat(d, n, x, scratchY, ap);
                for (int i = 0; i < len; i++) {
                    r[i] = b[i] - ap[i];
                }
                if (Ядро.norm(r) <= target) {
                    return x;
                }
                System.arraycopy(r, 0, p, 0, len);
                rr = Ядро.dotSimd(r, r);
                continue;
            }
            double next = Ядро.dotSimd(r, r);
            if (!(next > 0 && Double.isFinite(next))) {
                throw new ArithmeticException();
            }
            double beta = next / rr;
            for (int i = 0; i < len; i++) {
                p[i] = r[i] + beta * p[i];
            }
            rr = next;
        }
        throw new ArithmeticException("CG did not converge");
    }
}
