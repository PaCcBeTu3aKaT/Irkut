package иркут.наука.внутреннее;

import java.util.Arrays;

public final class ТопологияCT {
    private final int[][] edges;
    private final int[][] signs;
    private final int ne;

    private ТопологияCT(int[][] edges, int[][] signs, int ne) {
        this.edges = edges;
        this.signs = signs;
        this.ne = ne;
    }

    public ТопологияCT(double[][] faceEdges, double[][] cellFaces) {
        if (faceEdges.length == 0 || cellFaces.length == 0 || faceEdges[0].length == 0) {
            throw new IllegalArgumentException();
        }
        ne = faceEdges[0].length;
        int nf = faceEdges.length;
        edges = new int[nf][];
        signs = new int[nf][];
        for (int i = 0; i < nf; i++) {
            if (faceEdges[i].length != ne) {
                throw new IllegalArgumentException();
            }
            int k = 0;
            for (double q : faceEdges[i]) {
                if (q != 0 && q != 1 && q != -1) {
                    throw new IllegalArgumentException("Ориентация");
                }
                if (q != 0) {
                    k++;
                }
            }
            edges[i] = new int[k];
            signs[i] = new int[k];
            k = 0;
            for (int j = 0; j < ne; j++) {
                if (faceEdges[i][j] != 0) {
                    edges[i][k] = j;
                    signs[i][k++] = (int) faceEdges[i][j];
                }
            }
        }
        long[] boundary = new long[ne];
        for (double[] row : cellFaces) {
            if (row.length != nf) {
                throw new IllegalArgumentException();
            }
            Arrays.fill(boundary, 0L);
            for (int i = 0; i < nf; i++) {
                double q = row[i];
                if (q != 0 && q != 1 && q != -1) {
                    throw new IllegalArgumentException("Ориентация");
                }
                if (q != 0) {
                    int iq = (int) q;
                    int[] ei = edges[i];
                    int[] si = signs[i];
                    for (int j = 0; j < ei.length; j++) {
                        boundary[ei[j]] += iq * si[j];
                    }
                }
            }
            for (long q : boundary) {
                if (q != 0) {
                    throw new IllegalArgumentException("Граница границы не ноль");
                }
            }
        }
    }

    public double[] curl(double[] emf) {
        if (emf.length != ne) {
            throw new IllegalArgumentException();
        }
        for (double q : emf) {
            if (!Double.isFinite(q)) {
                throw new ArithmeticException();
            }
        }
        double[] out = new double[edges.length];
        for (int i = 0; i < out.length; i++) {
            double sum = 0;
            int[] ei = edges[i];
            int[] si = signs[i];
            for (int j = 0; j < ei.length; j++) {
                sum += si[j] * emf[ei[j]];
            }
            if (!Double.isFinite(sum)) {
                throw new ArithmeticException();
            }
            out[i] = sum;
        }
        return out;
    }

    public double[] step(double[] flux, double[] emf, double dt) {
        if (flux.length != edges.length || emf.length != ne || !Double.isFinite(dt)) {
            throw new IllegalArgumentException();
        }
        for (double q : emf) {
            if (!Double.isFinite(q)) {
                throw new ArithmeticException();
            }
        }
        double[] out = new double[edges.length];
        for (int i = 0; i < out.length; i++) {
            double sum = 0;
            int[] ei = edges[i];
            int[] si = signs[i];
            for (int j = 0; j < ei.length; j++) {
                sum += si[j] * emf[ei[j]];
            }
            if (!Double.isFinite(sum)) {
                throw new ArithmeticException();
            }
            double v = flux[i] - dt * sum;
            if (!Double.isFinite(v)) {
                throw new ArithmeticException();
            }
            out[i] = v;
        }
        return out;
    }

