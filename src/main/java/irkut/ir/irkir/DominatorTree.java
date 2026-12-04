package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Построение дерева доминаторов по алгоритму Lengauer-Tarjan (O(E * alpha(E, V)))
 * и вычисление границ доминирования (Dominance Frontiers) для построения SSA (Cytron et al.).
 */
public final class DominatorTree {
    private final int blockCount;
    private final int[] idom;
    private final List<List<Integer>> domChildren;
    private final List<Set<Integer>> dominanceFrontiers;
    private final int[] dfsIn;
    private final int[] dfsOut;

    private DominatorTree(int blockCount, int[] idom, List<List<Integer>> domChildren,
                          List<Set<Integer>> dominanceFrontiers, int[] dfsIn, int[] dfsOut) {
        this.blockCount = blockCount;
        this.idom = idom;
        this.domChildren = domChildren;
        this.dominanceFrontiers = dominanceFrontiers;
        this.dfsIn = dfsIn;
        this.dfsOut = dfsOut;
    }

    public static DominatorTree compute(int blockCount, int entry, List<List<Integer>> successors, List<List<Integer>> predecessors) {
        if (blockCount <= 0) {
            return new DominatorTree(0, new int[0], List.of(), List.of(), new int[0], new int[0]);
        }
        int[] dfnum = new int[blockCount];
        Arrays.fill(dfnum, -1);
        int[] vertex = new int[blockCount];
        int[] parent = new int[blockCount];
        Arrays.fill(parent, -1);

        int[] stackNode = new int[blockCount * 2 + 4];
        int[] stackIdx = new int[blockCount * 2 + 4];
        int sp = 0;
        dfnum[entry] = 0;
        vertex[0] = entry;
        int n = 1;
        stackNode[sp] = entry;
        stackIdx[sp] = 0;
        sp++;

        while (sp > 0) {
            int u = stackNode[sp - 1];
            int idx = stackIdx[sp - 1];
            List<Integer> succs = successors.get(u);
            if (idx < succs.size()) {
                stackIdx[sp - 1] = idx + 1;
                int w = succs.get(idx);
                if (w >= 0 && w < blockCount && dfnum[w] == -1) {
                    dfnum[w] = n;
                    vertex[n] = w;
                    parent[w] = u;
                    n++;
                    stackNode[sp] = w;
                    stackIdx[sp] = 0;
                    sp++;
                }
            } else {
                sp--;
            }
        }

        int[] semi = new int[blockCount];
        int[] ancestor = new int[blockCount];
        int[] label = new int[blockCount];
        int[] idom = new int[blockCount];
        int[] samedom = new int[blockCount];
        Arrays.fill(semi, -1);
        Arrays.fill(ancestor, -1);
        Arrays.fill(idom, -1);
        Arrays.fill(samedom, -1);
        List<List<Integer>> bucket = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) {
            bucket.add(new ArrayList<>());
            semi[i] = i;
            label[i] = i;
        }

        for (int i = n - 1; i >= 1; i--) {
            int w = vertex[i];
            int p = parent[w];
            int s = p;
            for (int v : predecessors.get(w)) {
                if (v < 0 || v >= blockCount || dfnum[v] == -1) continue;
                int sPrime = (dfnum[v] <= dfnum[w]) ? v : semi[eval(v, ancestor, label, semi, dfnum)];
                if (dfnum[sPrime] < dfnum[s]) {
                    s = sPrime;
                }
            }
            semi[w] = s;
            bucket.get(s).add(w);
            ancestor[w] = p;

            for (int v : bucket.get(p)) {
                int y = eval(v, ancestor, label, semi, dfnum);
                if (semi[y] == semi[v]) {
                    idom[v] = p;
                } else {
                    samedom[v] = y;
                }
            }
            bucket.get(p).clear();
        }

        for (int i = 1; i < n; i++) {
            int w = vertex[i];
            if (samedom[w] != -1) {
                idom[w] = idom[samedom[w]];
            }
        }
        idom[entry] = entry;

