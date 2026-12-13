package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TotalCalls {
    private static final int MAX_COST = 256;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_HOIST_COST = 16;
    private final ModuleCallTargets targets;
    private final Map<Mir.Function, Integer> certificates = new IdentityHashMap<>();
    private final Set<Mir.Function> active = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

    TotalCalls(Mir.Module module) {
        this(module, new ModuleCallTargets(module));
    }

    TotalCalls(Mir.Module module, ModuleCallTargets targets) {
        this.targets = targets;
        for (var fn : module.functions()) if (eligible(fn) && targets.unique(fn)) certify(fn, 0);
    }

    static boolean scalar(IrType type) {
        return type.equals(IrType.INT) || type.equals(IrType.LONG) || type.equals(IrType.BOOL);
    }

    private static boolean eligible(Mir.Function fn) {
        if (fn.ownerClass != null || !fn.isStatic || fn.isConstructor || fn.hirSource == null || fn.hirSource.symbol() == null) return false;
        var symbol = fn.hirSource.symbol();
        if (symbol.ownerClass != null || !fn.name.equals(symbol.syntax.name) || symbol.syntax.nativeSpec != null
                || symbol.syntax.abstractMethod || !symbol.syntax.typeParameters.isEmpty()) return false;
        if (!scalar(fn.returnType) || !fn.returnType.descriptor().equals(symbol.returnType.descriptor)
                || fn.parameters.size() != symbol.parameters.size()) return false;
        for (int i = 0; i < fn.parameters.size(); i++) {
            var type = fn.parameters.get(i).type();
            if (!scalar(type) || !type.descriptor().equals(symbol.parameters.get(i).descriptor)) return false;
        }
        return true;
    }

    private Mir.Function target(Mir.CallInstr call) {
        var fn = targets.resolve(call);
        if (fn == null || !eligible(fn)) return null;
        for (int i = 0; i < fn.parameters.size(); i++) {
            if (!fn.parameters.get(i).type().equals(ModuleCallTargets.argument(call, i).type())) return null;
        }
        return fn;
    }

    static boolean acyclic(Mir.Function fn) {
        if (!fn.exceptionEdges.isEmpty() || fn.blocks.size() > MAX_COST) return false;
        var degree = new HashMap<Integer, Integer>();
        for (var block : fn.blocks) {
            if (!block.exceptionalSuccessors.isEmpty() || block.terminator == null) return false;
            degree.put(block.id, 0);
            if (!(block.terminator instanceof Mir.JumpTerm || block.terminator instanceof Mir.BranchTerm
                    || block.terminator instanceof Mir.SwitchTerm || block.terminator instanceof Mir.ReturnTerm)) return false;
            if (block.terminator instanceof Mir.BranchTerm t && !t.condition().type().equals(IrType.BOOL)) return false;
            if (block.terminator instanceof Mir.SwitchTerm t && !t.selector().type().equals(IrType.INT)) return false;
            if (block.terminator instanceof Mir.ReturnTerm t && (t.value() == null || !t.value().type().equals(fn.returnType))) return false;
        }
        for (var block : fn.blocks) for (int successor : block.terminator.successorIds()) {
            if (!degree.containsKey(successor)) return false;
            degree.merge(successor, 1, Integer::sum);
        }
        var queue = new ArrayDeque<Integer>();
        degree.forEach((id, n) -> { if (n == 0) queue.add(id); });
        int visited = 0;
        while (!queue.isEmpty()) {
            int id = queue.removeFirst();
            visited++;
            for (int successor : fn.blocks.get(id).terminator.successorIds()) if (degree.merge(successor, -1, Integer::sum) == 0) queue.add(successor);
        }
        return visited == fn.blocks.size();
    }

    static boolean local(Mir.Instr ins) {
        if (ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr) return true;
        if (ins.result() == null || !scalar(ins.result().type()) || !ins.effects().contains(Mir.Effect.PURE)) return false;
        return switch (ins) {
            case Mir.ConstInstr c -> c.literal() instanceof Integer || c.literal() instanceof Long || c.literal() instanceof java.math.BigInteger || c.literal() instanceof Boolean;
            case Mir.CopyInstr c -> c.result().type().equals(c.source().type());
            case Mir.UnaryInstr u -> scalar(u.operand().type()) && Set.of("-", "~", "!", "не").contains(u.operator());
            case Mir.BinaryInstr b -> scalar(b.left().type()) && scalar(b.right().type()) && Set.of("+", "-", "*", "&", "|", "^", "<<", ">>", ">>>", "==", "!=", "<", "<=", ">", ">=").contains(b.operator());
            case Mir.ConvertInstr c -> c.source().type().equals(c.targetType()) || c.source().type().equals(IrType.INT) && c.targetType().equals(IrType.LONG);
            default -> false;
        };
    }

    private int certify(Mir.Function fn, int depth) {
        if (depth > MAX_DEPTH || active.contains(fn)) return -1;
        var cached = certificates.get(fn);
        if (cached != null) return cached;
        if (!eligible(fn) || !acyclic(fn)) { certificates.put(fn, -1); return -1; }
        active.add(fn);
        int cost = 0;
        try {
            for (var block : fn.blocks) {
                cost++;
                for (var phi : block.phis) {
                    if (!scalar(phi.result().type()) || phi.incomingByBlock().values().stream().anyMatch(v -> v == null || !v.type().equals(phi.result().type()))) return -1;
                    cost++;
                }
                for (var ins : block.instructions) {
                    if (ins instanceof Mir.CallInstr call) {
                        var callee = target(call);
                        if (callee == null) return -1;
                        int nested = certify(callee, depth + 1);
                        if (nested < 0) return -1;
                        cost += nested + 1;
                    } else {
                        if (!local(ins)) return -1;
                        if (!(ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr)) cost++;
                    }
                    if (cost > MAX_COST) return -1;
                }
                if (cost > MAX_COST) return -1;
            }
            certificates.put(fn, cost);
            return cost;
        } finally {
            active.remove(fn);
            certificates.putIfAbsent(fn, -1);
        }
    }

    int cost(Mir.CallInstr call) {
        var fn = target(call);
        return fn == null ? -1 : certificates.getOrDefault(fn, -1);
    }

    int hoistCost(Mir.CallInstr call) {
        int cost = cost(call);
        return cost > 0 && cost <= MAX_HOIST_COST ? cost : -1;
    }

    List<Integer> arguments(Mir.CallInstr call, java.util.function.UnaryOperator<Mir.Value> remap) {
        var ids = new ArrayList<Integer>();
        for (int i = 0; i < call.arguments().size(); i++) ids.add(remap.apply(ModuleCallTargets.argument(call, i)).id());
        return List.copyOf(ids);
    }

    public static void run(Mir.Module module, boolean valueNumbering, boolean licm, String profile) {
        var analysis = new TotalCalls(module);
        for (var fn : module.functions()) {
            if (fn.ownerClass != null || !fn.isStatic || fn.isConstructor || fn.hirSource == null || !fn.exceptionEdges.isEmpty()
                    || fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) continue;
            if (fn.blocks.stream().flatMap(b -> b.instructions.stream()).noneMatch(i -> i instanceof Mir.CallInstr c && analysis.cost(c) >= 0)) continue;
            if (valueNumbering) ScalarValueNumbering.run(fn, analysis);
            if (licm) LoopInvariantMotion.run(fn, analysis);
            if (valueNumbering) {
                ScalarValueNumbering.run(fn, analysis);
                ScalarValueNumbering.eliminateDead(fn, analysis);
            }
            fn.summaryEffects = EffectSummary.summarize(fn, profile);
        }
    }
}