    public static double[] stepFlat(
            double[] flux, double[] faceEdgesFlat, int nf, int ne,
            double[] cellFacesFlat, int nc, double[] emf, double dt) {
        if (nf <= 0 || nc <= 0 || ne <= 0
                || faceEdgesFlat.length != Math.multiplyExact(nf, ne)
                || cellFacesFlat.length != Math.multiplyExact(nc, nf)
                || flux.length != nf || emf.length != ne || !Double.isFinite(dt)) {
            throw new IllegalArgumentException();
        }
        for (int i = 0; i < faceEdgesFlat.length; i++) {
            double q = faceEdgesFlat[i];
            if (q != 0 && q != 1 && q != -1) {
                throw new IllegalArgumentException("Ориентация");
            }
        }
        for (double q : emf) {
            if (!Double.isFinite(q)) {
                throw new ArithmeticException();
            }
        }
        long[] boundary = new long[ne];
        for (int c = 0; c < nc; c++) {
            Arrays.fill(boundary, 0L);
            int cOff = c * nf;
            for (int i = 0; i < nf; i++) {
                double q = cellFacesFlat[cOff + i];
                if (q != 0 && q != 1 && q != -1) {
                    throw new IllegalArgumentException("Ориентация");
                }
                if (q != 0) {
                    int iq = (int) q;
                    int fOff = i * ne;
                    for (int j = 0; j < ne; j++) {
                        double fe = faceEdgesFlat[fOff + j];
                        if (fe != 0) {
                            boundary[j] += iq * (int) fe;
                        }
                    }
                }
            }
            for (long b : boundary) {
                if (b != 0) {
                    throw new IllegalArgumentException("Граница границы не ноль");
                }
            }
        }
        double[] out = new double[nf];
        for (int i = 0; i < nf; i++) {
            int fOff = i * ne;
            double sum = 0;
            for (int j = 0; j < ne; j++) {
                double fe = faceEdgesFlat[fOff + j];
                if (fe != 0) {
                    sum += fe * emf[j];
                }
            }
            if (!Double.isFinite(sum)) {
                throw new ArithmeticException();
            }
            double v = flux[i] - dt * sum;
            if (!Double.isFinite(v)) {
                throw new ArithmeticException();
            }
            out[i] = v;
        }
        return out;
    }

    public static ТопологияCT createFlat(double[] faceEdges, int nf, int ne, double[] cellFaces, int nc) {
        if (nf <= 0 || nc <= 0 || ne <= 0
                || faceEdges.length != Math.multiplyExact(nf, ne)
                || cellFaces.length != Math.multiplyExact(nc, nf)) {
            throw new IllegalArgumentException();
        }
        int[][] edges = new int[nf][];
        int[][] signs = new int[nf][];
        for (int i = 0; i < nf; i++) {
            int fOff = i * ne;
            int k = 0;
            for (int j = 0; j < ne; j++) {
                double q = faceEdges[fOff + j];
                if (q != 0 && q != 1 && q != -1) {
                    throw new IllegalArgumentException("Ориентация");
                }
                if (q != 0) {
                    k++;
                }
            }
            edges[i] = new int[k];
            signs[i] = new int[k];
            k = 0;
            for (int j = 0; j < ne; j++) {
                double q = faceEdges[fOff + j];
                if (q != 0) {
                    edges[i][k] = j;
                    signs[i][k++] = (int) q;
                }
            }
        }
        long[] boundary = new long[ne];
        for (int c = 0; c < nc; c++) {
            int cOff = c * nf;
            Arrays.fill(boundary, 0L);
            for (int i = 0; i < nf; i++) {
                double q = cellFaces[cOff + i];
                if (q != 0 && q != 1 && q != -1) {
                    throw new IllegalArgumentException("Ориентация");
                }
                if (q != 0) {
                    int iq = (int) q;
                    int[] ei = edges[i];
                    int[] si = signs[i];
                    for (int j = 0; j < ei.length; j++) {
                        boundary[ei[j]] += iq * si[j];
                    }
                }
            }
            for (long q : boundary) {
                if (q != 0) {
                    throw new IllegalArgumentException("Граница границы не ноль");
                }
            }
        }
        return new ТопологияCT(edges, signs, ne);
    }
}
