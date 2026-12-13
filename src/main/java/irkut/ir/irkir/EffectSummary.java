package irkut.ir.irkir;

import java.util.EnumSet;
import java.util.List;

final class EffectSummary {
    private EffectSummary() {}
    private static final List<Mir.Effect> GUARANTEES = List.of(Mir.Effect.PURE, Mir.Effect.GPU_ELIGIBLE, Mir.Effect.LLVM_ELIGIBLE);

    static Mir.EffectMask summarize(Mir.Function fn, String profile) {
        var result = EnumSet.copyOf(GUARANTEES);
        for (var block : fn.blocks) {
            if (fn.dominatorTree != null && !fn.dominatorTree.isReachable(block.id)) continue;
            for (var instruction : block.instructions) merge(result, instruction.effects());
            if (block.terminator instanceof Mir.ThrowTerm)
                merge(result, new Mir.EffectMask(EnumSet.of(Mir.Effect.MAY_THROW)));
        }
        if ("jvm".equals(profile)) {
            result.remove(Mir.Effect.GPU_ELIGIBLE);
            result.remove(Mir.Effect.LLVM_ELIGIBLE);
        }
        return new Mir.EffectMask(result);
    }

    private static void merge(EnumSet<Mir.Effect> result, Mir.EffectMask mask) {
        for (var guarantee : GUARANTEES) if (!mask.contains(guarantee)) result.remove(guarantee);
        for (var effect : mask.asSet()) if (!GUARANTEES.contains(effect)) result.add(effect);
    }
}
