package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

final class LoopInvariantMotion {
    private LoopInvariantMotion() {}

    private static boolean integer(IrType t) { return t.equals(IrType.INT) || t.equals(IrType.LONG); }
    private static boolean scalar(IrType t) { return integer(t) || t.equals(IrType.BOOL); }

    private static boolean movable(Mir.Instr ins) {
        if (ins.result() == null || !scalar(ins.result().type()) || !ins.effects().contains(Mir.Effect.PURE)) return false;
        return switch(ins) {
            case Mir.ConstInstr c -> c.literal() instanceof Number || c.literal() instanceof Boolean;
            case Mir.CopyInstr c -> c.source().type().equals(c.result().type());
            case Mir.UnaryInstr u -> scalar(u.operand().type()) && (u.operator().equals("-") || u.operator().equals("~") || u.operator().equals("!"));
            case Mir.BinaryInstr b -> scalar(b.left().type()) && scalar(b.right().type()) && switch(b.operator()) {
                case "+", "-", "*", "&", "|", "^", "<<", ">>", ">>>", "==", "!=", "<", "<=", ">", ">=" -> true;
                default -> false;
            };
            case Mir.ConvertInstr c -> c.source().type().equals(IrType.INT) && c.targetType().equals(IrType.LONG);
            default -> false;
        };
    }

    static void run(Mir.Function fn) { run(fn, null); }
    static void run(Mir.Function fn, TotalCalls total) {
        if (fn.isConstructor || fn.loopTree == null || fn.dominatorTree == null || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        Map<Integer,Integer> definitions = new HashMap<>();
        for (var p : fn.parameters) definitions.put(p.id(), fn.entryBlockId);
        for (var b : fn.blocks) {
            for (var p : b.phis) definitions.put(p.result().id(), b.id);
            for (var i : b.instructions) if (i.result() != null) definitions.put(i.result().id(), b.id);
        }
        var loops = new ArrayList<>(fn.loopTree.loops());
        loops.sort(Comparator.comparingInt(LoopTree.NaturalLoop::depth).reversed());
        for (var loop : loops) {
            var body = loop.bodyBlocks();
            int header = loop.headerBlock();
            if (body.stream().anyMatch(id -> !fn.dominatorTree.dominates(header,id))) continue;
            var incoming = fn.blocks.get(header).predecessors.stream().filter(id -> !body.contains(id)).toList();
            if (incoming.size() != 1) continue;
            var pre = fn.blocks.get(incoming.getFirst());
            if (!(pre.terminator instanceof Mir.JumpTerm jump) || jump.targetBlockId() != header ||
                !fn.dominatorTree.strictlyDominates(pre.id,header)) continue;
            int budget = 32;
            boolean changed;
            do {
                changed = false;
                for (int id : body.stream().sorted().toList()) {
                    var block = fn.blocks.get(id);
                    for (int i = 0; i < block.instructions.size() && budget > 0; ) {
                        var ins = block.instructions.get(i);
                        int cost = ins instanceof Mir.CallInstr c && total != null ? total.hoistCost(c) : movable(ins) ? 1 : -1;
                        if (cost <= 0 || cost > budget || IrVerifier.operandsOf(ins).stream().anyMatch(v -> v == null ||
                            !definitions.containsKey(v.id()) || body.contains(definitions.get(v.id())) ||
                            !fn.dominatorTree.dominates(definitions.get(v.id()), pre.id))) { i++; continue; }
                        block.instructions.remove(i);
                        pre.instructions.add(ins);
                        definitions.put(ins.result().id(),pre.id);
                        budget -= cost; changed = true;
                    }
                }
            } while (changed && budget > 0);
        }
    }
}
