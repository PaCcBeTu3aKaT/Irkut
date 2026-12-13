package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

final class LocalArrayDeadStores {
    private static final int MAX_BLOCKS = 128, MAX_ARRAYS = 16, MAX_INDICES = 64;
    private LocalArrayDeadStores() {}

    static void run(Mir.Function fn, boolean indexDomains, boolean countedLoops) {
        if (fn.isConstructor || fn.dominatorTree == null || fn.blocks.size() > MAX_BLOCKS ||
            !fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        var constants = LocalArrayScalarization.constants(fn);
        var domains = indexDomains ? ArrayIndexDomains.collect(fn, constants, countedLoops) : java.util.Map.<Integer,ArrayIndexDomains.Domain>of();
        var arrays = new ArrayList<LocalArrayScalarization.Allocation>();
        for (var b : fn.blocks) if (fn.dominatorTree.isReachable(b.id)) for (var i : b.instructions) {
            var a = LocalArrayScalarization.allocation(i, b.id, constants, false);
            if (a != null && a.length() >= 0) arrays.add(a);
        }
        if (arrays.size() > MAX_ARRAYS) return;
        for (var a : arrays) eliminate(fn, a, constants, domains);
    }

    private static void eliminate(Mir.Function fn, LocalArrayScalarization.Allocation a, java.util.Map<Integer,Integer> constants, java.util.Map<Integer,ArrayIndexDomains.Domain> domains) {
        var aliases = new HashSet<Integer>();
        aliases.add(a.instruction().result().id());
        boolean changed;
        do {
            changed = false;
            for (var b : fn.blocks) for (var i : b.instructions)
                if (LocalArrayScalarization.alias(i, aliases) && aliases.add(i.result().id())) changed = true;
        } while (changed);
        var accesses = new IdentityHashMap<Mir.Instr, LocalArrayScalarization.Access>();
        var indices = new HashSet<Integer>();
        var ranges = new IdentityHashMap<Mir.Instr,ArrayIndexDomains.Domain>();
        for (var b : fn.blocks) {
            for (var p : b.phis) if (p.incomingByBlock().values().stream().anyMatch(v -> aliases.contains(v.id()))) return;
            var term = LocalArrayScalarization.terminalUse(b.terminator);
            if (term != null && aliases.contains(term.id())) return;
            for (var i : b.instructions) {
                if (IrVerifier.operandsOf(i).stream().noneMatch(v -> v != null && aliases.contains(v.id()))) continue;
                if (!fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(a.block(), b.id)) return;
                if (i instanceof Mir.DebugBindInstr || LocalArrayScalarization.alias(i, aliases)) continue;
                var access = LocalArrayScalarization.access(i, a, aliases, constants, false);
                if (access == null) return;
                accesses.put(i, access);
                var range = ArrayIndexDomains.proven(i, access, a, domains);
                if (range != null) {
                    ranges.put(i, range);
                    if (access.stored() != null && range.width() <= MAX_INDICES)
                        for (long index = range.lo(); index <= range.hi(); index++) indices.add((int) index);
                }
            }
        }
        if (indices.isEmpty() || indices.size() > MAX_INDICES) return;
        var liveIn = new ArrayList<Set<Integer>>();
        for (var b : fn.blocks) liveIn.add(Set.of());
        int budget = fn.blocks.size() * (indices.size() + 1) + 1;
        do {
            changed = false;
            for (int k = fn.blocks.size() - 1; k >= 0; k--) {
                var b = fn.blocks.get(k);
                if (!fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(a.block(), b.id)) continue;
                var live = outgoing(b, liveIn);
                for (int j = b.instructions.size() - 1; j >= 0; j--) transfer(b.instructions.get(j), a, accesses, ranges, indices, live);
                if (!live.equals(liveIn.get(b.id))) { liveIn.set(b.id, Set.copyOf(live)); changed = true; }
            }
            if (--budget < 0) return;
        } while (changed);
        for (var b : fn.blocks) {
            if (!fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(a.block(), b.id)) continue;
            var live = outgoing(b, liveIn);
            for (int j = b.instructions.size() - 1; j >= 0; j--) {
                var i = b.instructions.get(j);
                var access = accesses.get(i);
                var range = ranges.get(i);
                if (access != null && access.stored() != null && range != null && range.width() <= MAX_INDICES &&
                    live.stream().noneMatch(range::contains))
                    b.instructions.remove(j);
                transfer(i, a, accesses, ranges, indices, live);
            }
        }
    }

    private static HashSet<Integer> outgoing(Mir.Block b, ArrayList<Set<Integer>> liveIn) {
        var result = new HashSet<Integer>();
        for (int succ : b.allSuccessorIds()) result.addAll(liveIn.get(succ));
        return result;
    }

    private static void transfer(Mir.Instr i, LocalArrayScalarization.Allocation a,
            IdentityHashMap<Mir.Instr, LocalArrayScalarization.Access> accesses,
            IdentityHashMap<Mir.Instr, ArrayIndexDomains.Domain> ranges, Set<Integer> indices, Set<Integer> live) {
        if (i == a.instruction()) { live.clear(); return; }
        var access = accesses.get(i);
        if (access == null || access.index() == -1) return;
        var range = ranges.get(i);
        if (access.stored() == null) {
            if (range == null) live.addAll(indices);
            else for (int index : indices) if (range.contains(index)) live.add(index);
        } else if (range != null && range.lo() == range.hi()) live.remove(range.lo());
    }
}
