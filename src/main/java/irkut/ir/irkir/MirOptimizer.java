package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Единый оптимизирующий проход над MIR:
 * - SSA-свёртка констант и распространение копий;
 * - скалярная замена гарантированно ненулевых nullable-примитивов (бывший ScalarNullablePlan);
 * - двухслотовая скаляризация nullable-примитивов (значение + флаг присутствия, бывший NullablePairPlan);
 * - вычисление сводки эффектов с учётом профиля исполнения и флагов возможностей;
 * - удаление мёртвых чистых SSA-инструкций.
 */
public final class MirOptimizer {
    private MirOptimizer() {}

    public static void optimize(Mir.Module module, List<Ast.Stmt> topLevelStatements) {
        optimize(module, "auto", List.of());
    }

    public static void optimize(Mir.Module module, String executionProfile, List<String> features) {
        String profile = executionProfile == null ? "auto" : executionProfile;
        Set<String> featureSet = features == null ? Set.of() : Set.copyOf(features);
        for (Mir.Function fn : module.functions()) {
            optimizeFunction(fn, profile, featureSet);
        }
    }

    public static void optimizeFunction(Mir.Function fn) {
        optimizeFunction(fn, "auto", Set.of());
    }

    public static void optimizeFunction(Mir.Function fn, String executionProfile, Set<String> features) {
        int[] nextValId = new int[]{fn.nextValueId};

        if (!features.contains("no-mir-scalar-nullable")) {
            scalarizeNonNullPrimitives(fn);
            scalarizeNullablePairs(fn, nextValId);
            fn.nextValueId = nextValId[0];
        }

        Map<Integer, Object> constants = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            for (int i = 0; i < b.instructions.size(); i++) {
                Mir.Instr instr = b.instructions.get(i);
                if (instr instanceof Mir.ConstInstr ci && ci.literal() != null) {
                    constants.put(ci.result().id(), normalizeConstant(ci.literal(), ci.result().type()));
                } else if (instr instanceof Mir.CopyInstr cp && constants.containsKey(cp.source().id())) {
                    Object c = constants.get(cp.source().id());
                    constants.put(cp.result().id(), c);
                    b.instructions.set(i, new Mir.ConstInstr(cp.line(), cp.result(), c));
                } else if (instr instanceof Mir.BinaryInstr bi
                        && constants.containsKey(bi.left().id())
                        && constants.containsKey(bi.right().id())) {
                    Object folded = evalBinary(bi.operator(), constants.get(bi.left().id()), constants.get(bi.right().id()), bi.result().type());
                    if (folded != null) {
                        folded = normalizeConstant(folded, bi.result().type());
                        constants.put(bi.result().id(), folded);
                        b.instructions.set(i, new Mir.ConstInstr(bi.line(), bi.result(), folded));
                    }
                }
            }
        }

        EnumSet<Mir.Effect> summary = EnumSet.of(Mir.Effect.PURE, Mir.Effect.GPU_ELIGIBLE, Mir.Effect.LLVM_ELIGIBLE);
        for (Mir.Block b : fn.blocks) {
            for (Mir.Instr instr : b.instructions) {
                Mir.EffectMask em = instr.effects();
                if (!em.contains(Mir.Effect.PURE)) summary.remove(Mir.Effect.PURE);
                if (!em.contains(Mir.Effect.GPU_ELIGIBLE)) summary.remove(Mir.Effect.GPU_ELIGIBLE);
                if (!em.contains(Mir.Effect.LLVM_ELIGIBLE)) summary.remove(Mir.Effect.LLVM_ELIGIBLE);
                for (Mir.Effect e : em.asSet()) {
                    if (e != Mir.Effect.PURE && e != Mir.Effect.GPU_ELIGIBLE && e != Mir.Effect.LLVM_ELIGIBLE) {
                        summary.add(e);
                    }
                }
            }
        }
        if ("jvm".equals(executionProfile)) {
            summary.remove(Mir.Effect.LLVM_ELIGIBLE);
            summary.remove(Mir.Effect.GPU_ELIGIBLE);
        }
        fn.summaryEffects = new Mir.EffectMask(summary);

