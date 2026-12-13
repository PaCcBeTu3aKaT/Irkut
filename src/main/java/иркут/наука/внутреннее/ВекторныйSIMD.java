package иркут.наука.внутреннее;

import java.util.Arrays;
import jdk.incubator.vector.DoubleVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

public final class ВекторныйSIMD implements ВычислительныйBackend {
    private static final VectorSpecies<Double> SPECIES = DoubleVector.SPECIES_PREFERRED;
    private static final int LANE = SPECIES.length();

    @Override
    public String name() {
        return "cpu-simd-" + SPECIES.vectorBitSize();
    }

    @Override
    public boolean isSimdAvailable() {
        return true;
    }

    @Override
    public double dot(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Размерность");
        }
        double s = 0;
        for (int i = 0; i < a.length; i++) {
            s = Math.fma(a[i], b[i], s);
        }
        return s;
    }

    @Override
    public double dotSimd(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Размерность");
        }
        int n = a.length;
        int upper = SPECIES.loopBound(n);
        DoubleVector acc = DoubleVector.zero(SPECIES);
        int i = 0;
        for (; i < upper; i += LANE) {
            DoubleVector va = DoubleVector.fromArray(SPECIES, a, i);
            DoubleVector vb = DoubleVector.fromArray(SPECIES, b, i);
            acc = acc.add(va.mul(vb));
        }
        double s = acc.reduceLanes(VectorOperators.ADD);
        for (; i < n; i++) {
            s += a[i] * b[i];
        }
        return s;
    }

    @Override
    public double normSq(double[] a) {
        int n = a.length;
        int upper = SPECIES.loopBound(n);
        DoubleVector acc = DoubleVector.zero(SPECIES);
        int i = 0;
        for (; i < upper; i += LANE) {
            DoubleVector va = DoubleVector.fromArray(SPECIES, a, i);
            acc = acc.add(va.mul(va));
        }
        double s = acc.reduceLanes(VectorOperators.ADD);
        for (; i < n; i++) {
            double v = a[i];
            s += v * v;
        }
        return s;
    }

    @Override
    public void axpyInto(double alpha, double[] x, double[] y) {
        ВычислительныйBackend.require(x.length == y.length && Double.isFinite(alpha));
        int n = y.length;
        int upper = SPECIES.loopBound(n);
        DoubleVector valpha = DoubleVector.broadcast(SPECIES, alpha);
        int i = 0;
        for (; i < upper; i += LANE) {
            DoubleVector vx = DoubleVector.fromArray(SPECIES, x, i);
            DoubleVector vy = DoubleVector.fromArray(SPECIES, y, i);
            vy.add(vx.mul(valpha)).intoArray(y, i);
        }
        for (; i < n; i++) {
            y[i] += alpha * x[i];
        }
    }

    @Override
    public void scaleInto(double alpha, double[] x, double[] out) {
        ВычислительныйBackend.require(x.length == out.length && Double.isFinite(alpha));
        int n = out.length;
        int upper = SPECIES.loopBound(n);
        DoubleVector valpha = DoubleVector.broadcast(SPECIES, alpha);
        int i = 0;
        for (; i < upper; i += LANE) {
            DoubleVector.fromArray(SPECIES, x, i).mul(valpha).intoArray(out, i);
        }
        for (; i < n; i++) {
            out[i] = alpha * x[i];
        }
    }

    @Override
    public void addScaledInto(double[] a, double alpha, double[] b, double[] out) {
        ВычислительныйBackend.require(a.length == b.length && a.length == out.length && Double.isFinite(alpha));
        int n = out.length;
        int upper = SPECIES.loopBound(n);
        DoubleVector valpha = DoubleVector.broadcast(SPECIES, alpha);
        int i = 0;
        for (; i < upper; i += LANE) {
            DoubleVector va = DoubleVector.fromArray(SPECIES, a, i);
            DoubleVector vb = DoubleVector.fromArray(SPECIES, b, i);
            va.add(vb.mul(valpha)).intoArray(out, i);
        }
        for (; i < n; i++) {
            out[i] = a[i] + alpha * b[i];
        }
    }

    @Override
    public double[] multiply(int rows, int inner, int cols, double[] a, double[] b) {
        if (rows <= 0 || inner <= 0 || cols <= 0
                || a.length != Math.multiplyExact(rows, inner)
                || b.length != Math.multiplyExact(inner, cols)) {
            throw new IllegalArgumentException("Размерность");
        }
        double[] out = new double[Math.multiplyExact(rows, cols)];
        multiplyInto(rows, inner, cols, a, b, out);
        return out;
    }

    @Override
    public void multiplyInto(int rows, int inner, int cols, double[] a, double[] b, double[] out) {
        if (rows <= 0 || inner <= 0 || cols <= 0
                || a.length != Math.multiplyExact(rows, inner)
                || b.length != Math.multiplyExact(inner, cols)
                || out.length != Math.multiplyExact(rows, cols)) {
            throw new IllegalArgumentException("Размерность");
        }
        if (out == a || out == b) {
            double[] temp = new double[out.length];
            multiplyInto(rows, inner, cols, a, b, temp);
            System.arraycopy(temp,0,out,0,out.length);
            return;
        }
        Arrays.fill(out, 0.0);
        int jBound = SPECIES.loopBound(cols);
        if (rows * (long) inner * cols < 65536L) {
            for (int i = 0; i < rows; i++) {
                int outRow = i * cols;
                int aRow = i * inner;
                for (int k = 0; k < inner; k++) {
                    double aik = a[aRow + k];
                    int bRow = k * cols;
                    DoubleVector va = DoubleVector.broadcast(SPECIES, aik);
                    int j = 0;
                    for (; j < jBound; j += LANE) {
                        DoubleVector vc = DoubleVector.fromArray(SPECIES, out, outRow + j);
                        DoubleVector vb = DoubleVector.fromArray(SPECIES, b, bRow + j);
                        vc.add(va.mul(vb)).intoArray(out, outRow + j);
                    }
                    for (; j < cols; j++) {
                        out[outRow + j] += aik * b[bRow + j];
                    }
                }
            }
            return;
        }
        int block = 64;
        if (rows >= 128 && rows * (long) inner * cols >= 1_000_000L && ПараллельныеВычисления.parallelism() > 1) {
            int rowTiles = (rows + block - 1) / block;
            ПараллельныеВычисления.forRange(rowTiles, tile -> {
                int ii = tile * block;
                multiplyRowTile(ii, Math.min(ii + block, rows), inner, cols, a, b, out, block);
            });
            return;
        }
        for (int ii = 0; ii < rows; ii += block) {
            multiplyRowTile(ii, Math.min(ii + block, rows), inner, cols, a, b, out, block);
        }
    }

    private static void multiplyRowTile(int ii, int iEnd, int inner, int cols, double[] a, double[] b, double[] out, int block) {
        for (int kk = 0; kk < inner; kk += block) {
            int kEnd = Math.min(kk + block, inner);
            for (int jj = 0; jj < cols; jj += block) {
                int jEnd = Math.min(jj + block, cols);
                int jVecEnd = jj + ((jEnd - jj) / LANE) * LANE;
                for (int i = ii; i < iEnd; i++) {
                    int outRow = i * cols;
                    int aRow = i * inner;
                    for (int k = kk; k < kEnd; k++) {
                        double aik = a[aRow + k];
                        int bRow = k * cols;
                        DoubleVector va = DoubleVector.broadcast(SPECIES, aik);
                        int j = jj;
                        for (; j < jVecEnd; j += LANE) {
                            DoubleVector vc = DoubleVector.fromArray(SPECIES, out, outRow + j);
                            DoubleVector vb = DoubleVector.fromArray(SPECIES, b, bRow + j);
                            vc.add(va.mul(vb)).intoArray(out, outRow + j);
                        }
                        for (; j < jEnd; j++) {
                            out[outRow + j] += aik * b[bRow + j];
                        }
                    }
                }
            }
        }
    }

    @Override
    public double[] periodicLaplacian(double[] a, int[] shape, double[] spacing) {
        double[] out = new double[a.length];
        periodicLaplacianInto(a, shape, spacing, out);
        return out;
    }

    @Override
    public void periodicLaplacianInto(double[] a, int[] shape, double[] spacing, double[] out) {
        int[] st = Сетка.stride(shape);
        if (Сетка.size(shape) != a.length || spacing.length != shape.length || out.length != a.length) {
            throw new IllegalArgumentException("Размерность");
        }
        for (double h : spacing) {
            if (!(h > 0 && Double.isFinite(h))) {
                throw new IllegalArgumentException("Шаг сетки");
            }
        }
        ВычислительныйBackend.finite(a);
        if (out == a) {
            double[] temp = new double[out.length];
            periodicLaplacianInto(a,shape,spacing,temp);
            System.arraycopy(temp,0,out,0,out.length);
            return;
        }
        Arrays.fill(out, 0.0);
        int nx = shape[0];
        double invDx2 = 1.0 / spacing[0] / spacing[0];
        DoubleVector vInvDx2 = DoubleVector.broadcast(SPECIES, invDx2);
        if (nx > 1) {
            for (int base = 0; base < a.length; base += nx) {
                out[base] += ((a[base + 1] - a[base]) + (a[base + nx - 1] - a[base])) * invDx2;
                int x = 1;
                int xLimit = nx - 1 - LANE;
                for (; x <= xLimit; x += LANE) {
                    int idx = base + x;
                    DoubleVector vc = DoubleVector.fromArray(SPECIES, a, idx);
                    DoubleVector vp = DoubleVector.fromArray(SPECIES, a, idx + 1);
                    DoubleVector vm = DoubleVector.fromArray(SPECIES, a, idx - 1);
                    DoubleVector vo = DoubleVector.fromArray(SPECIES, out, idx);
                    DoubleVector lap = vp.sub(vc).add(vm.sub(vc)).mul(vInvDx2);
                    vo.add(lap).intoArray(out, idx);
                }
                for (; x < nx - 1; x++) {
                    int i = base + x;
                    out[i] += ((a[i + 1] - a[i]) + (a[i - 1] - a[i])) * invDx2;
                }
                int last = base + nx - 1;
                out[last] += ((a[base] - a[last]) + (a[last - 1] - a[last])) * invDx2;
            }
        }
        for (int k = 1; k < shape.length; k++) {
            double invH2 = 1.0 / spacing[k] / spacing[k];
            DoubleVector vInvH2 = DoubleVector.broadcast(SPECIES, invH2);
            int strideK = st[k];
            int dimK = shape[k];
            if(dimK==1)continue;
            int block = strideK * dimK;
            int innerLimit = SPECIES.loopBound(strideK);
            for (int outer = 0; outer < a.length; outer += block) {
                for (int c = 0; c < dimK; c++) {
                    int cur = outer + c * strideK;
                    int next = outer + (c + 1 == dimK ? 0 : c + 1) * strideK;
                    int prev = outer + (c == 0 ? dimK - 1 : c - 1) * strideK;
                    int inner = 0;
                    for (; inner < innerLimit; inner += LANE) {
                        int idx = cur + inner;
                        DoubleVector vc = DoubleVector.fromArray(SPECIES, a, idx);
                        DoubleVector vp = DoubleVector.fromArray(SPECIES, a, next + inner);
                        DoubleVector vm = DoubleVector.fromArray(SPECIES, a, prev + inner);
                        DoubleVector vo = DoubleVector.fromArray(SPECIES, out, idx);
                        DoubleVector lap = vp.sub(vc).add(vm.sub(vc)).mul(vInvH2);
                        vo.add(lap).intoArray(out, idx);
                    }
                    for (; inner < strideK; inner++) {
                        int idx = cur + inner;
                        double center = a[idx];
                        out[idx] += ((a[next + inner] - center) + (a[prev + inner] - center)) * invH2;
                    }
                }
            }
        }
    }
}
