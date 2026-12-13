package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ReadOnlyCalls {
    private static final String ARRAY = "иркут.коллекции.Массив";
    private static final int MAX_BLOCKS = 128, MAX_INSTRUCTIONS = 4096, MAX_ALLOCATIONS = 16, MAX_FACTS = 128;
    private record Reader(Mir.Function function, int parameter, IrType element, int cost, Set<Integer> indices) {}
    private record Key(SemanticAnalyzer.FunctionSymbol target, List<Integer> arguments) {}
    private final Map<SemanticAnalyzer.FunctionSymbol, Reader> readers = new IdentityHashMap<>();

    private final ModuleCallTargets targets;
    private final TotalCalls total;

    private ReadOnlyCalls(Mir.Module module) {
        targets = new ModuleCallTargets(module);
        total = new TotalCalls(module, targets);
        for (int round = 0; round < 16; round++) {
            boolean changed = false;
            var next = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Reader>();
            for (var fn : module.functions()) {
                if (fn.hirSource == null || fn.hirSource.symbol() == null) continue;
                var symbol = fn.hirSource.symbol();
                if (!targets.unique(fn) || readers.containsKey(symbol)) continue;
                var reader = certify(fn);
                if (reader != null) { next.put(symbol, reader); changed = true; }
            }
            readers.putAll(next);
            if (!changed) break;
        }
    }

    private Reader certify(Mir.Function fn) {
        if (fn.ownerClass != null || !fn.isStatic || fn.isConstructor || fn.hirSource == null || fn.hirSource.symbol() == null) return null;
        var symbol = fn.hirSource.symbol();
        if (symbol.ownerClass != null || !fn.name.equals(symbol.syntax.name) || symbol.syntax.nativeSpec != null || symbol.syntax.abstractMethod
                || !symbol.syntax.typeParameters.isEmpty() || !TotalCalls.scalar(fn.returnType) || !fn.returnType.descriptor().equals(symbol.returnType.descriptor)
                || fn.parameters.size() != symbol.parameters.size() || !TotalCalls.acyclic(fn)) return null;
        int parameter = -1;
        IrType element = null;
        for (int i = 0; i < fn.parameters.size(); i++) {
            var type = fn.parameters.get(i).type();
            if (ARRAY.equals(type.className()) && !type.nullable() && parameter < 0) {
                int kind = PrimitiveCollectionTypes.kind(symbol.syntax.parameters.get(i).typeName, "Массив");
                if (kind == 0 || !TotalCalls.scalar(PrimitiveCollectionTypes.type(kind))) return null;
                parameter = i;
                element = PrimitiveCollectionTypes.type(kind);
            } else if (!TotalCalls.scalar(type) || !type.descriptor().equals(symbol.parameters.get(i).descriptor)) return null;
        }
        if (parameter < 0) return null;
        var aliases = new HashSet<Integer>(); aliases.add(fn.parameters.get(parameter).id());
        boolean changed;
        do {
            changed = false;
            for (var b : fn.blocks) for (var ins : b.instructions)
                if (alias(ins, aliases)) changed |= aliases.add(ins.result().id());
        } while (changed);
        var allocation = new LocalArrayScalarization.Allocation(null, fn.entryBlockId, -1, element);
        var constants = LocalArrayScalarization.constants(fn);
        int cost = 0, reads = 0;
        var indices = new HashSet<Integer>();
        for (var block : fn.blocks) {
            if (++cost > 256) return null;
            for (var phi : block.phis) {
                if (++cost > 256 || !TotalCalls.scalar(phi.result().type()) || phi.incomingByBlock().values().stream().anyMatch(v -> v == null || !v.type().equals(phi.result().type()))) return null;
            }
            for (var ins : block.instructions) {
                if (++cost > 256) return null;
                if (TotalCalls.local(ins) || alias(ins, aliases)) continue;
                if (ins instanceof Mir.CallInstr call) {
                    int scalarCost = total.cost(call);
                    if (scalarCost >= 0) {
                        cost += scalarCost;
                        if (cost > 256) return null;
                        continue;
                    }
                    var nested = target(call);
                    if (nested != null && nested.element().equals(element) && aliases.contains(argument(call,nested.parameter()).id())) {
                        cost += nested.cost();
                        if (cost > 256) return null;
                        indices.addAll(nested.indices());
                        reads++;
                        continue;
                    }
                }
                var access = LocalArrayScalarization.access(ins, allocation, aliases, constants, false);
                if (access == null || access.stored() != null || ins.result() == null || !TotalCalls.scalar(ins.result().type())) return null;
                reads++;
                if (access.index() != -1) indices.add(access.index());
            }
        }
        return reads > 0 ? new Reader(fn, parameter, element, cost, Set.copyOf(indices)) : null;
    }

    private Reader target(Mir.CallInstr call) {
        var fn = targets.resolve(call);
        if (fn == null) return null;
        var reader = readers.get(call.irkutTarget());
        if (reader == null || reader.function() != fn) return null;
        for (int i = 0; i < fn.parameters.size(); i++) {
            var arg = ModuleCallTargets.argument(call, i).type();
            if (i == reader.parameter()) {
                if (!(ARRAY.equals(arg.className()) || arg.equals(IrType.OBJECT)) || arg.nullable()) return null;
            } else if (!fn.parameters.get(i).type().equals(arg)) return null;
        }
        return reader;
    }

    private static Mir.Value argument(Mir.CallInstr call, int parameter) {
        return ModuleCallTargets.argument(call, parameter);
    }

    private static boolean alias(Mir.Instr ins, Set<Integer> aliases) {
        if (LocalArrayScalarization.alias(ins, aliases)) return true;
        return ins instanceof Mir.ConvertInstr c && !c.numericCast() && aliases.contains(c.source().id()) &&
                (ARRAY.equals(c.source().type().className()) || c.source().type().equals(IrType.OBJECT)) && c.targetType().equals(IrType.OBJECT) && c.result().type().equals(IrType.OBJECT);
    }

    private static List<Mir.Block> acyclicOrder(Mir.Function fn) {
        var degrees = new HashMap<Integer,Integer>();
        for (var b : fn.blocks) if (fn.dominatorTree.isReachable(b.id)) degrees.put(b.id, 0);
        for (var b : fn.blocks) if (degrees.containsKey(b.id)) for (int successor : b.terminator.successorIds()) {
            if (!degrees.containsKey(successor)) return List.of();
            degrees.merge(successor,1,Integer::sum);
        }
        var queue = new ArrayDeque<Integer>();
        degrees.forEach((id,n) -> { if (n == 0) queue.add(id); });
        var order = new ArrayList<Mir.Block>();
        while (!queue.isEmpty()) {
            var b = fn.blocks.get(queue.removeFirst());
            order.add(b);
            for (int successor : b.terminator.successorIds()) if (degrees.merge(successor,-1,Integer::sum) == 0) queue.add(successor);
        }
        return order.size() == degrees.size() ? List.copyOf(order) : List.of();
    }

    private boolean optimize(Mir.Function fn, LocalArrayScalarization.Allocation allocation, Map<Integer,Integer> constants, List<Mir.Block> order) {
        int root = allocation.instruction().result().id();
        var aliases = new HashSet<Integer>(); aliases.add(root);
        boolean changed;
        do {
            changed = false;
            for (var b : fn.blocks) for (var ins : b.instructions)
                if (alias(ins, aliases)) changed |= aliases.add(ins.result().id());
        } while (changed);
        var calls = new IdentityHashMap<Mir.Instr, Key>();
        var writes = new IdentityHashMap<Mir.Instr, Integer>();
        for (var b : fn.blocks) {
            for (var phi : b.phis) if (phi.incomingByBlock().values().stream().anyMatch(v -> aliases.contains(v.id()))) return false;
            var terminal = LocalArrayScalarization.terminalUse(b.terminator);
            if (terminal != null && aliases.contains(terminal.id())) return false;
            for (var ins : b.instructions) {
                if (IrVerifier.operandsOf(ins).stream().noneMatch(v -> v != null && aliases.contains(v.id()))) continue;
                if (!fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(allocation.block(), b.id)) return false;
                if (ins instanceof Mir.DebugBindInstr || alias(ins, aliases)) continue;
                var access = LocalArrayScalarization.access(ins, allocation, aliases, constants, false);
                if (access != null) {
                    if (access.stored() != null) writes.put(ins, access.index());
                    continue;
                }
                if (!(ins instanceof Mir.CallInstr call)) return false;
                var reader = target(call);
                if (reader == null || !reader.element().equals(allocation.type()) || !aliases.contains(argument(call, reader.parameter()).id())) return false;
                var ids = new ArrayList<Integer>();
                for (int i = 0; i < call.arguments().size(); i++) {
                    var arg = argument(call, i);
                    if (i != reader.parameter() && aliases.contains(arg.id())) return false;
                    ids.add(i == reader.parameter() ? root : arg.id());
                }
                calls.put(ins, new Key(call.irkutTarget(), List.copyOf(ids)));
            }
        }
        if (calls.size() < 2) return false;
        var defs = new HashMap<Integer,Integer>();
        for (var b : fn.blocks) for (var ins : b.instructions) if (ins.result() != null) defs.put(ins.result().id(), b.id);
        var exits = new HashMap<Integer,Map<Key,Mir.Value>>();
        boolean optimized = false;
        for (var b : order.isEmpty() ? fn.blocks : order) {
            if (!fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(allocation.block(), b.id)) continue;
            var facts = new HashMap<Key,Mir.Value>();
            if (!order.isEmpty() && b.id != allocation.block() && !b.predecessors.isEmpty()) {
                boolean first = true;
                for (int p : b.predecessors) {
                    var edge = exits.getOrDefault(p, Map.of());
                    if (first) { facts.putAll(edge); first = false; }
                    else facts.entrySet().removeIf(e -> !e.getValue().equals(edge.get(e.getKey())));
                }
                facts.entrySet().removeIf(e -> !defs.containsKey(e.getValue().id()) || !fn.dominatorTree.strictlyDominates(defs.get(e.getValue().id()), b.id));
            }
            for (int i = 0; i < b.instructions.size(); i++) {
                var ins = b.instructions.get(i);
                if (ins == allocation.instruction()) facts.clear();
                var written = writes.get(ins);
                if (written != null) facts.entrySet().removeIf(e -> {
                    var footprint = readers.get(e.getKey().target()).indices();
                    return !footprint.isEmpty() && (written < 0 || footprint.contains(-2) || footprint.contains(written));
                });
                var key = calls.get(ins);
                if (key == null) continue;
                var old = facts.get(key);
                if (old != null && old.id() != ins.result().id() && old.type().equals(ins.result().type())) {
                    b.instructions.set(i,new Mir.CopyInstr(ins.line(),ins.result(),old));
                    optimized = true;
                } else if (facts.size() < MAX_FACTS) facts.putIfAbsent(key, ins.result());
            }
            exits.put(b.id,Map.copyOf(facts));
        }
        return optimized;
    }

    public static void run(Mir.Module module, String profile) {
        var analysis = new ReadOnlyCalls(module);
        if (analysis.readers.isEmpty()) return;
        for (var fn : module.functions()) {
            if (fn.ownerClass != null || !fn.isStatic || fn.isConstructor || fn.hirSource == null || fn.dominatorTree == null ||
                    fn.blocks.size() > MAX_BLOCKS || !fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty()) ||
                    fn.blocks.stream().mapToInt(b -> b.instructions.size()).sum() > MAX_INSTRUCTIONS) continue;
            var constants = LocalArrayScalarization.constants(fn);
            var allocations = new ArrayList<LocalArrayScalarization.Allocation>();
            for (var b : fn.blocks) for (var ins : b.instructions) {
                var a = LocalArrayScalarization.allocation(ins,b.id,constants,false);
                if (a != null && TotalCalls.scalar(a.type())) allocations.add(a);
            }
            if (allocations.size() > MAX_ALLOCATIONS) continue;
            var order = acyclicOrder(fn);
            boolean changed = false;
            for (var a : allocations) changed |= analysis.optimize(fn,a,constants,order);
            if (changed) {
                ScalarValueNumbering.run(fn);
                ScalarValueNumbering.eliminateDead(fn);
                fn.summaryEffects = EffectSummary.summarize(fn,profile);
            }
        }
    }
}