        Set<Integer> used = new HashSet<>();
        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                for (Mir.Value v : phi.incomingByBlock().values()) {
                    if (v != null) used.add(v.id());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                for (Mir.Value op : IrVerifier.operandsOf(instr)) {
                    if (op != null) used.add(op.id());
                }
            }
            if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null) used.add(bt.condition().id());
            if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null) used.add(st.selector().id());
            if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null) used.add(rt.value().id());
            if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null) used.add(tt.exception().id());
        }
        for (Mir.Block b : fn.blocks) {
            b.instructions.removeIf(instr ->
                instr.result() != null
                    && !used.contains(instr.result().id())
                    && instr.effects().contains(Mir.Effect.PURE)
            );
        }
    }

    private static boolean isBoxedNullablePrimitive(IrType t) {
        if (t == null || !t.nullable() || t.semanticType() == null) return false;
        SemanticAnalyzer.Type st = t.semanticType();
        return st == SemanticAnalyzer.Type.NBYTE
            || st == SemanticAnalyzer.Type.NSHORT
            || st == SemanticAnalyzer.Type.NCHAR
            || st == SemanticAnalyzer.Type.NINT
            || st == SemanticAnalyzer.Type.NLONG
            || st == SemanticAnalyzer.Type.NFLOAT
            || st == SemanticAnalyzer.Type.NDOUBLE
            || st == SemanticAnalyzer.Type.NBOOL;
    }

    private static IrType unboxedPrimitiveType(IrType boxed) {
        SemanticAnalyzer.Type st = boxed.semanticType();
        if (st == null) return null;
        return switch (st) {
            case NBYTE -> IrType.BYTE;
            case NSHORT -> IrType.SHORT;
            case NCHAR -> IrType.CHAR;
            case NINT -> IrType.INT;
            case NLONG -> IrType.LONG;
            case NFLOAT -> IrType.FLOAT;
            case NDOUBLE -> IrType.DOUBLE;
            case NBOOL -> IrType.BOOL;
            default -> null;
        };
    }

    private static Object defaultZeroFor(IrType prim) {
        return switch (prim.kind()) {
            case BOOL -> Boolean.FALSE;
            case BYTE, SHORT, CHAR, INT -> 0;
            case LONG -> 0L;
            case FLOAT -> 0.0f;
            case DOUBLE -> 0.0d;
            default -> 0;
        };
    }

    private static Set<Integer> collectNullConstants(Mir.Function fn) {
        Set<Integer> nulls = new HashSet<>();
        for (Mir.Block b : fn.blocks) {
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.ConstInstr ci && ci.literal() == null && ci.result() != null) {
                    nulls.add(ci.result().id());
                }
            }
        }
        return nulls;
    }

    private static boolean isNullComparisonWith(Mir.BinaryInstr bi, int valId, Set<Integer> nullIds) {
        String op = bi.operator();
        if (!"==".equals(op) && !"!=".equals(op) && !"===".equals(op) && !"!==".equals(op)) {
            return false;
        }
        return (bi.left().id() == valId && nullIds.contains(bi.right().id()))
            || (bi.right().id() == valId && nullIds.contains(bi.left().id()));
    }

    /**
     * Перенос ScalarNullablePlan в MIR SSA:
     * если nullable-примитив инициализируется и обновляется только ненулевыми примитивами
     * и нигде не утекает как ссылка, представление заменяется на непримитивный SSA-регистр.
     */
    private static void scalarizeNonNullPrimitives(Mir.Function fn) {
        Set<Integer> nullIds = collectNullConstants(fn);
        Map<Integer, Mir.Value> candidates = new LinkedHashMap<>();
        Map<Integer, Mir.Instr> defInstr = new HashMap<>();
        Map<Integer, Mir.Phi> defPhi = new HashMap<>();

        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                defPhi.put(phi.result().id(), phi);
                if (isBoxedNullablePrimitive(phi.result().type())) {
                    candidates.put(phi.result().id(), phi.result());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                if (instr.result() != null) {
                    defInstr.put(instr.result().id(), instr);
                    if (isBoxedNullablePrimitive(instr.result().type())) {
                        candidates.put(instr.result().id(), instr.result());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;

        boolean changed;
        do {
            changed = false;
            List<Integer> ids = new ArrayList<>(candidates.keySet());
            for (int id : ids) {
                Mir.Value v = candidates.get(id);
                if (v == null) continue;
                IrType base = unboxedPrimitiveType(v.type());
                if (base == null) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }
                boolean defOk = false;
                Mir.Instr di = defInstr.get(id);
                Mir.Phi dp = defPhi.get(id);
                if (di instanceof Mir.ConvertInstr cv && !cv.numericCast() && cv.source().type().equals(base)) {
                    defOk = true;
                } else if (di instanceof Mir.CopyInstr cp && candidates.containsKey(cp.source().id())
                        && candidates.get(cp.source().id()).type().equals(v.type())) {
                    defOk = true;
                } else if (dp != null && !dp.incomingByBlock().isEmpty()) {
                    defOk = true;
                    for (Mir.Value inVal : dp.incomingByBlock().values()) {
                        if (inVal == null || !candidates.containsKey(inVal.id())
                                || !candidates.get(inVal.id()).type().equals(v.type())) {
                            defOk = false;
                            break;
                        }
                    }
                }
                if (!defOk) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }

                boolean usesOk = true;
                for (Mir.Block b : fn.blocks) {
                    for (Mir.Phi phi : b.phis) {
                        for (Mir.Value inVal : phi.incomingByBlock().values()) {
                            if (inVal != null && inVal.id() == id && !candidates.containsKey(phi.result().id())) {
                                usesOk = false;
                                break;
                            }
                        }
                        if (!usesOk) break;
                    }
                    if (!usesOk) break;
                    for (Mir.Instr instr : b.instructions) {
                        if (instr instanceof Mir.DebugBindInstr) continue;
                        List<Mir.Value> ops = IrVerifier.operandsOf(instr);
                        boolean usesThis = false;
                        for (Mir.Value op : ops) {
                            if (op != null && op.id() == id) { usesThis = true; break; }
                        }
                        if (!usesThis) continue;
                        if (instr instanceof Mir.ConvertInstr cv && !cv.numericCast() && cv.targetType().equals(base)) {
                            continue;
                        }
                        if (instr instanceof Mir.CheckNotNullInstr cnn && cnn.result().type().equals(base)) {
                            continue;
                        }
                        if (instr instanceof Mir.CopyInstr cp && cp.result() != null && candidates.containsKey(cp.result().id())) {
                            continue;
                        }
                        if (instr instanceof Mir.BinaryInstr bi && isNullComparisonWith(bi, id, nullIds)) {
                            continue;
                        }
                        usesOk = false;
                        break;
                    }
                    if (!usesOk) break;
                    if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null && bt.condition().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null && st.selector().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null && rt.value().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null && tt.exception().id() == id) usesOk = false;
                    if (!usesOk) break;
                }
                if (!usesOk) {
                    candidates.remove(id);
                    changed = true;
                }
            }
        } while (changed);

        if (candidates.isEmpty()) return;

        Map<Integer, Mir.Value> unboxedValues = new HashMap<>();
        for (Map.Entry<Integer, Mir.Value> entry : candidates.entrySet()) {
            Mir.Value orig = entry.getValue();
            IrType base = unboxedPrimitiveType(orig.type());
            unboxedValues.put(entry.getKey(), new Mir.Value(orig.id(), base, orig.debugName()));
        }

        for (Mir.Block b : fn.blocks) {
            for (int i = 0; i < b.phis.size(); i++) {
                Mir.Phi phi = b.phis.get(i);
                Mir.Value newRes = unboxedValues.get(phi.result().id());
                if (newRes != null) {
                    Map<Integer, Mir.Value> newInc = new LinkedHashMap<>();
                    for (Map.Entry<Integer, Mir.Value> e : phi.incomingByBlock().entrySet()) {
                        Mir.Value iv = e.getValue();
                        newInc.put(e.getKey(), iv != null && unboxedValues.containsKey(iv.id()) ? unboxedValues.get(iv.id()) : iv);
                    }
                    b.phis.set(i, new Mir.Phi(newRes, phi.variableName(), newInc));
                }
            }
            for (int i = 0; i < b.instructions.size(); i++) {
                Mir.Instr instr = b.instructions.get(i);
                if (instr instanceof Mir.DebugBindInstr db && db.value()!=null && unboxedValues.containsKey(db.value().id())) {
                    b.instructions.set(i, new Mir.DebugBindInstr(db.line(), db.local(), null));
                } else if (instr instanceof Mir.ConvertInstr cv && cv.result() != null && unboxedValues.containsKey(cv.result().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cv.line(), unboxedValues.get(cv.result().id()), cv.source()));
                } else if (instr instanceof Mir.CopyInstr cp && cp.result() != null && unboxedValues.containsKey(cp.result().id())) {
                    Mir.Value src = unboxedValues.getOrDefault(cp.source().id(), cp.source());
                    b.instructions.set(i, new Mir.CopyInstr(cp.line(), unboxedValues.get(cp.result().id()), src));
                } else if (instr instanceof Mir.ConvertInstr cv && unboxedValues.containsKey(cv.source().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cv.line(), cv.result(), unboxedValues.get(cv.source().id())));
                } else if (instr instanceof Mir.CheckNotNullInstr cnn && unboxedValues.containsKey(cnn.source().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cnn.line(), cnn.result(), unboxedValues.get(cnn.source().id())));
                } else if (instr instanceof Mir.BinaryInstr bi) {
                    int lid = bi.left().id();
                    int rid = bi.right().id();
                    if ((unboxedValues.containsKey(lid) && nullIds.contains(rid))
                            || (unboxedValues.containsKey(rid) && nullIds.contains(lid))) {
                        boolean isNotEqual = "!=".equals(bi.operator()) || "!==".equals(bi.operator());
                        b.instructions.set(i, new Mir.ConstInstr(bi.line(), bi.result(), isNotEqual));
                    }
                }
            }
        }
    }

    /**
     * Перенос NullablePairPlan в MIR SSA:
     * локальные nullable-примитивы, чередующие примитивные значения и `пусто` и читаемые
     * только через сравнения с `пусто` и оператор `??` с примитивным результатом,
     * расщепляются на пару SSA-значений (value: T, present: bool) без аллокации обёрток.
     */
    private static void scalarizeNullablePairs(Mir.Function fn, int[] nextValId) {
        if (fn.dominatorTree == null) return;
        Set<Integer> nullIds = collectNullConstants(fn);
        Map<Integer, Mir.Value> candidates = new LinkedHashMap<>();
        Map<Integer, Mir.Instr> defInstr = new HashMap<>();
        Map<Integer, Mir.Phi> defPhi = new HashMap<>();
        Map<Integer, Integer> defBlockId = new HashMap<>();

        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                defPhi.put(phi.result().id(), phi);
                defBlockId.put(phi.result().id(), b.id);
                if (isBoxedNullablePrimitive(phi.result().type())) {
                    candidates.put(phi.result().id(), phi.result());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                if (instr.result() != null) {
                    defInstr.put(instr.result().id(), instr);
                    defBlockId.put(instr.result().id(), b.id);
                    if (isBoxedNullablePrimitive(instr.result().type())) {
                        candidates.put(instr.result().id(), instr.result());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;

        // Collect blocks dominated by a proven non-null check on each value ID:
        // valueId -> set of blockIds where valueId is guaranteed non-null
        Map<Integer, Set<Integer>> nonNullGuardedBlocks = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null) {
                Mir.Instr condDef = defInstr.get(bt.condition().id());
                if (condDef instanceof Mir.BinaryInstr bi) {
                    int checkedId = -1;
                    if (candidates.containsKey(bi.left().id()) && nullIds.contains(bi.right().id())) {
                        checkedId = bi.left().id();
                    } else if (candidates.containsKey(bi.right().id()) && nullIds.contains(bi.left().id())) {
                        checkedId = bi.right().id();
                    }
                    if (checkedId >= 0) {
                        int nonNullTarget = -1;
                        if ("!=".equals(bi.operator()) || "!==".equals(bi.operator())) {
                            nonNullTarget = bt.trueBlockId();
                        } else if ("==".equals(bi.operator()) || "===".equals(bi.operator())) {
                            nonNullTarget = bt.falseBlockId();
                        }
                        if (nonNullTarget >= 0 && fn.blocks.get(nonNullTarget).predecessors.size() == 1) {
                            Set<Integer> guarded = nonNullGuardedBlocks.computeIfAbsent(checkedId, k -> new HashSet<>());
                            for (Mir.Block targetBlk : fn.blocks) {
                                if (fn.dominatorTree.dominates(nonNullTarget, targetBlk.id)) {
                                    guarded.add(targetBlk.id);
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean changed;
        do {
            changed = false;
            List<Integer> ids = new ArrayList<>(candidates.keySet());
            for (int id : ids) {
                Mir.Value v = candidates.get(id);
                if (v == null) continue;
                IrType base = unboxedPrimitiveType(v.type());
                if (base == null) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }
                boolean defOk = false;
                Mir.Instr di = defInstr.get(id);
                Mir.Phi dp = defPhi.get(id);
                if (di instanceof Mir.ConstInstr ci && ci.literal() == null) {
                    defOk = true;
                } else if (di instanceof Mir.ConvertInstr cv && !cv.numericCast() && (cv.source().type().equals(base) || nullIds.contains(cv.source().id()))) {
                    defOk = true;
                } else if (di instanceof Mir.CopyInstr cp && candidates.containsKey(cp.source().id())
                        && candidates.get(cp.source().id()).type().equals(v.type())) {
                    defOk = true;
                } else if (dp != null && !dp.incomingByBlock().isEmpty()) {
                    defOk = true;
                    for (Mir.Value inVal : dp.incomingByBlock().values()) {
                        if (inVal == null || !candidates.containsKey(inVal.id())
                                || !candidates.get(inVal.id()).type().equals(v.type())) {
                            defOk = false;
                            break;
                        }
                    }
                }
                if (!defOk) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }

                Set<Integer> guardedBlocks = nonNullGuardedBlocks.getOrDefault(id, Set.of());
                boolean usesOk = true;
                for (Mir.Block b : fn.blocks) {
                    for (Mir.Phi phi : b.phis) {
                        for (Mir.Value inVal : phi.incomingByBlock().values()) {
                            if (inVal != null && inVal.id() == id && !candidates.containsKey(phi.result().id())) {
                                usesOk = false;
                                break;
                            }
                        }
                        if (!usesOk) break;
                    }
                    if (!usesOk) break;
                    for (Mir.Instr instr : b.instructions) {
                        if (instr instanceof Mir.DebugBindInstr) continue;
                        List<Mir.Value> ops = IrVerifier.operandsOf(instr);
                        boolean usesThis = false;
                        for (Mir.Value op : ops) {
                            if (op != null && op.id() == id) { usesThis = true; break; }
                        }
                        if (!usesThis) continue;
                        if (instr instanceof Mir.CopyInstr cp && cp.result() != null && candidates.containsKey(cp.result().id())) {
                            continue;
                        }
                        if (instr instanceof Mir.BinaryInstr bi && isNullComparisonWith(bi, id, nullIds)) {
                            continue;
                        }
                        if (instr instanceof Mir.ConvertInstr cv && !cv.numericCast()
                                && cv.targetType().equals(base) && guardedBlocks.contains(b.id)) {
                            continue;
                        }
                        usesOk = false;
                        break;
                    }
                    if (!usesOk) break;
                    if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null && bt.condition().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null && st.selector().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null && rt.value().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null && tt.exception().id() == id) usesOk = false;
                    if (!usesOk) break;
                }
                if (!usesOk) {
                    candidates.remove(id);
                    changed = true;
                }
            }
        } while (changed);

        if (candidates.isEmpty()) return;

        Map<Integer, Mir.Value> valSlots = new HashMap<>();
        Map<Integer, Mir.Value> presentSlots = new HashMap<>();
        for (Map.Entry<Integer, Mir.Value> entry : candidates.entrySet()) {
            Mir.Value orig = entry.getValue();
            IrType base = unboxedPrimitiveType(orig.type());
            String baseName = orig.debugName() != null ? orig.debugName() : "$pair";
            valSlots.put(entry.getKey(), new Mir.Value(nextValId[0]++, base, baseName + "$val"));
            presentSlots.put(entry.getKey(), new Mir.Value(nextValId[0]++, IrType.BOOL, baseName + "$present"));
        }

        for (Mir.Block b : fn.blocks) {
            List<Mir.Phi> updatedPhis = new ArrayList<>();
            for (Mir.Phi phi : b.phis) {
                int pid = phi.result().id();
                if (candidates.containsKey(pid)) {
                    Map<Integer, Mir.Value> valIncoming = new LinkedHashMap<>();
                    Map<Integer, Mir.Value> presIncoming = new LinkedHashMap<>();
                    for (Map.Entry<Integer, Mir.Value> e : phi.incomingByBlock().entrySet()) {
                        int predId = e.getKey();
                        int inId = e.getValue().id();
                        valIncoming.put(predId, valSlots.get(inId));
                        presIncoming.put(predId, presentSlots.get(inId));
                    }
                    updatedPhis.add(new Mir.Phi(valSlots.get(pid), phi.variableName() + "$val", valIncoming));
                    updatedPhis.add(new Mir.Phi(presentSlots.get(pid), phi.variableName() + "$present", presIncoming));
                } else {
                    updatedPhis.add(phi);
                }
            }
            b.phis.clear();
            b.phis.addAll(updatedPhis);

            List<Mir.Instr> updatedInstrs = new ArrayList<>(b.instructions.size() + 4);
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.DebugBindInstr db && db.value()!=null && candidates.containsKey(db.value().id())) {
                    updatedInstrs.add(new Mir.DebugBindInstr(db.line(), db.local(), null));
                    continue;
                }
                int rid = instr.result() != null ? instr.result().id() : -1;
                if (rid >= 0 && candidates.containsKey(rid)) {
                    Mir.Value vSlot = valSlots.get(rid);
                    Mir.Value pSlot = presentSlots.get(rid);
                    if (instr instanceof Mir.ConstInstr ci && ci.literal() == null) {
                        updatedInstrs.add(new Mir.ConstInstr(ci.line(), vSlot, defaultZeroFor(vSlot.type())));
                        updatedInstrs.add(new Mir.ConstInstr(ci.line(), pSlot, Boolean.FALSE));
                    } else if (instr instanceof Mir.ConvertInstr cv) {
                        if (nullIds.contains(cv.source().id())) {
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), vSlot, defaultZeroFor(vSlot.type())));
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), pSlot, Boolean.FALSE));
                        } else {
                            updatedInstrs.add(new Mir.CopyInstr(cv.line(), vSlot, cv.source()));
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), pSlot, Boolean.TRUE));
                        }
                    } else if (instr instanceof Mir.CopyInstr cp) {
                        int sid = cp.source().id();
                        updatedInstrs.add(new Mir.CopyInstr(cp.line(), vSlot, valSlots.get(sid)));
                        updatedInstrs.add(new Mir.CopyInstr(cp.line(), pSlot, presentSlots.get(sid)));
                    }
                    continue;
                }
                if (instr instanceof Mir.ConvertInstr cv && candidates.containsKey(cv.source().id())) {
                    updatedInstrs.add(new Mir.CopyInstr(cv.line(), cv.result(), valSlots.get(cv.source().id())));
                    continue;
                }
                if (instr instanceof Mir.BinaryInstr bi) {
                    int checkedId = -1;
                    if (candidates.containsKey(bi.left().id()) && nullIds.contains(bi.right().id())) {
                        checkedId = bi.left().id();
                    } else if (candidates.containsKey(bi.right().id()) && nullIds.contains(bi.left().id())) {
                        checkedId = bi.right().id();
                    }
                    if (checkedId >= 0) {
                        Mir.Value pSlot = presentSlots.get(checkedId);
                        if ("!=".equals(bi.operator()) || "!==".equals(bi.operator())) {
                            updatedInstrs.add(new Mir.CopyInstr(bi.line(), bi.result(), pSlot));
                        } else {
                            updatedInstrs.add(new Mir.UnaryInstr(bi.line(), bi.result(), "!", pSlot));
                        }
                        continue;
                    }
                }
                updatedInstrs.add(instr);
            }
            b.instructions.clear();
            b.instructions.addAll(updatedInstrs);
        }
    }

    private static Object normalizeConstant(Object raw, IrType type) {
        if (raw instanceof BigInteger bi) {
            if (type.kind() == IrType.Kind.LONG) return Long.valueOf(bi.longValue());
            return Integer.valueOf(bi.intValue());
        }
        return raw;
    }

    private static Object evalBinary(String op, Object a, Object b, IrType resultType) {
        if (a instanceof Integer x && b instanceof Integer y) {
            return switch (op) {
                case "+" -> x + y;
                case "-" -> x - y;
                case "*" -> x * y;
                case "//" -> y == 0 ? null : Math.floorDiv(x, y);
                case "%" -> y == 0 ? null : Math.floorMod(x, y);
                case "==" -> x.equals(y);
                case "!=" -> !x.equals(y);
                case "<" -> x < y;
                case "<=" -> x <= y;
                case ">" -> x > y;
                case ">=" -> x >= y;
                default -> null;
            };
        }
        if (a instanceof Long x && b instanceof Long y) {
            return switch (op) {
                case "+" -> x + y;
                case "-" -> x - y;
                case "*" -> x * y;
                case "//" -> y == 0L ? null : Math.floorDiv(x, y);
                case "%" -> y == 0L ? null : Math.floorMod(x, y);
                case "==" -> x.equals(y);
                case "!=" -> !x.equals(y);
                case "<" -> x < y;
                case "<=" -> x <= y;
                case ">" -> x > y;
                case ">=" -> x >= y;
                default -> null;
            };
        }
        if (a instanceof Boolean x && b instanceof Boolean y) {
            return switch (op) {
                case "&&", "и" -> x && y;
                case "||", "или" -> x || y;
                case "==" -> x == y;
                case "!=" -> x != y;
                default -> null;
            };
        }
        return null;
    }
}
