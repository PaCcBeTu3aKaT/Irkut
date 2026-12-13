package irkut.ir.irkir;

import irkut.interop.JavaInterop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ArrayMapReduceFusion {
    private ArrayMapReduceFusion() {}

    public static Mir.Module run(Mir.Module module, String profile) {
        var functions = new ArrayList<Mir.Function>();
        for (var fn : module.functions()) {
            var fused = switch (fn.blocks.size()) {
                case 7 -> fuse(fn);
                case 9 -> fuseFilter(fn);
                default -> fuseChain(fn);
            };
            if (fused != fn) fused.summaryEffects = EffectSummary.summarize(fused, profile);
            functions.add(fused);
        }
        return new Mir.Module(module.moduleName(), module.sourceFile(), module.entryInternalName(), functions);
    }

    private static Mir.Value root(Mir.Value value, Map<Integer, Mir.Instr> defs) {
        for (int i = 0; i < 64; i++) {
            if (!(defs.get(value.id()) instanceof Mir.CopyInstr copy) || !value.type().equals(copy.source().type())) break;
            value = copy.source();
        }
        return value;
    }

    private static boolean same(Mir.Value a, Mir.Value b, Map<Integer, Mir.Instr> defs) {
        return a != null && b != null && root(a, defs).id() == root(b, defs).id();
    }

    private static boolean constant(Mir.Value v, int number, Map<Integer, Mir.Instr> defs) {
        return v != null && v.type().equals(IrType.INT) && defs.get(root(v, defs).id()) instanceof Mir.ConstInstr c
            && c.literal() instanceof Number i && i.intValue() == number;
    }

    private static boolean jump(Mir.Block block, int target) {
        return block.terminator instanceof Mir.JumpTerm j && j.targetBlockId() == target;
    }

    private static boolean preds(Mir.Block b, Integer... expected) {
        return b.predecessors.size() == expected.length && Set.copyOf(b.predecessors).equals(Set.of(expected));
    }

    private static boolean scalar(Mir.Instr ins) {
        if (ins instanceof Mir.ConstInstr c) return c.result().type().isPrimitive() && c.literal() instanceof Number;
        if (ins instanceof Mir.CopyInstr c) return c.result().type().isPrimitive() && c.result().type().equals(c.source().type());
        if (ins instanceof Mir.BinaryInstr b) return b.result().type().isPrimitive() && b.left().type().isPrimitive()
            && b.right().type().isPrimitive() && Set.of("+", "-", "*", "&", "|", "^", "<<", ">>", ">>>").contains(b.operator())
            && b.effects().contains(Mir.Effect.PURE);
        return ins instanceof Mir.UnaryInstr u && u.result().type().isPrimitive() && u.operand().type().isPrimitive()
            && Set.of("-", "+", "~").contains(u.operator());
    }

    private static boolean header(Mir.Block b, Mir.Phi index, Mir.Value n, int body, int exit, Map<Integer, Mir.Instr> defs) {
        if (!(b.terminator instanceof Mir.BranchTerm branch) || branch.trueBlockId() != body || branch.falseBlockId() != exit
            || b.instructions.size() != 1 || !(b.instructions.getFirst() instanceof Mir.BinaryInstr cmp)
            || !same(cmp.result(), branch.condition(), defs) || !cmp.operator().equals("<")) return false;
        return index.result().type().equals(IrType.INT) && same(cmp.left(), index.result(), defs) && same(cmp.right(), n, defs);
    }

    private static boolean induction(Mir.Phi phi, int pre, int latch, Map<Integer, Mir.Instr> defs, Mir.Block body) {
        if (phi.incomingByBlock().size() != 2 || !constant(phi.incomingByBlock().get(pre), 0, defs)) return false;
        var next = phi.incomingByBlock().get(latch);
        return next != null && defs.get(root(next, defs).id()) instanceof Mir.BinaryInstr add && body.instructions.contains(add)
            && add.operator().equals("+") && same(add.left(), phi.result(), defs) && constant(add.right(), 1, defs);
    }

    private static Mir.Function fuse(Mir.Function fn) {
        if (fn.isConstructor || !fn.isStatic || fn.entryBlockId != 0 || fn.blocks.size() != 7 || !fn.exceptionEdges.isEmpty()) return fn;
        if (!fn.returnType.equals(IrType.INT) && !fn.returnType.equals(IrType.LONG)) return fn;
        var defs = new HashMap<Integer, Mir.Instr>();
        for (var b : fn.blocks) {
            if (!b.debugScopeAtEntry.isEmpty() || !b.exceptionalSuccessors.isEmpty()) return fn;
            for (var ins : b.instructions) {
                if (ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr) return fn;
                if (ins.result() != null) defs.put(ins.result().id(), ins);
            }
        }
        var p = fn.blocks.get(0); var h = fn.blocks.get(1); var m = fn.blocks.get(2);
        var q = fn.blocks.get(3); var k = fn.blocks.get(4); var r = fn.blocks.get(5); var e = fn.blocks.get(6);
        if (!preds(p) || !preds(h, 0, 2) || !preds(m, 1) || !preds(q, 1) || !preds(k, 3, 5) || !preds(r, 4) || !preds(e, 4)
            || !jump(p, 1) || !jump(m, 1) || !jump(q, 4) || !jump(r, 4) || !p.phis.isEmpty() || !m.phis.isEmpty()
            || !q.phis.isEmpty() || !r.phis.isEmpty() || !e.phis.isEmpty() || h.phis.size() != 1 || k.phis.size() != 2) return fn;
        Mir.NewArrayInstr allocation = null;
        Mir.FieldLoadInstr length = null;
        for (var ins : p.instructions) {
            if (ins instanceof Mir.NewArrayInstr a && allocation == null) allocation = a;
            else if (ins instanceof Mir.FieldLoadInstr l && length == null) length = l;
            else if (!scalar(ins)) return fn;
        }
        if (allocation == null || length == null || allocation.rawNewArray() == null || allocation.rawList() != null
            || !same(allocation.length(), length.result(), defs) || length.isStatic() || !length.fieldName().equals("length")
            || length.fieldSymbol() != null || length.javaField() != null || length.receiver() == null
            || !length.result().type().equals(IrType.INT) || !fn.parameters.contains(length.receiver())) return fn;
        var type = fn.returnType;
        String descriptor = "[" + type.descriptor();
        var component = type.equals(IrType.INT) ? JavaInterop.JavaType.INT : JavaInterop.JavaType.LONG;
        var temp = allocation.result(); var input = length.receiver(); var n = length.result();
        if (!descriptor.equals(temp.type().descriptor()) || !descriptor.equals(input.type().descriptor()) || !descriptor.equals(length.owner())) return fn;
        var i = h.phis.getFirst();
        var j = k.phis.stream().filter(x -> header(k, x, n, 5, 6, defs)).findFirst().orElse(null);
        if (j == null || !header(h, i, n, 2, 3, defs) || !induction(i, 0, 2, defs, m) || !induction(j, 3, 5, defs, r)) return fn;
        var acc = k.phis.stream().filter(x -> x != j).findFirst().orElseThrow();
        if (!acc.result().type().equals(type) || acc.incomingByBlock().size() != 2 || acc.incomingByBlock().get(3) == null
            || acc.incomingByBlock().get(5) == null || !acc.incomingByBlock().get(3).type().equals(type)) return fn;
        for (var ins : q.instructions) if (!(ins instanceof Mir.ConstInstr) || !scalar(ins)) return fn;
        var seed = root(acc.incomingByBlock().get(3), defs);
        if (!fn.parameters.contains(seed) && p.instructions.stream().noneMatch(x -> x.result() != null && x.result().id() == seed.id())
            && q.instructions.stream().noneMatch(x -> x.result() != null && x.result().id() == seed.id())) return fn;
        if (!e.instructions.isEmpty() || !(e.terminator instanceof Mir.ReturnTerm ret) || !same(ret.value(), acc.result(), defs)) return fn;
        Mir.ArrayLoadInstr sourceLoad = null;
        Mir.ArrayStoreInstr store = null;
        var producer = new ArrayList<Mir.Instr>();
        for (var ins : m.instructions) {
            if (ins instanceof Mir.ArrayLoadInstr l && sourceLoad == null && same(l.array(), input, defs) && same(l.index(), i.result(), defs)
                && l.javaComponent() == component && l.genericSignature() == null && l.result().type().equals(type)) {
                sourceLoad = l; producer.add(l);
            } else if (ins instanceof Mir.ArrayStoreInstr s && store == null && same(s.array(), temp, defs) && same(s.index(), i.result(), defs)
                && s.javaComponent() == component && s.genericSignature() == null && s.value().type().equals(type)) store = s;
            else if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type()) && c.result().type().isReference()
                && (same(c.source(), temp, defs) || same(c.source(), input, defs))) {
                if (same(c.source(), input, defs)) producer.add(c);
            } else if (scalar(ins)) producer.add(ins);
            else return fn;
        }
        if (sourceLoad == null || store == null) return fn;
        Mir.ArrayLoadInstr load = null;
        Mir.BinaryInstr reduction = null;
        var step = root(j.incomingByBlock().get(5), defs);
        var accumulated = root(acc.incomingByBlock().get(5), defs);
        for (var ins : r.instructions) {
            if (ins instanceof Mir.ArrayLoadInstr l && load == null && same(l.array(), temp, defs) && same(l.index(), j.result(), defs)
                && l.javaComponent() == component && l.genericSignature() == null && l.result().type().equals(type)) load = l;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == accumulated.id() && b.operator().equals("+") && b.result().type().equals(type)) reduction = b;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == step.id()) { if (!scalar(b)) return fn; }
            else if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type()) && (c.result().type().isPrimitive() || same(c.source(), temp, defs))) { }
            else if (ins instanceof Mir.ConstInstr && scalar(ins)) { }
            else return fn;
        }
        if (load == null || reduction == null || !same(reduction.left(), acc.result(), defs) || !same(reduction.right(), load.result(), defs)) return fn;
        var b0 = new Mir.Block(0, p.label); var b1 = new Mir.Block(1, "fusion.hdr"); var b2 = new Mir.Block(2, "fusion.body"); var b3 = new Mir.Block(3, e.label);
        for (var ins : p.instructions) if (ins != allocation) b0.instructions.add(ins);
        b0.instructions.addAll(q.instructions);
        b0.terminator = p.terminator;
        b1.phis.add(i);
        b1.phis.add(new Mir.Phi(acc.result(), acc.variableName(), Map.of(0, seed, 2, reduction.result())));
        b1.instructions.addAll(h.instructions);
        var branch = (Mir.BranchTerm) h.terminator;
        b1.terminator = new Mir.BranchTerm(branch.line(), branch.condition(), 2, 3);
        b2.instructions.addAll(producer);
        b2.instructions.add(new Mir.BinaryInstr(reduction.line(), reduction.result(), "+", acc.result(), store.value()));
        b2.terminator = m.terminator;
        b3.terminator = new Mir.ReturnTerm(ret.line(), acc.result());
        var fused = ControlFlowRewrite.rebuild(fn, fn.parameters, List.of(b0,b1,b2,b3), 0, fn.nextValueId);
        return IrVerifier.verifyFunction(fused).isEmpty() ? fused : fn;
    }
    private static Mir.Instr remapScalar(Mir.Instr ins, Map<Integer, Mir.Value> values) {
        if (!scalar(ins) || !ins.result().type().isIntegral()) return null;
        if (ins instanceof Mir.ConstInstr) return ins;
        if (ins instanceof Mir.CopyInstr c) {
            var v = values.get(c.source().id());
            return v != null && v.type().equals(c.source().type()) ? new Mir.CopyInstr(c.line(), c.result(), v) : null;
        }
        if (ins instanceof Mir.BinaryInstr b) {
            var l = values.get(b.left().id()); var r = values.get(b.right().id());
            return l != null && r != null && l.type().isIntegral() && r.type().isIntegral()
                && l.type().equals(b.left().type()) && r.type().equals(b.right().type())
                ? new Mir.BinaryInstr(b.line(), b.result(), b.operator(), l, r) : null;
        }
        if (ins instanceof Mir.UnaryInstr u) {
            var v = values.get(u.operand().id());
            return v != null && v.type().isIntegral() && v.type().equals(u.operand().type())
                ? new Mir.UnaryInstr(u.line(), u.result(), u.operator(), v) : null;
        }
        return null;
    }

    private static Mir.Function fuseChain(Mir.Function fn) {
        int count = fn.blocks.size();
        if (fn.isConstructor || !fn.isStatic || fn.entryBlockId != 0 || count < 10 || count > 16
            || (count - 1) % 3 != 0 || !fn.exceptionEdges.isEmpty()) return fn;
        var type = fn.returnType;
        if (!type.equals(IrType.INT) && !type.equals(IrType.LONG)) return fn;
        int maps = (count - 1) / 3 - 1;
        String descriptor = "[" + type.descriptor();
        var component = type.equals(IrType.INT) ? JavaInterop.JavaType.INT : JavaInterop.JavaType.LONG;
        var defs = new HashMap<Integer, Mir.Instr>();
        for (int b = 0; b < count; b++) {
            var block = fn.blocks.get(b);
            if (block.id != b || !block.debugScopeAtEntry.isEmpty() || !block.exceptionalSuccessors.isEmpty()) return fn;
            for (var ins : block.instructions) {
                if (ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr) return fn;
                if (ins.result() != null) defs.put(ins.result().id(), ins);
            }
        }
        var indices = new ArrayList<Mir.Phi>();
        var globals = new HashMap<Integer, Mir.Value>();
        for (var v : fn.parameters) if (v.type().isIntegral()) globals.put(v.id(), v);
        var prelude = new ArrayList<Mir.Instr>();
        var allocations = new HashMap<Integer, Mir.NewArrayInstr>();
        Mir.FieldLoadInstr length = null;
        for (int stage = 0; stage <= maps; stage++) {
            int p = 3 * stage, h = p + 1, m = p + 2;
            var pre = fn.blocks.get(p); var head = fn.blocks.get(h); var body = fn.blocks.get(m);
            if (!(p == 0 ? preds(pre) : preds(pre, p - 2)) || !preds(head, p, m) || !preds(body, h)
                || !jump(pre, h) || !jump(body, h) || !pre.phis.isEmpty() || !body.phis.isEmpty()
                || head.phis.size() != (stage == maps ? 2 : 1)) return fn;
            for (var ins : pre.instructions) {
                if (ins instanceof Mir.FieldLoadInstr l && stage == 0 && length == null) {
                    if (l.isStatic() || !l.fieldName().equals("length") || l.fieldSymbol() != null || l.javaField() != null
                        || l.receiver() == null || !fn.parameters.contains(l.receiver()) || !l.result().type().equals(IrType.INT)
                        || !descriptor.equals(l.receiver().type().descriptor()) || !descriptor.equals(l.owner())) return fn;
                    length = l; prelude.add(l); globals.put(l.result().id(), l.result());
                } else if (ins instanceof Mir.NewArrayInstr a) {
                    if (length == null || stage == maps || a.rawNewArray() == null || a.rawList() != null
                        || !descriptor.equals(a.result().type().descriptor()) || !same(a.length(), length.result(), defs)
                        || allocations.put(a.result().id(), a) != null) return fn;
                } else {
                    var copy = remapScalar(ins, globals);
                    if (copy == null) return fn;
                    prelude.add(copy); globals.put(copy.result().id(), copy.result());
                }
            }
            if (length == null) return fn;
            var n = length.result();
            var index = head.phis.stream().filter(x -> header(head, x, n, m, p + 3, defs)).findFirst().orElse(null);
            if (index == null || !induction(index, p, m, defs, body)) return fn;
            indices.add(index);
        }
        if (allocations.size() != maps) return fn;
        var exit = fn.blocks.getLast();
        if (!preds(exit, count - 3) || !exit.phis.isEmpty() || !exit.instructions.isEmpty()
            || !(exit.terminator instanceof Mir.ReturnTerm ret)) return fn;
        var firstIndex = indices.getFirst();
        var source = length.receiver();
        Mir.Value previous = null;
        var used = new java.util.HashSet<Integer>();
        var producer = new ArrayList<Mir.Instr>();
        for (int stage = 0; stage < maps; stage++) {
            var body = fn.blocks.get(3 * stage + 2);
            var index = indices.get(stage).result();
            var values = new HashMap<>(globals);
            values.put(index.id(), firstIndex.result());
            Mir.ArrayLoadInstr load = null;
            Mir.ArrayStoreInstr store = null;
            Mir.Value mapped = null;
            for (var ins : body.instructions) {
                if (ins instanceof Mir.ArrayLoadInstr l) {
                    if (load != null || !same(l.array(), source, defs) || !same(l.index(), index, defs)
                        || l.javaComponent() != component || l.genericSignature() != null || !l.result().type().equals(type)) return fn;
                    load = l;
                    if (stage == 0) {
                        producer.add(new Mir.ArrayLoadInstr(l.line(), l.result(), source, firstIndex.result(), component, null));
                        values.put(l.result().id(), l.result());
                    } else values.put(l.result().id(), previous);
                } else if (ins instanceof Mir.ArrayStoreInstr s) {
                    var dest = root(s.array(), defs);
                    if (store != null || !allocations.containsKey(dest.id()) || used.contains(dest.id())
                        || !same(s.index(), index, defs) || s.javaComponent() != component || s.genericSignature() != null
                        || !s.value().type().equals(type)) return fn;
                    store = s; mapped = values.get(s.value().id());
                    if (mapped == null || !mapped.type().equals(type)) return fn;
                } else if (ins instanceof Mir.CopyInstr c && c.result().type().isReference()) {
                    var base = root(c.source(), defs);
                    if (!c.result().type().equals(c.source().type()) || (!same(base, source, defs) && !allocations.containsKey(base.id()))) return fn;
                } else {
                    var copy = remapScalar(ins, values);
                    if (copy == null) return fn;
                    producer.add(copy); values.put(copy.result().id(), copy.result());
                }
            }
            if (load == null || store == null) return fn;
            source = root(store.array(), defs); used.add(source.id()); previous = mapped;
            if (stage == 0 && !values.containsKey(firstIndex.incomingByBlock().get(2).id())) return fn;
        }
        if (!used.equals(allocations.keySet())) return fn;
        int p = maps * 3, latch = p + 2;
        var lastIndex = indices.getLast();
        var acc = fn.blocks.get(p + 1).phis.stream().filter(x -> x != lastIndex).findFirst().orElseThrow();
        if (!acc.result().type().equals(type) || acc.incomingByBlock().size() != 2 || !same(ret.value(), acc.result(), defs)) return fn;
        var initial = acc.incomingByBlock().get(p); var next = acc.incomingByBlock().get(latch);
        if (initial == null || next == null) return fn;
        var seed = globals.get(root(initial, defs).id());
        if (seed == null || !seed.type().equals(type)) return fn;
        var step = root(lastIndex.incomingByBlock().get(latch), defs);
        var accumulated = root(next, defs);
        Mir.ArrayLoadInstr load = null; Mir.BinaryInstr reduction = null;
        for (var ins : fn.blocks.get(latch).instructions) {
            if (ins instanceof Mir.ArrayLoadInstr l && load == null && same(l.array(), source, defs)
                && same(l.index(), lastIndex.result(), defs) && l.javaComponent() == component
                && l.genericSignature() == null && l.result().type().equals(type)) load = l;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == accumulated.id() && b.operator().equals("+")
                && b.result().type().equals(type)) reduction = b;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == step.id() && scalar(b)) { }
            else if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type())
                && (c.result().type().isPrimitive() || same(c.source(), source, defs))) { }
            else if (ins instanceof Mir.ConstInstr && scalar(ins)) { }
            else return fn;
        }
        if (load == null || reduction == null || !same(reduction.left(), acc.result(), defs) || !same(reduction.right(), load.result(), defs)) return fn;
        var firstHead = fn.blocks.get(1);
        var firstBody = fn.blocks.get(2);
        var b0 = new Mir.Block(0, fn.blocks.getFirst().label); var b1 = new Mir.Block(1, "fusion.chain.hdr");
        var b2 = new Mir.Block(2, "fusion.chain.body"); var b3 = new Mir.Block(3, exit.label);
        b0.instructions.addAll(prelude); b0.terminator = fn.blocks.getFirst().terminator;
        b1.phis.add(firstIndex);
        b1.phis.add(new Mir.Phi(acc.result(), acc.variableName(), Map.of(0, seed, 2, reduction.result())));
        b1.instructions.addAll(firstHead.instructions);
        var branch = (Mir.BranchTerm) firstHead.terminator;
        b1.terminator = new Mir.BranchTerm(branch.line(), branch.condition(), 2, 3);
        b2.instructions.addAll(producer);
        b2.instructions.add(new Mir.BinaryInstr(reduction.line(), reduction.result(), "+", acc.result(), previous));
        b2.terminator = firstBody.terminator;
        b3.terminator = new Mir.ReturnTerm(ret.line(), acc.result());
        var fused = ControlFlowRewrite.rebuild(fn, fn.parameters, List.of(b0, b1, b2, b3), 0, fn.nextValueId);
        return IrVerifier.verifyFunction(fused).isEmpty() ? fused : fn;
    }

    private static Mir.Function fuseFilter(Mir.Function fn) {
        if (fn.isConstructor || !fn.isStatic || fn.entryBlockId != 0 || !fn.exceptionEdges.isEmpty()) return fn;
        var type = fn.returnType;
        if (!type.equals(IrType.INT) && !type.equals(IrType.LONG)) return fn;
        String descriptor = "[" + type.descriptor();
        var component = type.equals(IrType.INT) ? JavaInterop.JavaType.INT : JavaInterop.JavaType.LONG;
        var defs = new HashMap<Integer, Mir.Instr>();
        for (int id = 0; id < 9; id++) {
            var block = fn.blocks.get(id);
            if (block.id != id || !block.debugScopeAtEntry.isEmpty() || !block.exceptionalSuccessors.isEmpty()) return fn;
            for (var ins : block.instructions) {
                if (ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr) return fn;
                if (ins.result() != null) defs.put(ins.result().id(), ins);
            }
        }
        var p = fn.blocks.get(0); var h = fn.blocks.get(1); var test = fn.blocks.get(2);
        var q = fn.blocks.get(3); var yes = fn.blocks.get(4); var latch = fn.blocks.get(5);
        var r = fn.blocks.get(6); var sum = fn.blocks.get(7); var exit = fn.blocks.get(8);
        if (!preds(p) || !preds(h, 0, 5) || !preds(test, 1) || !preds(q, 1) || !preds(yes, 2)
            || !preds(latch, 2, 4) || !preds(r, 3, 7) || !preds(sum, 6) || !preds(exit, 6)
            || !jump(p, 1) || !jump(q, 6) || !jump(yes, 5) || !jump(latch, 1) || !jump(sum, 6)
            || !p.phis.isEmpty() || !test.phis.isEmpty() || !q.phis.isEmpty() || !yes.phis.isEmpty()
            || !sum.phis.isEmpty() || !exit.phis.isEmpty() || h.phis.size() != 2 || latch.phis.size() != 1 || r.phis.size() != 2
            || !(test.terminator instanceof Mir.BranchTerm pred) || pred.trueBlockId() != 4 || pred.falseBlockId() != 5) return fn;
        var globals = new HashMap<Integer, Mir.Value>();
        for (var v : fn.parameters) if (v.type().isIntegral()) globals.put(v.id(), v);
        var prelude = new ArrayList<Mir.Instr>();
        Mir.FieldLoadInstr length = null;
        Mir.NewArrayInstr allocation = null;
        for (var ins : p.instructions) {
            if (ins instanceof Mir.FieldLoadInstr l && length == null) {
                if (l.isStatic() || !l.fieldName().equals("length") || l.fieldSymbol() != null || l.javaField() != null
                    || l.receiver() == null || !fn.parameters.contains(l.receiver()) || !l.result().type().equals(IrType.INT)
                    || !descriptor.equals(l.receiver().type().descriptor()) || !descriptor.equals(l.owner())) return fn;
                length = l; prelude.add(l); globals.put(l.result().id(), l.result());
            } else if (ins instanceof Mir.NewArrayInstr a && allocation == null) {
                if (length == null || a.rawNewArray() == null || a.rawList() != null || !descriptor.equals(a.result().type().descriptor())
                    || !same(a.length(), length.result(), defs)) return fn;
                allocation = a;
            } else {
                var copy = remapScalar(ins, globals);
                if (copy == null) return fn;
                prelude.add(copy); globals.put(copy.result().id(), copy.result());
            }
        }
        if (length == null || allocation == null) return fn;
        var n = length.result(); var input = length.receiver(); var temp = allocation.result();
        var i = h.phis.stream().filter(x -> header(h, x, n, 2, 3, defs)).findFirst().orElse(null);
        if (i == null || !induction(i, 0, 5, defs, latch)) return fn;
        var k = h.phis.stream().filter(x -> x != i).findFirst().orElseThrow();
        var mergeK = latch.phis.getFirst();
        if (!k.result().type().equals(IrType.INT) || k.incomingByBlock().size() != 2 || !constant(k.incomingByBlock().get(0), 0, defs)
            || !same(k.incomingByBlock().get(5), mergeK.result(), defs) || !mergeK.result().type().equals(IrType.INT)
            || mergeK.incomingByBlock().size() != 2 || !same(mergeK.incomingByBlock().get(2), k.result(), defs)) return fn;
        var kNext = mergeK.incomingByBlock().get(4);
        if (kNext == null || !(defs.get(root(kNext, defs).id()) instanceof Mir.BinaryInstr incK) || !yes.instructions.contains(incK)
            || !incK.result().type().equals(IrType.INT) || !incK.operator().equals("+") || !same(incK.left(), k.result(), defs)
            || !constant(incK.right(), 1, defs)) return fn;
        var j = r.phis.stream().filter(x -> header(r, x, k.result(), 7, 8, defs)).findFirst().orElse(null);
        if (j == null || !induction(j, 3, 7, defs, sum)) return fn;
        var acc = r.phis.stream().filter(x -> x != j).findFirst().orElseThrow();
        if (!acc.result().type().equals(type) || acc.incomingByBlock().size() != 2 || !exit.instructions.isEmpty()
            || !(exit.terminator instanceof Mir.ReturnTerm ret) || !same(ret.value(), acc.result(), defs)) return fn;
        for (var ins : q.instructions) {
            var copy = remapScalar(ins, globals);
            if (copy == null) return fn;
            prelude.add(copy); globals.put(copy.result().id(), copy.result());
        }
        var seedIn = acc.incomingByBlock().get(3); var next = acc.incomingByBlock().get(7);
        if (seedIn == null || next == null) return fn;
        var seed = globals.get(root(seedIn, defs).id());
        if (seed == null || !seed.type().equals(type)) return fn;
        var values = new HashMap<>(globals); values.put(i.result().id(), i.result());
        var tested = new ArrayList<Mir.Instr>();
        Mir.ArrayLoadInstr sourceLoad = null;
        Mir.Value condition = null;
        for (var ins : test.instructions) {
            if (ins instanceof Mir.ArrayLoadInstr l) {
                if (sourceLoad != null || !same(l.array(), input, defs) || !same(l.index(), i.result(), defs)
                    || l.javaComponent() != component || l.genericSignature() != null || !l.result().type().equals(type)) return fn;
                sourceLoad = l; tested.add(new Mir.ArrayLoadInstr(l.line(), l.result(), input, i.result(), component, null));
                values.put(l.result().id(), l.result());
            } else if (ins instanceof Mir.CopyInstr c && c.result().type().isReference()) {
                if (!c.result().type().equals(c.source().type()) || !same(c.source(), input, defs)) return fn;
            } else if (ins instanceof Mir.BinaryInstr b && b.result().type().equals(IrType.BOOL)) {
                var left = values.get(b.left().id()); var right = values.get(b.right().id());
                if (condition != null || left == null || right == null || !left.type().isIntegral() || !right.type().equals(left.type())
                    || !Set.of("<", "<=", ">", ">=", "==", "!=").contains(b.operator()) || !same(b.result(), pred.condition(), defs)) return fn;
                tested.add(new Mir.BinaryInstr(b.line(), b.result(), b.operator(), left, right)); condition = b.result();
            } else {
                var copy = remapScalar(ins, values);
                if (copy == null) return fn;
                tested.add(copy); values.put(copy.result().id(), copy.result());
            }
        }
        if (sourceLoad == null || condition == null) return fn;
        var accepted = new ArrayList<Mir.Instr>();
        Mir.ArrayStoreInstr store = null;
        Mir.Value mapped = null;
        for (var ins : yes.instructions) {
            if (ins instanceof Mir.ArrayStoreInstr s) {
                if (store != null || !same(s.array(), temp, defs) || !same(s.index(), k.result(), defs)
                    || s.javaComponent() != component || s.genericSignature() != null || !s.value().type().equals(type)) return fn;
                store = s; mapped = values.get(s.value().id());
                if (mapped == null || !mapped.type().equals(type)) return fn;
            } else if (ins == incK) {
                if (store == null) return fn;
            } else if (ins instanceof Mir.CopyInstr c && c.result().type().isReference()) {
                if (!c.result().type().equals(c.source().type()) || !same(c.source(), temp, defs)) return fn;
            } else {
                var copy = remapScalar(ins, values);
                if (copy == null) return fn;
                accepted.add(copy); values.put(copy.result().id(), copy.result());
            }
        }
        if (store == null) return fn;
        var indexNext = i.incomingByBlock().get(5);
        var indexValues = new HashMap<>(globals); indexValues.put(i.result().id(), i.result());
        var increment = new ArrayList<Mir.Instr>();
        for (var ins : latch.instructions) {
            var copy = remapScalar(ins, indexValues);
            if (copy == null) return fn;
            increment.add(copy); indexValues.put(copy.result().id(), copy.result());
        }
        if (indexNext == null || !indexValues.containsKey(indexNext.id())) return fn;
        var step = root(j.incomingByBlock().get(7), defs); var accumulated = root(next, defs);
        Mir.ArrayLoadInstr load = null; Mir.BinaryInstr reduction = null;
        for (var ins : sum.instructions) {
            if (ins instanceof Mir.ArrayLoadInstr l && load == null && same(l.array(), temp, defs)
                && same(l.index(), j.result(), defs) && l.javaComponent() == component && l.genericSignature() == null && l.result().type().equals(type)) load = l;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == accumulated.id() && b.operator().equals("+") && b.result().type().equals(type)) reduction = b;
            else if (ins instanceof Mir.BinaryInstr b && b.result().id() == step.id() && scalar(b)) { }
            else if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type())
                && (c.result().type().isIntegral() || same(c.source(), temp, defs))) { }
            else if (ins instanceof Mir.ConstInstr && scalar(ins)) { }
            else return fn;
        }
        if (load == null || reduction == null || !same(reduction.left(), acc.result(), defs) || !same(reduction.right(), load.result(), defs)) return fn;
        var b0 = new Mir.Block(0, p.label); var b1 = new Mir.Block(1, "fusion.filter.hdr");
        var b2 = new Mir.Block(2, "fusion.filter.test"); var b3 = new Mir.Block(3, "fusion.filter.accept");
        var b4 = new Mir.Block(4, "fusion.filter.latch"); var b5 = new Mir.Block(5, exit.label);
        var merged = new Mir.Value(fn.nextValueId, type, "fusion.filter.acc");
        b0.instructions.addAll(prelude); b0.terminator = p.terminator;
        b1.phis.add(new Mir.Phi(i.result(), i.variableName(), Map.of(0, i.incomingByBlock().get(0), 4, indexNext)));
        b1.phis.add(new Mir.Phi(acc.result(), acc.variableName(), Map.of(0, seed, 4, merged)));
        b1.instructions.addAll(h.instructions);
        var branch = (Mir.BranchTerm) h.terminator;
        b1.terminator = new Mir.BranchTerm(branch.line(), branch.condition(), 2, 5);
        b2.instructions.addAll(tested); b2.terminator = new Mir.BranchTerm(pred.line(), condition, 3, 4);
        b3.instructions.addAll(accepted); b3.instructions.add(new Mir.BinaryInstr(reduction.line(), reduction.result(), "+", acc.result(), mapped));
        b3.terminator = new Mir.JumpTerm(yes.terminator.line(), 4);
        b4.phis.add(new Mir.Phi(merged, acc.variableName(), Map.of(2, acc.result(), 3, reduction.result())));
        b4.instructions.addAll(increment); b4.terminator = new Mir.JumpTerm(latch.terminator.line(), 1);
        b5.terminator = new Mir.ReturnTerm(ret.line(), acc.result());
        var fused = ControlFlowRewrite.rebuild(fn, fn.parameters, List.of(b0, b1, b2, b3, b4, b5), 0, fn.nextValueId + 1);
        return IrVerifier.verifyFunction(fused).isEmpty() ? fused : fn;
    }

}
