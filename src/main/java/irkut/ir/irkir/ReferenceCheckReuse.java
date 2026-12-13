package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

final class ReferenceCheckReuse {
    private ReferenceCheckReuse() {}
    private record Key(String operation, int source, IrType result, String target) {}
    private record Visit(int block, boolean exit) {}

    private static int canonical(Mir.Value value, Map<Integer,Mir.Value> copies) {
        Mir.Value next;
        while ((next = copies.get(value.id())) != null && next.id() != value.id()) value = next;
        return value.id();
    }

    private static Key key(Mir.Instr ins, boolean checks, boolean lengths, Map<Integer,Mir.Value> copies) {
        if (ins.result() == null) return null;
        if (checks) {
            if (ins instanceof Mir.CheckNotNullInstr c && c.source().type().isReference())
                return new Key("nonnull", canonical(c.source(),copies), c.result().type(), null);
            if (ins instanceof Mir.CastInstr c && c.source().type().isReference() && c.result().type().isReference() && c.jvmInternal() != null)
                return new Key(c.safe() ? "safeCast" : "cast", canonical(c.source(),copies), c.result().type(), c.jvmInternal());
            if (ins instanceof Mir.InstanceOfInstr c && c.source().type().isReference() && c.jvmInternal() != null)
                return new Key("instanceof", canonical(c.source(),copies), c.result().type(), c.jvmInternal());
        }
        if (lengths && ins instanceof Mir.FieldLoadInstr f && !f.isStatic() && f.receiver()!=null && f.receiver().type().kind()==IrType.Kind.ARRAY &&
            f.fieldSymbol()==null && f.javaField()==null && f.fieldName().equals("length") && f.result().type().equals(IrType.INT))
            return new Key("arraylength", canonical(f.receiver(),copies), f.result().type(), f.owner());
        if (lengths && ins instanceof Mir.CallInstr c && c.receiver() != null && c.arguments().isEmpty() && c.javaMethod() != null &&
            c.rawMethodCall() != null && !c.rawMethodCall().safe && c.rawMethodCall().binaryMethodPlan == null &&
            c.irkutTarget() == null && c.rawCall() == null && c.invocationPlan() == null && c.isVirtual()) {
            var m = c.javaMethod();
            if (m.isStatic() || m.isInterface() || !m.owner().equals(c.targetOwner()) || !m.name().equals(c.targetName())) return null;
            boolean array = m.owner().equals("иркут/коллекции/Массив") && m.name().equals("размер") && m.descriptor().equals("()I") && c.result().type().equals(IrType.INT);
            boolean slice = (m.owner().equals("иркут/память/Срез") || m.owner().equals("иркут/память/Буфер")) &&
                (m.name().equals("размер") || m.name().equals("размер_в_байтах")) && m.descriptor().equals("()J") && c.result().type().equals(IrType.LONG);
            if (array || slice) return new Key("size", canonical(c.receiver(),copies), c.result().type(), m.owner()+"."+m.name());
        }
        return null;
    }

    static void run(Mir.Function fn, boolean checks, boolean lengths) {
        if ((!checks && !lengths) || fn.isConstructor || fn.dominatorTree == null || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        var copies = new HashMap<Integer,Mir.Value>();
        for (var b : fn.blocks) for (var ins : b.instructions)
            if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type())) copies.put(c.result().id(),c.source());
        var table = new HashMap<Key, Mir.Value>();
        var introduced = new HashMap<Integer, java.util.List<Key>>();
        var stack = new ArrayDeque<Visit>();
        stack.push(new Visit(fn.entryBlockId, false));
        while (!stack.isEmpty()) {
            var visit = stack.pop();
            if (visit.exit()) {
                for (var k : introduced.remove(visit.block())) table.remove(k);
                continue;
            }
            var block = fn.blocks.get(visit.block());
            var local = new java.util.ArrayList<Key>();
            for (int i = 0; i < block.instructions.size(); i++) {
                var ins = block.instructions.get(i);
                var k = key(ins, checks, lengths, copies);
                if (k == null) continue;
                var prior = table.get(k);
                if (prior != null) block.instructions.set(i, new Mir.CopyInstr(ins.line(), ins.result(), prior));
                else { table.put(k, ins.result()); local.add(k); }
            }
            introduced.put(block.id, local);
            stack.push(new Visit(block.id, true));
            var children = fn.dominatorTree.children(block.id);
            for (int i = children.size()-1; i >= 0; i--) stack.push(new Visit(children.get(i), false));
        }
    }
}
