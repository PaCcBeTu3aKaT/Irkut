package иркут.наука.внутреннее;

import java.util.Arrays;
import java.util.function.IntToDoubleFunction;

public final class ЯдроСверхпроводимости {
    private ЯдроСверхпроводимости() {}

    public static double bcsSum(double[] energies, double[] weights, double delta, double temp) {
        if (energies.length != weights.length) {
            throw new IllegalArgumentException();
        }
        return bcsSum(energies.length, i -> energies[i], i -> weights[i], delta, temp);
    }

    public static double bcsSum(int n, IntToDoubleFunction energies, IntToDoubleFunction weights, double delta, double temp) {
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double energy = energies.applyAsDouble(i);
            double e = delta == 0 ? Math.abs(energy) : Math.hypot(energy, delta);
            double w = weights.applyAsDouble(i);
            if (!(w >= 0 && Double.isFinite(w) && Double.isFinite(e))) {
                throw new IllegalArgumentException();
            }
            if (w == 0) {
                continue;
            }
            double q = e == 0
                    ? (temp == 0 ? Double.POSITIVE_INFINITY : 1.0 / (4.0 * temp))
                    : (temp == 0 ? 1.0 : Math.tanh(e / (2.0 * temp))) / (2.0 * e);
            sum += w * q;
        }
        return sum;
    }

    private static void validate(double[][] a, int[] shape, int multiplier) {
        Ядро.require(a.length == Сетка.size(shape));
        int w = Math.multiplyExact(multiplier, Math.addExact(shape.length, 2));
        for (double[] row : a) {
            Ядро.require(row.length == w);
            Ядро.finite(row);
        }
    }

    private static void validateFlat(double[] a, int[] shape, int multiplier) {
        int n = Сетка.size(shape);
        int w = Math.multiplyExact(multiplier, Math.addExact(shape.length, 2));
        Ядро.require(a.length == Math.multiplyExact(n, w));
        Ядро.finite(a);
    }

    private static void params(double alpha, double beta, double k, double magnetic) {
        Ядро.finite(alpha, beta, k, magnetic);
        Ядро.require(beta > 0 && k >= 0 && magnetic > 0);
    }

    private static double curl(double[][] a, int i, int j, int k, int[] shape, int[] stride) {
        int x = Сетка.neighbor(i, j, 1, shape, stride);
        int y = Сетка.neighbor(i, k, 1, shape, stride);
        return a[i][2 + j] + a[x][2 + k] - a[y][2 + j] - a[i][2 + k];
    }

    public static double energy(double[][] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validate(a, shape, 1);
        params(alpha, beta, k, magnetic);
        return potential(a, shape, Сетка.stride(shape), alpha, beta, k, magnetic);
    }

    public static double energyFlat(double[] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validateFlat(a, shape, 1);
        params(alpha, beta, k, magnetic);
        return potentialFlat(a, shape, Сетка.stride(shape), shape.length + 2, alpha, beta, k, magnetic);
    }

    private static double potential(double[][] a, int[] shape, int[] stride, double alpha, double beta, double k, double magnetic) {
        double sum = 0;
        int d = shape.length;
        for (int i = 0; i < a.length; i++) {
            double r = a[i][0];
            double v = a[i][1];
            double q = r * r + v * v;
            sum += alpha * q + 0.5 * beta * q * q;
            for (int j = 0; j < d; j++) {
                int n = Сетка.neighbor(i, j, 1, shape, stride);
                double c = Math.cos(a[i][2 + j]);
                double s = Math.sin(a[i][2 + j]);
                double x = c * a[n][0] - s * a[n][1] - r;
                double y = s * a[n][0] + c * a[n][1] - v;
                sum += k * (x * x + y * y);
            }
            for (int j = 0; j < d; j++) {
                for (int l = j + 1; l < d; l++) {
                    double b = curl(a, i, j, l, shape, stride);
                    sum += 0.5 * magnetic * b * b;
                }
            }
        }
        return Ядро.checkedFinite(sum, "Энергия GL");
    }

    private static double potentialFlat(
            double[] a, int[] shape, int[] stride, int rowStride,
            double alpha, double beta, double k, double magnetic) {
        int d = shape.length;
        int sites = a.length / rowStride;
        double[] sums=new double[1+(sites-1)/256];
        ПараллельныеВычисления.forBlocks(sites,256,(lo,hi)->{
        double sum = 0;
        for (int i = lo; i < hi; i++) {
            Ядро.cancel();
            int off = i * rowStride;
            double r = a[off];
            double v = a[off + 1];
            double q = r * r + v * v;
            sum += alpha * q + 0.5 * beta * q * q;
            for (int j = 0; j < d; j++) {
                int nOff = Сетка.neighbor(i, j, 1, shape, stride) * rowStride;
                double c = Math.cos(a[off + 2 + j]);
                double s = Math.sin(a[off + 2 + j]);
                double x = c * a[nOff] - s * a[nOff + 1] - r;
                double y = s * a[nOff] + c * a[nOff + 1] - v;
                sum += k * (x * x + y * y);
            }
            for (int j = 0; j < d; j++) {
                int xOff = Сетка.neighbor(i, j, 1, shape, stride) * rowStride;
                for (int l = j + 1; l < d; l++) {
                    int yOff = Сетка.neighbor(i, l, 1, shape, stride) * rowStride;
                    double b = a[off + 2 + j] + a[xOff + 2 + l] - a[yOff + 2 + j] - a[off + 2 + l];
                    sum += 0.5 * magnetic * b * b;
                }
            }
        }
        sums[lo/256]=sum;
        });
        double sum=0;for(double part:sums)sum+=part;
        return Ядро.checkedFinite(sum, "Энергия GL");
    }

    public static double[][] gradient(double[][] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validate(a, shape, 1);
        params(alpha, beta, k, magnetic);
        double[][] g = new double[a.length][shape.length + 2];
        gradInto(a, g, shape, Сетка.stride(shape), alpha, beta, k, magnetic);
        return g;
    }

    public static double[] gradientFlat(double[] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validateFlat(a, shape, 1);
        params(alpha, beta, k, magnetic);
        double[] g = new double[a.length];
        gradIntoFlat(a, g, shape, Сетка.stride(shape), shape.length + 2, alpha, beta, k, magnetic);
        return g;
    }

    private static void gradInto(
            double[][] a, double[][] g, int[] shape, int[] stride,
            double alpha, double beta, double k, double magnetic) {
        int d = shape.length;
        for (double[] row : g) {
            Arrays.fill(row, 0.0);
        }
        for (int i = 0; i < a.length; i++) {
            double r = a[i][0];
            double v = a[i][1];
            double reaction = alpha + beta * (r * r + v * v);
            g[i][0] += 2 * reaction * r;
            g[i][1] += 2 * reaction * v;
            for (int j = 0; j < d; j++) {
                int n = Сетка.neighbor(i, j, 1, shape, stride);
                double c = Math.cos(a[i][j + 2]);
                double s = Math.sin(a[i][j + 2]);
                double u = c * a[n][0] - s * a[n][1];
                double w = s * a[n][0] + c * a[n][1];
                double x = u - r;
                double y = w - v;
                g[i][0] -= 2 * k * x;
                g[i][1] -= 2 * k * y;
                g[n][0] += 2 * k * (c * x + s * y);
                g[n][1] += 2 * k * (-s * x + c * y);
                g[i][j + 2] += 2 * k * (r * w - v * u);
            }
            for (int j = 0; j < d; j++) {
                for (int l = j + 1; l < d; l++) {
                    double b = magnetic * curl(a, i, j, l, shape, stride);
                    int x = Сетка.neighbor(i, j, 1, shape, stride);
                    int y = Сетка.neighbor(i, l, 1, shape, stride);
                    g[i][j + 2] += b;
                    g[x][l + 2] += b;
                    g[y][j + 2] -= b;
                    g[i][l + 2] -= b;
                }
            }
        }
        for (double[] row : g) {
            Ядро.finite(row);
        }
    }

    private static void gradIntoFlat(
            double[] a, double[] g, int[] shape, int[] stride, int rowStride,
            double alpha, double beta, double k, double magnetic) {
        int d = shape.length;
        int w = d + 2;
        int sites = a.length / rowStride;
        Arrays.fill(g, 0.0);
        int[] next=new int[d];
        for (int i = 0; i < sites; i++) {
            int off = i * rowStride;
            int gOff = i * w;
            double r = a[off];
            double v = a[off + 1];
            double reaction = alpha + beta * (r * r + v * v);
            g[gOff] += 2 * reaction * r;
            g[gOff + 1] += 2 * reaction * v;
            for (int j = 0; j < d; j++) {
                int nIdx = Сетка.neighbor(i, j, 1, shape, stride);
                next[j]=nIdx;
                int nOff = nIdx * rowStride;
                int gnOff = nIdx * w;
                double c = Math.cos(a[off + j + 2]);
                double s = Math.sin(a[off + j + 2]);
                double nr = a[nOff];
                double nv = a[nOff + 1];
                double u = c * nr - s * nv;
                double ww = s * nr + c * nv;
                double x = u - r;
                double y = ww - v;
                g[gOff] -= 2 * k * x;
                g[gOff + 1] -= 2 * k * y;
                g[gnOff] += 2 * k * (c * x + s * y);
                g[gnOff + 1] += 2 * k * (-s * x + c * y);
                g[gOff + j + 2] += 2 * k * (r * ww - v * u);
            }
            for (int j = 0; j < d; j++) {
                int xIdx = next[j];
                int xOff = xIdx * rowStride;
                int gxOff = xIdx * w;
                for (int l = j + 1; l < d; l++) {
                    int yIdx = next[l];
                    int yOff = yIdx * rowStride;
                    int gyOff = yIdx * w;
                    double b = magnetic * (a[off + 2 + j] + a[xOff + 2 + l] - a[yOff + 2 + j] - a[off + 2 + l]);
                    g[gOff + j + 2] += b;
                    g[gxOff + l + 2] += b;
                    g[gyOff + j + 2] -= b;
                    g[gOff + l + 2] -= b;
                }
            }
        }
        Ядро.finite(g);
    }

    private static double[][] copy(double[][] a) {
        double[][] b = new double[a.length][];
        for (int i = 0; i < a.length; i++) {
            b[i] = a[i].clone();
        }
        return b;
    }

    public static double[][] relax(double[][] initial, int[] shape, double alpha, double beta, double k, double magnetic, double step, int steps) {
        return relaxOwned(copy(initial), shape, alpha, beta, k, magnetic, step, steps);
    }

    public static double[][] relaxOwned(double[][] a, int[] shape, double alpha, double beta, double k, double magnetic, double step, int steps) {
        validate(a, shape, 1);
        params(alpha, beta, k, magnetic);
        Ядро.require(step > 0 && Double.isFinite(step) && steps >= 0);
        int[] stride = Сетка.stride(shape);
        double energy = potential(a, shape, stride, alpha, beta, k, magnetic);
        if (steps == 0) {
            return a;
        }
        int w = shape.length + 2;
        double[][] b = new double[a.length][w];
        double[][] g = new double[a.length][w];
        for (int t = 0; t < steps; t++) {
            Ядро.cancel();
            gradInto(a, g, shape, stride, alpha, beta, k, magnetic);
            boolean ok = false;
            for (double h = step; h > step * 1e-12 && h > 0; h *= 0.5) {
                for (int i = 0; i < a.length; i++) {
                    for (int j = 0; j < w; j++) {
                        b[i][j] = a[i][j] - h * g[i][j];
                    }
                }
                double e;
                try {
                    e = potential(b, shape, stride, alpha, beta, k, magnetic);
                } catch (ArithmeticException ex) {
                    continue;
                }
                if (e <= energy) {
                    double[][] swap = a;
                    a = b;
                    b = swap;
                    energy = e;
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                throw new ArithmeticException("Нет спуска GL");
            }
        }
        return a;
    }

    public static double[] relaxFlat(double[] a, int[] shape, double alpha, double beta, double k, double magnetic, double step, int steps) {
        validateFlat(a, shape, 1);
        params(alpha, beta, k, magnetic);
        Ядро.require(step > 0 && Double.isFinite(step) && steps >= 0);
        int[] stride = Сетка.stride(shape);
        int w = shape.length + 2;
        double energy = potentialFlat(a, shape, stride, w, alpha, beta, k, magnetic);
        if (steps == 0) {
            return a;
        }
        double[] b = new double[a.length];
        double[] g = new double[a.length];
        for (int t = 0; t < steps; t++) {
            Ядро.cancel();
            gradIntoFlat(a, g, shape, stride, w, alpha, beta, k, magnetic);
            boolean ok = false;
            for (double h = step; h > step * 1e-12 && h > 0; h *= 0.5) {
                Ядро.addScaledInto(a, -h, g, b);
                double e;
                try {
                    e = potentialFlat(b, shape, stride, w, alpha, beta, k, magnetic);
                } catch (ArithmeticException ex) {
                    continue;
                }
                if (e <= energy) {
                    double[] swap = a;
                    a = b;
                    b = swap;
                    energy = e;
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                throw new ArithmeticException("Нет спуска GL");
            }
        }
        return a;
    }

    public static double hamiltonian(double[][] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validate(a, shape, 2);
        params(alpha, beta, k, magnetic);
        double e = potential(a, shape, Сетка.stride(shape), alpha, beta, k, magnetic);
        int w = shape.length + 2;
        for (double[] row : a) {
            for (int j = w; j < 2 * w; j++) {
                e += 0.5 * row[j] * row[j];
            }
        }
        return Ядро.checkedFinite(e, "Гамильтониан");
    }

    public static double hamiltonianFlat(double[] a, int[] shape, double alpha, double beta, double k, double magnetic) {
        validateFlat(a, shape, 2);
        params(alpha, beta, k, magnetic);
        int w = shape.length + 2;
        int rowStride = 2 * w;
        double e = potentialFlat(a, shape, Сетка.stride(shape), rowStride, alpha, beta, k, magnetic);
        int sites = a.length / rowStride;
        for (int i = 0; i < sites; i++) {
            int off = i * rowStride + w;
            for (int j = 0; j < w; j++) {
                double p = a[off + j];
                e += 0.5 * p * p;
            }
        }
        return Ядро.checkedFinite(e, "Гамильтониан");
    }

    public static double[] gauss(double[][] a, int[] shape) {
        validate(a, shape, 2);
        int[] stride = Сетка.stride(shape);
        int w = shape.length + 2;
        double[] g = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            double q = a[i][0] * a[i][w + 1] - a[i][1] * a[i][w];
            for (int j = 0; j < shape.length; j++) {
                q += a[i][w + 2 + j] - a[Сетка.neighbor(i, j, -1, shape, stride)][w + 2 + j];
            }
            g[i] = Ядро.checkedFinite(q, "Закон Гаусса");
        }
        return g;
    }

    public static double[] gaussFlat(double[] a, int[] shape) {
        validateFlat(a, shape, 2);
        int[] stride = Сетка.stride(shape);
        int w = shape.length + 2;
        int rowStride = 2 * w;
        int sites = a.length / rowStride;
        double[] g = new double[sites];
        for (int i = 0; i < sites; i++) {
            int off = i * rowStride;
            double q = a[off] * a[off + w + 1] - a[off + 1] * a[off + w];
            for (int j = 0; j < shape.length; j++) {
                int prevOff = Сетка.neighbor(i, j, -1, shape, stride) * rowStride;
                q += a[off + w + 2 + j] - a[prevOff + w + 2 + j];
            }
            g[i] = Ядро.checkedFinite(q, "Закон Гаусса");
        }
        return g;
    }

    public static double[][] evolve(double[][] initial, int[] shape, double alpha, double beta, double k, double magnetic, double dt, int steps) {
        validate(initial, shape, 2);
        params(alpha, beta, k, magnetic);
        Ядро.require(Double.isFinite(dt) && steps >= 0);
        int[] stride = Сетка.stride(shape);
        int w = shape.length + 2;
        double[][] a = copy(initial);
        if (steps == 0) {
            return a;
        }
        double[][] g = new double[a.length][w];
        for (int t = 0; t < steps; t++) {
            Ядро.cancel();
            gradInto(a, g, shape, stride, alpha, beta, k, magnetic);
            for (int i = 0; i < a.length; i++) {
                for (int j = 0; j < w; j++) {
                    a[i][w + j] -= 0.5 * dt * g[i][j];
                    a[i][j] += dt * a[i][w + j];
                }
            }
            gradInto(a, g, shape, stride, alpha, beta, k, magnetic);
            for (int i = 0; i < a.length; i++) {
                for (int j = 0; j < w; j++) {
                    a[i][w + j] -= 0.5 * dt * g[i][j];
                }
                Ядро.finite(a[i]);
            }
        }
        return a;
    }

    public static double[] evolveFlat(double[] a, int[] shape, double alpha, double beta, double k, double magnetic, double dt, int steps) {
        validateFlat(a, shape, 2);
        params(alpha, beta, k, magnetic);
        Ядро.require(Double.isFinite(dt) && steps >= 0);
        if (steps == 0) {
            return a;
        }
        int[] stride = Сетка.stride(shape);
        int w = shape.length + 2;
        int rowStride = 2 * w;
        int sites = a.length / rowStride;
        double[] g = new double[sites * w];
        for (int t = 0; t < steps; t++) {
            Ядро.cancel();
            gradIntoFlat(a, g, shape, stride, rowStride, alpha, beta, k, magnetic);
            for (int i = 0; i < sites; i++) {
                int off = i * rowStride;
                int gOff = i * w;
                for (int j = 0; j < w; j++) {
                    a[off + w + j] -= 0.5 * dt * g[gOff + j];
                    a[off + j] += dt * a[off + w + j];
                }
            }
            gradIntoFlat(a, g, shape, stride, rowStride, alpha, beta, k, magnetic);
            for (int i = 0; i < sites; i++) {
                int off = i * rowStride;
                int gOff = i * w;
                for (int j = 0; j < w; j++) {
                    a[off + w + j] -= 0.5 * dt * g[gOff + j];
                }
            }
            Ядро.finite(a);
        }
        return a;
    }

    public static double[][] bdgHamiltonian(double[][] normal, double[][] gap) {
        int n = normal.length;
        if (n < 1 || gap.length != n) {
            throw new IllegalArgumentException();
        }
        for (int i = 0; i < n; i++) {
            if (normal[i].length != 2 * n || gap[i].length != 2 * n) {
                throw new IllegalArgumentException();
            }
        }
        double[][] h = new double[2 * n][4 * n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double r = normal[i][2 * j];
                double s = normal[i][2 * j + 1];
                double a = gap[i][2 * j];
                double b = gap[i][2 * j + 1];
                if (!Double.isFinite(r) || !Double.isFinite(s) || !Double.isFinite(a) || !Double.isFinite(b)
                        || r != normal[j][2 * i]
                        || s != -normal[j][2 * i + 1]
                        || a != -gap[j][2 * i]
                        || b != -gap[j][2 * i + 1]) {
                    throw new IllegalArgumentException("Эрмитовость h, антисимметрия Δ");
                }
                h[i][2 * j] = r;
                h[i][2 * j + 1] = s;
                h[i][2 * (j + n)] = a;
                h[i][2 * (j + n) + 1] = b;
                h[j + n][2 * i] = a;
                h[j + n][2 * i + 1] = -b;
                h[i + n][2 * (j + n)] = -r;
                h[i + n][2 * (j + n) + 1] = s;
            }
        }
        return h;
    }

    public static double[] bdgHamiltonianFlat(double[] normal, double[] gap, int n) {
        if (n < 1 || normal.length != 2 * n * n || gap.length != 2 * n * n) {
            throw new IllegalArgumentException();
        }
        int twoN = 2 * n;
        int fourN = 4 * n;
        double[] h = new double[twoN * fourN];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int idx = 2 * (i * n + j);
                int tIdx = 2 * (j * n + i);
                double r = normal[idx];
                double s = normal[idx + 1];
                double a = gap[idx];
                double b = gap[idx + 1];
                if (!Double.isFinite(r + s + a + b)
                        || r != normal[tIdx]
                        || s != -normal[tIdx + 1]
                        || a != -gap[tIdx]
                        || b != -gap[tIdx + 1]) {
                    throw new IllegalArgumentException("Эрмитовость h, антисимметрия Δ");
                }
                h[i * fourN + 2 * j] = r;
                h[i * fourN + 2 * j + 1] = s;
                h[i * fourN + 2 * (j + n)] = a;
                h[i * fourN + 2 * (j + n) + 1] = b;
                h[(j + n) * fourN + 2 * i] = a;
                h[(j + n) * fourN + 2 * i + 1] = -b;
                h[(i + n) * fourN + 2 * (j + n)] = -r;
                h[(i + n) * fourN + 2 * (j + n) + 1] = s;
            }
        }
        return h;
    }

    private static double fermiScaled(double energy,int exponent,double temperature){
        if(temperature==0)return energy<0?1:energy>0?0:.5;
        int te=Math.getExponent(temperature);
        double ratio=Math.scalb(energy/(temperature/Math.scalb(1.0,te)),exponent-te);
        return .5*(1-Math.tanh(.5*ratio));
    }

    public static double[] bdgThermalDensityFlat(double[] normal, double[] gap, int n, double temperature, double tol) {
        if (n < 1 || normal.length != 2 * n * n || gap.length != 2 * n * n
                || !(temperature >= 0 && Double.isFinite(temperature) && tol > 0 && Double.isFinite(tol))) {
            throw new IllegalArgumentException();
        }
        int m = 2 * n;
        int m2 = m * m;
        double[] re = new double[m2];
        double[] im = new double[m2];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int idx = 2 * (i * n + j);
                int tIdx = 2 * (j * n + i);
                double r = normal[idx];
                double s = normal[idx + 1];
                double a = gap[idx];
                double b = gap[idx + 1];
                if (!Double.isFinite(r + s + a + b)
                        || r != normal[tIdx]
                        || s != -normal[tIdx + 1]
                        || a != -gap[tIdx]
                        || b != -gap[tIdx + 1]) {
                    throw new IllegalArgumentException("Эрмитовость h, антисимметрия Δ");
                }
                // Build complex 2n x 2n Hermitian BdG Hamiltonian directly (instead of 4n x 4n real doubling)
                re[i * m + j] = r;
                im[i * m + j] = s;
                re[i * m + (n + j)] = a;
                im[i * m + (n + j)] = b;
                re[(n + j) * m + i] = a;
                im[(n + j) * m + i] = -b;
                re[(n + i) * m + (n + j)] = -r;
                im[(n + i) * m + (n + j)] = s;
            }
        }
        // A diagonal Hamiltonian needs no factorization; preserve small isolated levels.
        boolean diagonal=true;
        for(int i=0;i<m&&diagonal;i++)for(int j=0;j<m;j++)if(i!=j&&(re[i*m+j]!=0||im[i*m+j]!=0)){diagonal=false;break;}
        if(diagonal){double[] out=new double[Math.multiplyExact(2,m2)];for(int i=0;i<m;i++)out[2*(i*m+i)]=fermiScaled(re[i*m+i],0,temperature);return out;}
        double max=Math.max(Ядро.maxAbs(re),Ядро.maxAbs(im));
        int exponent=Math.getExponent(max);
        double binaryScale=Math.scalb(1.0,exponent);
        for(int i=0;i<m2;i++){re[i]/=binaryScale;im[i]/=binaryScale;}
        // Hermitian Householder tridiagonalization -> complex tridiagonal -> phase gauge -> real tridiagonal (d, e)
        double[] d = new double[m];
        double[] e = new double[m];
        double[] hArr = new double[m];
        double[] subRe = new double[m];
        double[] subIm = new double[m];
        double[] pRe = new double[m];
        double[] pIm = new double[m];
        for (int i = m - 1; i > 0; i--) {
            int l = i - 1;
            int rowI = i * m;
            double scale = 0.0;
            for (int k = 0; k <= l; k++) {
                scale += Math.abs(re[rowI + k]) + Math.abs(im[rowI + k]);
            }
            if (scale == 0.0) {
                hArr[i] = 0.0;
                continue;
            }
            if (l == 0) {
                subRe[i] = re[rowI];
                subIm[i] = im[rowI];
                hArr[i] = 0.0;
                continue;
            }
            double sigma2 = 0.0;
            for (int k = 0; k <= l; k++) {
                double xr = re[rowI + k] / scale;
                double xi = -im[rowI + k] / scale;
                re[k * m + i] = xr;
                im[k * m + i] = xi;
                sigma2 += xr * xr + xi * xi;
            }
            double sigma = Math.sqrt(sigma2);
            double xlr = re[l * m + i];
            double xli = im[l * m + i];
            double rl = Math.hypot(xlr, xli);
            double ylr, yli;
            if (rl > 0.0) {
                double c = xlr / rl;
                double s = xli / rl;
                ylr = -sigma * c;
                yli = -sigma * s;
                re[l * m + i] = xlr + sigma * c;
                im[l * m + i] = xli + sigma * s;
            } else {
                ylr = -sigma;
                yli = 0.0;
                re[l * m + i] = sigma;
                im[l * m + i] = 0.0;
            }
            double hDen = sigma * (sigma + rl);
            subRe[i] = scale * ylr;
            subIm[i] = -scale * yli;
            hArr[i] = hDen;
            if (hDen == 0.0) {
                continue;
            }
            double dot = 0.0;
            for (int j = 0; j <= l; j++) {
                int rowJ = j * m;
                re[rowI + j] = re[rowJ + i] / hDen;
                im[rowI + j] = im[rowJ + i] / hDen;
                double gr = 0.0;
                double gi = 0.0;
                for (int k = 0; k <= j; k++) {
                    double ar = re[rowJ + k], ai = im[rowJ + k];
                    double ur = re[k * m + i], ui = im[k * m + i];
                    gr += ar * ur - ai * ui;
                    gi += ar * ui + ai * ur;
                }
                for (int k = j + 1; k <= l; k++) {
                    double ar = re[k * m + j], ai = -im[k * m + j];
                    double ur = re[k * m + i], ui = im[k * m + i];
                    gr += ar * ur - ai * ui;
                    gi += ar * ui + ai * ur;
                }
                pRe[j] = gr / hDen;
                pIm[j] = gi / hDen;
                dot += re[rowJ + i] * pRe[j] + im[rowJ + i] * pIm[j];
            }
            double hh = dot / (2.0 * hDen);
            for (int j = 0; j <= l; j++) {
                int rowJ = j * m;
                double ujr = re[rowJ + i], uji = im[rowJ + i];
                double qjr = pRe[j] - hh * ujr, qji = pIm[j] - hh * uji;
                pRe[j] = qjr;
                pIm[j] = qji;
                for (int k = 0; k <= j; k++) {
                    double ukr = re[k * m + i], uki = im[k * m + i];
                    double qkr = pRe[k], qki = pIm[k];
                    re[rowJ + k] -= (ujr * qkr + uji * qki) + (qjr * ukr + qji * uki);
                    im[rowJ + k] -= (uji * qkr - ujr * qki) + (qji * ukr - qjr * uki);
                }
            }
        }
        // Accumulate Q in (re, im)
        for (int i = 0; i < m; i++) {
            int l = i - 1;
            int rowI = i * m;
            if (hArr[i] != 0.0) {
                for (int j = 0; j <= l; j++) {
                    double gr = 0.0;
                    double gi = 0.0;
                    for (int k = 0; k <= l; k++) {
                        double ur = re[k * m + i], ui = im[k * m + i];
                        double qr = re[k * m + j], qi = im[k * m + j];
                        gr += ur * qr + ui * qi;
                        gi += ur * qi - ui * qr;
                    }
                    for (int k = 0; k <= l; k++) {
                        double wr = re[rowI + k], wi = im[rowI + k];
                        re[k * m + j] -= wr * gr - wi * gi;
                        im[k * m + j] -= wr * gi + wi * gr;
                    }
                }
            }
            d[i] = re[rowI + i];
            re[rowI + i] = 1.0;
            im[rowI + i] = 0.0;
            for (int j = 0; j <= l; j++) {
                re[j * m + i] = 0.0;
                im[j * m + i] = 0.0;
                re[rowI + j] = 0.0;
                im[rowI + j] = 0.0;
            }
        }
        // Apply unitary diagonal gauge D so off-diagonals become real non-negative e[0..m-2]
        double phr = 1.0, phi = 0.0;
        for (int i = 1; i < m; i++) {
            double sr = subRe[i], si = subIm[i];
            double norm = Math.hypot(sr, si);
            e[i - 1] = norm;
            if (norm > 0.0) {
                double nr = (phr * sr - phi * si) / norm;
                double ni = (phr * si + phi * sr) / norm;
                phr = nr;
                phi = ni;
            }
            for (int r = 0; r < m; r++) {
                int idx = r * m + i;
                double qr = re[idx], qi = im[idx];
                re[idx] = qr * phr - qi * phi;
                im[idx] = qr * phi + qi * phr;
            }
        }
        e[m - 1] = 0.0;
        double[] z = new double[m2];
        for (int i = 0; i < m; i++) {
            z[i * m + i] = 1.0;
        }
        Ядро.tridiagonalQL(d, e, z, m);
        // Note: tridiagonalQL stores Z^T in z (row k is eigenvector k of T).
        double[] fWeights = e;
        for (int k = 0; k < m; k++) {
            double eig = d[k];
            fWeights[k] = fermiScaled(eig,exponent,temperature);
        }
        // Store U = Q * Z transposed as allURe[i*m + k] where inner dot is over contiguous row k of z (Z^T)
        double[] allURe = new double[m2];
        double[] allUIm = new double[m2];
        for (int i = 0; i < m; i++) {
            int row = i * m;
            for (int k = 0; k < m; k++) {
                int zk = k * m;
                double sRe = 0.0, sIm = 0.0;
                for (int c = 0; c < m; c++) {
                    double zkc = z[zk + c];
                    sRe += re[row + c] * zkc;
                    sIm += im[row + c] * zkc;
                }
                allURe[row + k] = sRe;
                allUIm[row + k] = sIm;
            }
        }
        double[] out = new double[m * 2 * m];
        for (int i = 0; i < m; i++) {
            int rowI = i * m;
            int outRow = i * (2 * m);
            for (int j = 0; j < m; j++) {
                int rowJ = j * m;
                double sumRe = 0.0, sumIm = 0.0;
                for (int k = 0; k < m; k++) {
                    double f = fWeights[k];
                    double urI = allURe[rowI + k], uiI = allUIm[rowI + k];
                    double urJ = allURe[rowJ + k], uiJ = allUIm[rowJ + k];
                    sumRe += f * (urI * urJ + uiI * uiJ);
                    sumIm += f * (uiI * urJ - urI * uiJ);
                }
                out[outRow + 2 * j] = sumRe;
                out[outRow + 2 * j + 1] = sumIm;
            }
        }
        return out;
    }
}