        List<List<Integer>> children = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) children.add(new ArrayList<>());
        for (int i = 1; i < n; i++) {
            int w = vertex[i];
            if (idom[w] >= 0 && idom[w] != w) {
                children.get(idom[w]).add(w);
            }
        }

        int[] dfsIn = new int[blockCount];
        int[] dfsOut = new int[blockCount];
        int timer = 0;
        int[] eNode = new int[blockCount * 2 + 4];
        int[] eIdx = new int[blockCount * 2 + 4];
        int esp = 0;
        dfsIn[entry] = ++timer;
        eNode[esp] = entry;
        eIdx[esp] = 0;
        esp++;
        while (esp > 0) {
            int u = eNode[esp - 1];
            int idx = eIdx[esp - 1];
            List<Integer> ch = children.get(u);
            if (idx < ch.size()) {
                eIdx[esp - 1] = idx + 1;
                int c = ch.get(idx);
                dfsIn[c] = ++timer;
                eNode[esp] = c;
                eIdx[esp] = 0;
                esp++;
            } else {
                dfsOut[u] = ++timer;
                esp--;
            }
        }

        List<Set<Integer>> df = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) df.add(new LinkedHashSet<>());
        for (int b = 0; b < blockCount; b++) {
            if (dfnum[b] == -1) continue;
            List<Integer> preds = predecessors.get(b);
            if (preds.size() >= 2) {
                for (int p : preds) {
                    if (p < 0 || p >= blockCount || dfnum[p] == -1) continue;
                    int runner = p;
                    while (runner != -1 && runner != idom[b]) {
                        df.get(runner).add(b);
                        if (runner == idom[runner]) break;
                        runner = idom[runner];
                    }
                }
            }
        }

        List<List<Integer>> immChildren = new ArrayList<>(blockCount);
        List<Set<Integer>> immDf = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) {
            immChildren.add(List.copyOf(children.get(i)));
            immDf.add(Collections.unmodifiableSet(df.get(i)));
        }
        return new DominatorTree(blockCount, idom, List.copyOf(immChildren), List.copyOf(immDf), dfsIn, dfsOut);
    }

    private static int eval(int v, int[] ancestor, int[] label, int[] semi, int[] dfnum) {
        if (ancestor[v] == -1) return label[v];
        compress(v, ancestor, label, semi, dfnum);
        return label[v];
    }

    private static void compress(int v, int[] ancestor, int[] label, int[] semi, int[] dfnum) {
        int a = ancestor[v];
        if (a != -1 && ancestor[a] != -1) {
            compress(a, ancestor, label, semi, dfnum);
            if (dfnum[semi[label[a]]] < dfnum[semi[label[v]]]) {
                label[v] = label[a];
            }
            ancestor[v] = ancestor[a];
        }
    }

    public boolean isReachable(int block) {
        return block >= 0 && block < blockCount && dfsIn[block] > 0;
    }

    public boolean dominates(int a, int b) {
        if (!isReachable(a) || !isReachable(b)) return false;
        return dfsIn[a] <= dfsIn[b] && dfsOut[b] <= dfsOut[a];
    }

    public boolean strictlyDominates(int a, int b) {
        return a != b && dominates(a, b);
    }

    public int immediateDominator(int block) {
        return (block >= 0 && block < blockCount) ? idom[block] : -1;
    }

    public List<Integer> children(int block) {
        return (block >= 0 && block < blockCount) ? domChildren.get(block) : List.of();
    }

    public Set<Integer> dominanceFrontier(int block) {
        return (block >= 0 && block < blockCount) ? dominanceFrontiers.get(block) : Set.of();
    }

    public Map<Integer, Set<Integer>> dominanceFrontierMap() {
        Map<Integer, Set<Integer>> map = new LinkedHashMap<>();
        for (int i = 0; i < blockCount; i++) {
            if (isReachable(i)) map.put(i, dominanceFrontiers.get(i));
        }
        return Collections.unmodifiableMap(map);
    }
}
