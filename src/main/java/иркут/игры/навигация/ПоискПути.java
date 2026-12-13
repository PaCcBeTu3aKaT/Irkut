package иркут.игры.навигация;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Алгоритмы поиска пути на сетке (A*, проверка прямой видимости и сглаживание).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.навигация")
public final class ПоискПути {
    private static final double SQRT2 = Math.sqrt(2.0);
    private static final int[] DX = { 1, -1, 0, 0, 1, 1, -1, -1 };
    private static final int[] DY = { 0, 0, 1, -1, 1, -1, 1, -1 };

    private ПоискПути() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПути найти(СеткаНавигации сетка, ТочкаСетки старт, ТочкаСетки цель) {
        Objects.requireNonNull(старт, "старт");
        Objects.requireNonNull(цель, "цель");
        return найти(сетка, старт.координата_х(), старт.координата_у(), цель.координата_х(), цель.координата_у());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПути найти(СеткаНавигации сетка, int старт_x, int старт_y, int цель_x, int цель_y) {
        Objects.requireNonNull(сетка, "сетка");
        ЭвристикаПути heuristic = сетка.диагонали() ? ЭвристикаПути.ОКТИЛЬНАЯ : ЭвристикаПути.МАНХЭТТЕН;
        return найти(сетка, старт_x, старт_y, цель_x, цель_y, heuristic);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПути найти(
            СеткаНавигации сетка,
            int старт_x,
            int старт_y,
            int цель_x,
            int цель_y,
            ЭвристикаПути эвристика) {
        Objects.requireNonNull(сетка, "сетка");
        Objects.requireNonNull(эвристика, "эвристика");
        if (!сетка.проходима(старт_x, старт_y) || !сетка.проходима(цель_x, цель_y)) {
            return РезультатПути.не_найден();
        }
        if (старт_x == цель_x && старт_y == цель_y) {
            return new РезультатПути(true, List.of(new ТочкаСетки(старт_x, старт_y)), 0.0);
        }

        if (сетка.диагонали() && эвристика == ЭвристикаПути.МАНХЭТТЕН) {
            эвристика = ЭвристикаПути.ОКТИЛЬНАЯ;
        }
        int w = сетка.ширина();
        int h = сетка.высота();
        int total = w * h;
        double[] gScore = new double[total];
        int[] parent = new int[total];
        boolean[] closed = new boolean[total];
        Arrays.fill(gScore, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);

        record Узел(int index, double f, double g) {}
        PriorityQueue<Узел> open = new PriorityQueue<>(
                Comparator.<Узел>comparingDouble(u -> u.f).thenComparingDouble(u -> u.g).thenComparingInt(u -> u.index)
        );

        int startIdx = старт_y * w + старт_x;
        int goalIdx = цель_y * w + цель_x;
        gScore[startIdx] = 0.0;
        open.add(new Узел(startIdx, estimate(эвристика, старт_x, старт_y, цель_x, цель_y), 0.0));

        int dirs = сетка.диагонали() ? 8 : 4;
        boolean cornerCut = сетка.срез_углов();

        while (!open.isEmpty()) {
            Узел current = open.poll();
            int curIdx = current.index;
            if (closed[curIdx]) {
                continue;
            }
            if (curIdx == goalIdx) {
                return reconstruct(parent, w, startIdx, goalIdx, gScore[goalIdx]);
            }
            closed[curIdx] = true;
            int cx = curIdx % w;
            int cy = curIdx / w;

            for (int d = 0; d < dirs; d++) {
                int nx = cx + DX[d];
                int ny = cy + DY[d];
                if (!сетка.проходима(nx, ny)) {
                    continue;
                }
                boolean diagonal = d >= 4;
                if (diagonal && !cornerCut) {
                    if (!сетка.проходима(cx + DX[d], cy) || !сетка.проходима(cx, cy + DY[d])) {
                        continue;
                    }
                }
                int nIdx = ny * w + nx;
                if (closed[nIdx]) {
                    continue;
                }
                double stepDist = diagonal ? SQRT2 : 1.0;
                double tentativeG = gScore[curIdx] + stepDist * сетка.стоимость(nx, ny);
                if (tentativeG < gScore[nIdx]) {
                    gScore[nIdx] = tentativeG;
                    parent[nIdx] = curIdx;
                    double f = tentativeG + estimate(эвристика, nx, ny, цель_x, цель_y);
                    open.add(new Узел(nIdx, f, tentativeG));
                }
            }
        }
        return РезультатПути.не_найден();
    }

    private static РезультатПути reconstruct(int[] parent, int w, int startIdx, int goalIdx, double cost) {
        List<ТочкаСетки> path = new ArrayList<>();
        for (int cur = goalIdx; cur != -1; cur = parent[cur]) {
            path.add(new ТочкаСетки(cur % w, cur / w));
            if (cur == startIdx) {
                break;
            }
        }
        Collections.reverse(path);
        return new РезультатПути(true, path, cost);
    }

    private static double estimate(ЭвристикаПути h, int x0, int y0, int x1, int y1) {
        double dx = Math.abs(x1 - x0);
        double dy = Math.abs(y1 - y0);
        return switch (h) {
            case МАНХЭТТЕН -> dx + dy;
            case ЕВКЛИДОВА -> Math.hypot(dx, dy);
            case ЧЕБЫШЁВА -> Math.max(dx, dy);
            case ОКТИЛЬНАЯ -> (dx + dy) + (SQRT2 - 2.0) * Math.min(dx, dy);
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean видимость(СеткаНавигации сетка, int x0, int y0, int x1, int y1) {
        Objects.requireNonNull(сетка, "сетка");
        if (!сетка.проходима(x0, y0) || !сетка.проходима(x1, y1)) {
            return false;
        }
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = Integer.compare(x1, x0);
        int sy = Integer.compare(y1, y0);
        int x = x0;
        int y = y0;
        int err = dx - dy;

        while (x != x1 || y != y1) {
            if (!сетка.проходима(x, y)) {
                return false;
            }
            int e2 = 2 * err;
            boolean stepX = e2 > -dy;
            boolean stepY = e2 < dx;
            if (stepX && stepY && !сетка.срез_углов()) {
                if (!сетка.проходима(x + sx, y) || !сетка.проходима(x, y + sy)) {
                    return false;
                }
            }
            if (stepX) {
                err -= dy;
                x += sx;
            }
            if (stepY) {
                err += dx;
                y += sy;
            }
        }
        return сетка.проходима(x1, y1);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static List<ТочкаСетки> сгладить(СеткаНавигации сетка, List<ТочкаСетки> точки) {
        Objects.requireNonNull(сетка, "сетка");
        Objects.requireNonNull(точки, "точки");
        if (точки.size() <= 2) {
            return List.copyOf(точки);
        }
        List<ТочкаСетки> smoothed = new ArrayList<>();
        int anchor = 0;
        smoothed.add(точки.get(0));
        while (anchor < точки.size() - 1) {
            int farthest = anchor + 1;
            for (int probe = точки.size() - 1; probe > anchor + 1; probe--) {
                ТочкаСетки a = точки.get(anchor);
                ТочкаСетки b = точки.get(probe);
                if (видимость(сетка, a.координата_х(), a.координата_у(), b.координата_х(), b.координата_у())) {
                    farthest = probe;
                    break;
                }
            }
            smoothed.add(точки.get(farthest));
            anchor = farthest;
        }
        return List.copyOf(smoothed);
    }
}
