package иркут.наука.внутреннее;

import java.util.Arrays;

public final class ПоследовательныйCPU implements ВычислительныйBackend {
    @Override
    public String name() {
        return "cpu-reference";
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
        int i = 0;
        double s0 = 0, s1 = 0, s2 = 0, s3 = 0;
        for (; i + 3 < n; i += 4) {
            s0 += a[i] * b[i];
            s1 += a[i + 1] * b[i + 1];
            s2 += a[i + 2] * b[i + 2];
            s3 += a[i + 3] * b[i + 3];
        }
        double s = (s0 + s1) + (s2 + s3);
        for (; i < n; i++) {
            s += a[i] * b[i];
        }
        return s;
    }

    @Override
    public double normSq(double[] a) {
        int n = a.length;
        int i = 0;
        double s0 = 0, s1 = 0, s2 = 0, s3 = 0;
        for (; i + 3 < n; i += 4) {
            double a0 = a[i], a1 = a[i + 1], a2 = a[i + 2], a3 = a[i + 3];
            s0 += a0 * a0;
            s1 += a1 * a1;
            s2 += a2 * a2;
            s3 += a3 * a3;
        }
        double s = (s0 + s1) + (s2 + s3);
        for (; i < n; i++) {
            double v = a[i];
            s += v * v;
        }
        return s;
    }

    @Override
    public double[] multiply(int rows, int inner, int cols, double[] a, double[] b) {
        if (rows <= 0 || inner <= 0 || cols <= 0
                || a.length != Math.multiplyExact(rows, inner)
                || b.length != Math.multiplyExact(inner, cols)) {
            throw new IllegalArgumentException("Размерность");
        }
        double[] v = new double[Math.multiplyExact(rows, cols)];
        multiplyInto(rows, inner, cols, a, b, v);
        return v;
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
        if (rows * (long) inner * cols < 65536L) {
            for (int i = 0; i < rows; i++) {
                int outRow = i * cols;
                int aRow = i * inner;
                for (int k = 0; k < inner; k++) {
                    double aik = a[aRow + k];
                    int bRow = k * cols;
                    for (int j = 0; j < cols; j++) {
                        out[outRow + j] += aik * b[bRow + j];
                    }
                }
            }
            return;
        }
        int block = 64;
        for (int ii = 0; ii < rows; ii += block) {
            int iEnd = Math.min(ii + block, rows);
            for (int kk = 0; kk < inner; kk += block) {
                int kEnd = Math.min(kk + block, inner);
                for (int jj = 0; jj < cols; jj += block) {
                    int jEnd = Math.min(jj + block, cols);
                    for (int i = ii; i < iEnd; i++) {
                        int outRow = i * cols;
                        int aRow = i * inner;
                        for (int k = kk; k < kEnd; k++) {
                            double aik = a[aRow + k];
                            int bRow = k * cols;
                            for (int j = jj; j < jEnd; j++) {
                                out[outRow + j] += aik * b[bRow + j];
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public double[] periodicLaplacian(double[] a, int[] shape, double[] spacing) {
        double[] v = new double[a.length];
        periodicLaplacianInto(a, shape, spacing, v);
        return v;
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
        if (nx == 1) {
            // Single point along axis 0 contributes 0 along axis 0.
        } else {
            for (int base = 0; base < a.length; base += nx) {
                out[base] += ((a[base + 1] - a[base]) + (a[base + nx - 1] - a[base])) * invDx2;
                for (int x = 1; x < nx - 1; x++) {
                    int i = base + x;
                    out[i] += ((a[i + 1] - a[i]) + (a[i - 1] - a[i])) * invDx2;
                }
                int last = base + nx - 1;
                out[last] += ((a[base] - a[last]) + (a[last - 1] - a[last])) * invDx2;
            }
        }
        for (int k = 1; k < shape.length; k++) {
            double invH2 = 1.0 / spacing[k] / spacing[k];
            int strideK = st[k];
            int dimK = shape[k];
            if(dimK==1)continue;
            int block = strideK * dimK;
            for (int outer = 0; outer < a.length; outer += block) {
                for (int c = 0; c < dimK; c++) {
                    int cur = outer + c * strideK;
                    int next = outer + (c + 1 == dimK ? 0 : c + 1) * strideK;
                    int prev = outer + (c == 0 ? dimK - 1 : c - 1) * strideK;
                    for (int inner = 0; inner < strideK; inner++) {
                        int idx = cur + inner;
                        double center = a[idx];
                        out[idx] += ((a[next + inner] - center) + (a[prev + inner] - center)) * invH2;
                    }
                }
            }
        }
    }
}
