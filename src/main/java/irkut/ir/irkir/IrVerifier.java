package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Строгий верификатор инвариантов SSA для Mid-IR (MIR).
 */
public final class IrVerifier {
    public record Violation(String functionName, int blockId, String message) {
        @Override
        public String toString() {
            return "[" + functionName + " @ bb" + blockId + "] " + message;
        }
    }

    public static List<Violation> verify(Mir.Module module) {
        List<Violation> violations = new ArrayList<>();
        for (Mir.Function fn : module.functions()) {
            violations.addAll(verifyFunction(fn));
        }
        return List.copyOf(violations);
    }

    public static void verifyOrThrow(Mir.Module module) {
        List<Violation> violations = verify(module);
        if (!violations.isEmpty()) {
            throw new IllegalStateException("ИРК-IR ошибка верификации SSA: " + violations.getFirst());
        }
    }

    public static List<Violation> verifyFunction(Mir.Function fn) {
        List<Violation> errors = new ArrayList<>();
        if (fn.blocks.isEmpty()) {
            errors.add(new Violation(fn.name, -1, "Функция не содержит базовых блоков"));
            return errors;
        }
        Map<Integer, Integer> defBlock = new HashMap<>();
        Map<Integer, Integer> defOrder = new HashMap<>();
        Set<Integer> definedIds = new HashSet<>();

        for (Mir.Value param : fn.parameters) {
            if (!definedIds.add(param.id())) {
                errors.add(new Violation(fn.name, fn.entryBlockId, "Повторное определение параметра " + param));
            }
            defBlock.put(param.id(), fn.entryBlockId);
            defOrder.put(param.id(), -2);
        }

        for (Mir.Block b : fn.blocks) {
            if (b.terminator == null) {
                errors.add(new Violation(fn.name, b.id, "Базовый блок не имеет терминатора"));
            } else {
                for (int succ : b.allSuccessorIds()) {
                    if (succ < 0 || succ >= fn.blocks.size()) {
                        errors.add(new Violation(fn.name, b.id, "Некорректный целевой блок перехода: bb" + succ));
                    }
                }
            }

            for (Mir.Phi phi : b.phis) {
                if (!definedIds.add(phi.result().id())) {
                    errors.add(new Violation(fn.name, b.id, "Повторное SSA-определение в phi: " + phi.result()));
                }
                defBlock.put(phi.result().id(), b.id);
                defOrder.put(phi.result().id(), -1);
            }

            for (int idx = 0; idx < b.instructions.size(); idx++) {
                Mir.Instr instr = b.instructions.get(idx);
                if (instr.result() != null) {
                    if (!definedIds.add(instr.result().id())) {
                        errors.add(new Violation(fn.name, b.id, "Нарушение единственности SSA-определения: " + instr.result()));
                    }
                    defBlock.put(instr.result().id(), b.id);
                    defOrder.put(instr.result().id(), idx);
                }
            }
        }

        DominatorTree dom = fn.dominatorTree;
        if (dom == null) {
            List<List<Integer>> succs = fn.blocks.stream().map(Mir.Block::allSuccessorIds).toList();
            List<List<Integer>> preds = fn.blocks.stream().map(b -> List.copyOf(b.predecessors)).toList();
            dom = DominatorTree.compute(fn.blocks.size(), fn.entryBlockId, succs, preds);
        }

        for (Mir.Block b : fn.blocks) {
            if (!dom.isReachable(b.id)) continue;

            for (Mir.Phi phi : b.phis) {
                if (phi.incomingByBlock().size() != b.predecessors.size()) {
                    errors.add(new Violation(fn.name, b.id, "Phi " + phi.result() + " имеет " + phi.incomingByBlock().size() + " входов при " + b.predecessors.size() + " предшественниках"));
                }
                for (int pred : b.predecessors) {
                    Mir.Value inVal = phi.incomingByBlock().get(pred);
                    if (inVal == null) {
                        errors.add(new Violation(fn.name, b.id, "Phi " + phi.result() + " не содержит вход от предшественника bb" + pred));
                        continue;
                    }
                    if (!phi.result().type().equals(inVal.type())) {
                        errors.add(new Violation(fn.name, b.id, "Несовместимый тип входа phi " + phi.result()
                            + ": bb" + pred + " -> " + inVal));
                    }
                    Integer dBlock = defBlock.get(inVal.id());
                    if (dBlock == null) {
                        errors.add(new Violation(fn.name, b.id, "Phi " + phi.result() + " ссылается на неопределённое значение " + inVal));
                    } else if (dom.isReachable(pred) && !dom.dominates(dBlock, pred)) {
                        errors.add(new Violation(fn.name, b.id, "Определение " + inVal + " (bb" + dBlock + ") не доминирует над входом phi bb" + pred));
                    }
                }
            }

            for (int idx = 0; idx < b.instructions.size(); idx++) {
                Mir.Instr instr = b.instructions.get(idx);
                for (Mir.Value operand : operandsOf(instr)) {
                    if (operand == null) continue;
                    checkUse(fn.name, b.id, idx, operand, defBlock, defOrder, dom, errors);
                }
            }

            if (b.terminator != null) {
                int termOrder = b.instructions.size();
                if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null) {
                    checkUse(fn.name, b.id, termOrder, bt.condition(), defBlock, defOrder, dom, errors);
                } else if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null) {
                    checkUse(fn.name, b.id, termOrder, st.selector(), defBlock, defOrder, dom, errors);
                } else if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null) {
                    checkUse(fn.name, b.id, termOrder, rt.value(), defBlock, defOrder, dom, errors);
                } else if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null) {
                    checkUse(fn.name, b.id, termOrder, tt.exception(), defBlock, defOrder, dom, errors);
                }
            }
        }
        return errors;
    }

    private static void checkUse(String fnName, int useBlock, int useOrder, Mir.Value val,
                                 Map<Integer, Integer> defBlock, Map<Integer, Integer> defOrder,
                                 DominatorTree dom, List<Violation> errors) {
        Integer dBlock = defBlock.get(val.id());
        if (dBlock == null) {
            errors.add(new Violation(fnName, useBlock, "Использование неопределённого SSA-значения " + val));
            return;
        }
        if (dBlock == useBlock) {
            int dOrd = defOrder.getOrDefault(val.id(), -1);
            if (dOrd >= useOrder) {
                errors.add(new Violation(fnName, useBlock, "Использование SSA-значения " + val + " до его определения в том же блоке"));
            }
        } else if (!dom.dominates(dBlock, useBlock)) {
            errors.add(new Violation(fnName, useBlock, "Определение " + val + " в bb" + dBlock + " не доминирует над использованием в bb" + useBlock));
        }
    }

    public static List<Mir.Value> operandsOf(Mir.Instr instr) {
        if (instr instanceof Mir.DebugBindInstr db) return db.value()==null ? List.of() : List.of(db.value());
        if (instr instanceof Mir.CopyInstr ci) return List.of(ci.source());
        if (instr instanceof Mir.UnaryInstr ui) return List.of(ui.operand());
        if (instr instanceof Mir.BinaryInstr bi) return List.of(bi.left(), bi.right());
        if (instr instanceof Mir.FieldLoadInstr fl) return fl.receiver() != null ? List.of(fl.receiver()) : List.of();
        if (instr instanceof Mir.FieldStoreInstr fs) return fs.receiver() != null ? List.of(fs.receiver(), fs.value()) : List.of(fs.value());
        if (instr instanceof Mir.ArrayLoadInstr al) return List.of(al.array(), al.index());
        if (instr instanceof Mir.ArrayStoreInstr as) return List.of(as.array(), as.index(), as.value());
        if (instr instanceof Mir.RawStoreInstr rs) return rs.receiver() == null ? List.of(rs.value()) : List.of(rs.receiver(), rs.value());
        if (instr instanceof Mir.EnumEntryInstr ee) return ee.arguments();
        if (instr instanceof Mir.ForwardCtorInstr ci) {
            List<Mir.Value> ops = new ArrayList<>(); ops.add(ci.receiver()); ops.addAll(ci.arguments()); return ops;
        }
        if (instr instanceof Mir.ConstructorInitInstr ci) {
            List<Mir.Value> ops = new ArrayList<>();
            ops.add(ci.receiver()); ops.addAll(ci.arguments()); return ops;
        }
        if (instr instanceof Mir.NativeCallInstr nc) return nc.arguments();
        if (instr instanceof Mir.CallInstr ci) {
            List<Mir.Value> ops = new ArrayList<>();
            if (ci.receiver() != null) ops.add(ci.receiver());
            ops.addAll(ci.arguments());
            return ops;
        }
        if (instr instanceof Mir.NewObjectInstr no) return no.arguments();
        if (instr instanceof Mir.NewArrayInstr na) return List.of(na.length());
        if (instr instanceof Mir.CastInstr ca) return List.of(ca.source());
        if (instr instanceof Mir.InstanceOfInstr io) return List.of(io.source());
        if (instr instanceof Mir.PrintInstr pr) {
            List<Mir.Value> ops = new ArrayList<>();
            if (pr.value() != null) ops.add(pr.value());
            if (pr.end() != null) ops.add(pr.end());
            return ops;
        }
        if (instr instanceof Mir.ConcatInstr cc) return cc.parts();
        if (instr instanceof Mir.LambdaInstr li) return li.captureValues();
        if (instr instanceof Mir.AnonymousClassInstr ac) {
            List<Mir.Value> ops = new ArrayList<>(ac.superArgs().size() + ac.captureValues().size());
            ops.addAll(ac.superArgs());
            ops.addAll(ac.captureValues());
            return ops;
        }
        if (instr instanceof Mir.ConvertInstr cv) return List.of(cv.source());
        if (instr instanceof Mir.CheckNotNullInstr cnn) return List.of(cnn.source());
        return List.of();
    }
}
