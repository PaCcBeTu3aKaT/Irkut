package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.TreeSet;

/**
 * Линейный распределитель локальных слотов JVM (Linear Scan Slot Allocator)
 * по интервалам жизни SSA-значений с учётом 2-слотовых типов (long / double)
 * и исключительных рёбер try/catch/finally.
 */
public final class LinearScanSlotAllocator {
    public record AllocationResult(Map<Integer, Integer> valueToSlot, List<JvmLir.LiveInterval> intervals, int maxLocals) {}

    private static final class RawInterval {
        final int valueId;
        final IrType type;
        final boolean fixedParameter;
        final int fixedSlot;
        int start;
        int end;
        int assignedSlot = -1;

        RawInterval(int valueId, IrType type, int start, int end, boolean fixedParameter, int fixedSlot) {
            this.valueId = valueId;
            this.type = type;
            this.start = start;
            this.end = end;
            this.fixedParameter = fixedParameter;
            this.fixedSlot = fixedSlot;
        }
    }

    private final boolean coalesceCopies;
    public LinearScanSlotAllocator() { this(true); }
    public LinearScanSlotAllocator(boolean coalesceCopies) { this.coalesceCopies=coalesceCopies; }

    public AllocationResult allocate(Mir.Function fn) {
        Map<Integer, RawInterval> raw = new HashMap<>();
        var copySources=new HashMap<Integer,Integer>();
        boolean coalesce=coalesceCopies && !fn.isConstructor && fn.exceptionEdges.isEmpty() &&
            fn.blocks.stream().noneMatch(b->!b.exceptionalSuccessors.isEmpty());
        int slotCursor = 0;
        for (Mir.Value param : fn.parameters) {
            int width = Math.max(1, param.type().slots());
            raw.put(param.id(), new RawInterval(param.id(), param.type(), 0, 0, true, slotCursor));
            slotCursor += width;
        }
        final int fixedBoundary = slotCursor;

        // A phi operand is used on its incoming edge, not at the start of the
        // successor. Compute CFG liveness before assigning linear intervals.
        int pos = 1;
        Map<Integer, Integer> blockStartPos = new HashMap<>();
        Map<Integer, Integer> blockEndPos = new HashMap<>();
        Map<Integer, Set<Integer>> uses = new HashMap<>(), defs = new HashMap<>();
        Map<Integer, Set<Integer>> liveIn = new HashMap<>(), liveOut = new HashMap<>();
        Map<Integer, Set<Integer>> phiDefs = new HashMap<>();
        Map<Integer, Map<Integer, Set<Integer>>> edgeUses = new HashMap<>();
        Map<Integer, Mir.Value> values = new HashMap<>();
        for (Mir.Value param : fn.parameters) values.put(param.id(), param);
        for (Mir.Block b : fn.blocks) {
            blockStartPos.put(b.id, pos);
            Set<Integer> use = new HashSet<>(), def = new HashSet<>(), phiDef = new HashSet<>();
            uses.put(b.id, use); defs.put(b.id, def); phiDefs.put(b.id, phiDef);
            liveIn.put(b.id, new HashSet<>()); liveOut.put(b.id, new HashSet<>());
            if (b.id == fn.entryBlockId) for (Mir.Value p : fn.parameters) def.add(p.id());
            for (Mir.Phi phi : b.phis) {
                Mir.Value result = phi.result();
                values.put(result.id(), result);
                touch(raw, result, pos);
                def.add(result.id()); phiDef.add(result.id());
                for (var incoming : phi.incomingByBlock().entrySet()) {
                    Mir.Value v = incoming.getValue();
                    values.put(v.id(), v);
                    edgeUses.computeIfAbsent(incoming.getKey(), k -> new HashMap<>())
                        .computeIfAbsent(b.id, k -> new HashSet<>()).add(v.id());
                }
            }
            pos++;
            for (Mir.Instr instr : b.instructions) {
                if(coalesce && instr instanceof Mir.CopyInstr copy && copy.result().type().equals(copy.source().type()))
                    copySources.put(copy.result().id(),copy.source().id());
                for (Mir.Value op : IrVerifier.operandsOf(instr)) {
                    if (op == null) continue;
                    values.put(op.id(), op); touch(raw, op, pos);
                    if (!def.contains(op.id())) use.add(op.id());
                }
                if (instr.result() != null) {
                    Mir.Value result = instr.result();
                    values.put(result.id(), result); touch(raw, result, pos); def.add(result.id());
                }
                pos++;
            }
            Mir.Value termValue = switch (b.terminator) {
                case Mir.BranchTerm bt -> bt.condition();
                case Mir.SwitchTerm st -> st.selector();
                case Mir.ReturnTerm rt -> rt.value();
                case Mir.ThrowTerm tt -> tt.exception();
                default -> null;
            };
            if (termValue != null) {
                values.put(termValue.id(), termValue); touch(raw, termValue, pos);
                if (!def.contains(termValue.id())) use.add(termValue.id());
            }
            blockEndPos.put(b.id, pos++);
        }
        boolean changed;
        do {
            changed = false;
            for (int i = fn.blocks.size() - 1; i >= 0; i--) {
                Mir.Block b = fn.blocks.get(i);
                Set<Integer> out = new HashSet<>();
                for (int succ : b.allSuccessorIds()) {
                    Set<Integer> incoming = new HashSet<>(liveIn.get(succ));
                    incoming.removeAll(phiDefs.get(succ));
                    incoming.addAll(edgeUses.getOrDefault(b.id, Map.of()).getOrDefault(succ, Set.of()));
                    out.addAll(incoming);
                }
                Set<Integer> in = new HashSet<>(out);
                in.removeAll(defs.get(b.id)); in.addAll(uses.get(b.id));
                if (!out.equals(liveOut.get(b.id)) || !in.equals(liveIn.get(b.id))) changed = true;
                liveOut.put(b.id, out); liveIn.put(b.id, in);
            }
        } while (changed);
        for (Mir.Block b : fn.blocks) {
            int start = blockStartPos.get(b.id), end = blockEndPos.get(b.id);
            for (int id : liveIn.get(b.id)) touch(raw, values.get(id), start);
            for (int id : liveOut.get(b.id)) touch(raw, values.get(id), end);
            // Every value used by an exceptional edge must survive the entire
            // protected block; the JVM can transfer control at any instruction.
            for (int succ : b.exceptionalSuccessors) {
                Set<Integer> incoming = new HashSet<>(liveIn.get(succ));
                incoming.removeAll(phiDefs.get(succ));
                incoming.addAll(edgeUses.getOrDefault(b.id, Map.of()).getOrDefault(succ, Set.of()));
                for (int id : incoming) { touch(raw, values.get(id), start); touch(raw, values.get(id), end); }
            }
        }

        List<RawInterval> sorted = new ArrayList<>(raw.values());
        sorted.sort(Comparator.comparingInt((RawInterval a) -> a.start).thenComparingInt(a -> a.valueId));

        List<RawInterval> active = new ArrayList<>();
        TreeSet<Integer> freeSingleSlots = new TreeSet<>();
        int highWaterMark = fixedBoundary;

        for (RawInterval current : sorted) {
            final int curStart = current.start;
            active.removeIf(act -> {
                if (act.end < curStart) {
                    if (!act.fixedParameter && act.assignedSlot >= fixedBoundary) {
                        int w = Math.max(1, act.type.slots());
                        for (int s = 0; s < w; s++) {
                            freeSingleSlots.add(act.assignedSlot + s);
                        }
                    }
                    return true;
                }
                return false;
            });

            if (current.fixedParameter) {
                current.assignedSlot = current.fixedSlot;
                active.add(current);
                continue;
            }

            int width = Math.max(1, current.type.slots());
            int chosen = -1;
            var sourceId=copySources.get(current.valueId);
            RawInterval source=sourceId==null?null:raw.get(sourceId);
            if(source!=null && !source.fixedParameter && source.end==curStart && source.type.equals(current.type) && active.remove(source)) {
                current.assignedSlot=source.assignedSlot;
                active.add(current);
                continue;
            }
            if (width == 1 && !freeSingleSlots.isEmpty()) {
                chosen = freeSingleSlots.pollFirst();
            } else if (width == 2) {
                for (int candidate : freeSingleSlots) {
                    if (freeSingleSlots.contains(candidate + 1)) {
                        chosen = candidate;
                        freeSingleSlots.remove(candidate);
                        freeSingleSlots.remove(candidate + 1);
                        break;
                    }
                }
            }
            if (chosen < 0 && width==2 && freeSingleSlots.remove(highWaterMark-1)) {
                chosen=highWaterMark-1;
                highWaterMark++;
            }
            if (chosen < 0) {
                chosen = highWaterMark;
                highWaterMark += width;
            }
            current.assignedSlot = chosen;
            active.add(current);
        }

        Map<Integer, Integer> map = new HashMap<>();
        List<JvmLir.LiveInterval> finalIntervals = new ArrayList<>(sorted.size());
        for (RawInterval iv : sorted) {
            map.put(iv.valueId, iv.assignedSlot);
            finalIntervals.add(new JvmLir.LiveInterval(iv.valueId, iv.type, iv.start, iv.end, iv.assignedSlot));
        }
        return new AllocationResult(Map.copyOf(map), List.copyOf(finalIntervals), Math.max(fixedBoundary, highWaterMark));
    }

    private static void touch(Map<Integer, RawInterval> raw, Mir.Value val, int pos) {
        if (val.type().kind() == IrType.Kind.VOID) return;
        RawInterval iv = raw.get(val.id());
        if (iv == null) {
            raw.put(val.id(), new RawInterval(val.id(), val.type(), pos, pos, false, -1));
        } else {
            iv.start = Math.min(iv.start, pos);
            iv.end = Math.max(iv.end, pos);
        }
    }
}
