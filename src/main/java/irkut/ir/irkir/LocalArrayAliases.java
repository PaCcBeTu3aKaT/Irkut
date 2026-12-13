package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;

final class LocalArrayAliases {
    private LocalArrayAliases() {}

    static void run(Mir.Function fn) {
        if (fn.isConstructor || fn.dominatorTree == null || !fn.exceptionEdges.isEmpty() || fn.blocks.size() > 128 ||
            fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        var constants = LocalArrayScalarization.constants(fn);
        var roots = new HashMap<Integer, LocalArrayScalarization.Allocation>();
        var nonCyclic = new HashMap<Integer, Boolean>();
        for (var b : fn.blocks) if (fn.dominatorTree.isReachable(b.id)) for (var i : b.instructions) {
            var a = LocalArrayScalarization.allocation(i, b.id, constants, false);
            if (a != null && nonCyclic.computeIfAbsent(b.id, id -> !cyclic(fn, id))) roots.put(i.result().id(), a);
        }
        if (roots.isEmpty()) return;
        boolean changed;
        do {
            changed = false;
            for (var b : fn.blocks) {
                var it = b.phis.iterator();
                int inserted = 0;
                while (it.hasNext()) {
                    var phi = it.next();
                    if (phi.incomingByBlock().isEmpty() || !fn.dominatorTree.isReachable(b.id)) continue;
                    var first = roots.get(phi.incomingByBlock().values().iterator().next().id());
                    if (first == null || !first.instruction().result().type().equals(phi.result().type()) ||
                        !fn.dominatorTree.strictlyDominates(first.block(), b.id) ||
                        phi.incomingByBlock().values().stream().anyMatch(v -> roots.get(v.id()) != first)) continue;
                    roots.put(phi.result().id(), first);
                    it.remove();
                    b.instructions.add(inserted++, new Mir.CopyInstr(first.instruction().line(), phi.result(), first.instruction().result()));
                    changed = true;
                }
                for (var i : b.instructions) if (i instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type()) &&
                    !roots.containsKey(c.result().id()) && roots.containsKey(c.source().id())) {
                    roots.put(c.result().id(), roots.get(c.source().id())); changed = true;
                }
            }
        } while (changed);
    }

    private static boolean cyclic(Mir.Function fn, int root) {
        var seen = new HashSet<Integer>();
        var queue = new ArrayDeque<>(fn.blocks.get(root).allSuccessorIds());
        while (!queue.isEmpty()) {
            int id = queue.removeFirst();
            if (id == root) return true;
            if (seen.add(id)) queue.addAll(fn.blocks.get(id).allSuccessorIds());
        }
        return false;
    }
}
