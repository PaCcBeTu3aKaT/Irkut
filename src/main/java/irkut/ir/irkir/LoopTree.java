package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Обнаружение натуральных циклов по обратным рёбрам (back-edges n -> h, где h dom n)
 * и построение дерева вложенности циклов для MIR.
 */
public final class LoopTree {
    public record NaturalLoop(int id, int headerBlock, Set<Integer> bodyBlocks, Set<Integer> backEdgeSources, int depth) {}

    private final List<NaturalLoop> loops;
    private final int[] blockDepth;

    private LoopTree(List<NaturalLoop> loops, int[] blockDepth) {
        this.loops = List.copyOf(loops);
        this.blockDepth = blockDepth;
    }

    public static LoopTree analyze(int blockCount, DominatorTree domTree,
                                   List<List<Integer>> successors, List<List<Integer>> predecessors) {
        if (blockCount <= 0) return new LoopTree(List.of(), new int[0]);

        List<Set<Integer>> backEdgesByHeader = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) backEdgesByHeader.add(new LinkedHashSet<>());

        for (int u = 0; u < blockCount; u++) {
            if (!domTree.isReachable(u)) continue;
            for (int v : successors.get(u)) {
                if (domTree.dominates(v, u)) {
                    backEdgesByHeader.get(v).add(u);
                }
            }
        }

        List<Set<Integer>> rawBodies = new ArrayList<>();
        List<Integer> headers = new ArrayList<>();
        List<Set<Integer>> sources = new ArrayList<>();

        for (int h = 0; h < blockCount; h++) {
            Set<Integer> latches = backEdgesByHeader.get(h);
            if (latches.isEmpty()) continue;
            Set<Integer> body = new LinkedHashSet<>();
            body.add(h);
            ArrayDeque<Integer> worklist = new ArrayDeque<>();
            for (int latch : latches) {
                if (body.add(latch)) worklist.addLast(latch);
            }
            while (!worklist.isEmpty()) {
                int curr = worklist.removeFirst();
                for (int pred : predecessors.get(curr)) {
                    if (domTree.isReachable(pred) && body.add(pred)) worklist.addLast(pred);
                }
            }
            headers.add(h);
            rawBodies.add(Collections.unmodifiableSet(body));
            sources.add(Collections.unmodifiableSet(latches));
        }

        int[] depth = new int[blockCount];
        List<NaturalLoop> result = new ArrayList<>(headers.size());
        for (int i = 0; i < headers.size(); i++) {
            Set<Integer> body = rawBodies.get(i);
            int loopDepth = 1;
            for (int j = 0; j < headers.size(); j++) {
                if (i != j && rawBodies.get(j).containsAll(body) && rawBodies.get(j).size() > body.size()) {
                    loopDepth++;
                }
            }
            for (int b : body) depth[b] = Math.max(depth[b], loopDepth);
            result.add(new NaturalLoop(i, headers.get(i), body, sources.get(i), loopDepth));
        }
        return new LoopTree(result, depth);
    }

    public List<NaturalLoop> loops() { return loops; }
    public int loopDepthOf(int blockId) { return (blockId >= 0 && blockId < blockDepth.length) ? blockDepth[blockId] : 0; }
}
