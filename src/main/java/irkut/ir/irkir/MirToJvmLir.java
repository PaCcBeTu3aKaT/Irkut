package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Понижение MIR в JVM-LIR с разрушением phi-узлов (параллельные копирования на рёбрах,
 * включая переходы BranchTerm и SwitchTerm) и линейным распределением слотов JVM.
 */
public final class MirToJvmLir {
    private final LinearScanSlotAllocator allocator;
    public MirToJvmLir() { this(true); }
    public MirToJvmLir(boolean coalesceCopies) { allocator=new LinearScanSlotAllocator(coalesceCopies); }

    public JvmLir.Module lower(Mir.Module mir) {
        List<JvmLir.Function> functions = new ArrayList<>();
        for (Mir.Function fn : mir.functions()) {
            functions.add(lowerFunction(fn));
        }
        return new JvmLir.Module(mir.moduleName(), mir.sourceFile(), List.copyOf(functions));
    }

    public JvmLir.Function lowerFunction(Mir.Function fn) {
        LinearScanSlotAllocator.AllocationResult alloc = allocator.allocate(fn);
        Map<Integer, Integer> slots = alloc.valueToSlot();
        int maxLocals = alloc.maxLocals();

        Map<Integer, Map<Integer, List<PhiMove>>> edgeMoves = new LinkedHashMap<>();
        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                int dstSlot = slots.getOrDefault(phi.result().id(), 0);
                for (Map.Entry<Integer, Mir.Value> in : phi.incomingByBlock().entrySet()) {
                    int predId = in.getKey();
                    Mir.Value srcVal = in.getValue();
                    if (srcVal == null) continue;
                    int srcSlot = slots.getOrDefault(srcVal.id(), 0);
                    if (dstSlot != srcSlot) {
                        edgeMoves
                            .computeIfAbsent(predId, k -> new LinkedHashMap<>())
                            .computeIfAbsent(b.id, k -> new ArrayList<>())
                            .add(new PhiMove(dstSlot, srcSlot, phi.result().type()));
                    }
                }
            }
        }

        int scratchWidth = edgeMoves.values().stream().flatMap(m -> m.values().stream())
            .mapToInt(moves -> scheduleParallelMoves(moves, maxLocals).scratchWidth()).max().orElse(0);
        DebugLocations debug = new DebugLocations(fn, maxLocals + scratchWidth);
        List<JvmLir.LocalVarScope> localScopes = new ArrayList<>();
        List<JvmLir.LirInstr> out = new ArrayList<>();
        int lastLine = -1;

        for (Mir.Block b : fn.blocks) {
            if (fn.dominatorTree != null && !fn.dominatorTree.isReachable(b.id)) {
                continue;
            }
            String bbLabel = blockLabel(fn, b.id);
            out.add(new JvmLir.LabelMark(Math.max(1, lastLine), bbLabel));
            debug.start(b, bbLabel, out, localScopes);
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.DebugBindInstr bind) {
                    debug.bind(bind, slots, out, localScopes);
                    continue;
                }
                if (instr instanceof Mir.DebugScopeInstr scope) {
                    debug.scope(scope, out, localScopes);
                    continue;
                }
                if (instr.line() > 0 && instr.line() != lastLine) {
                    out.add(new JvmLir.LineMark(instr.line()));
                    lastLine = instr.line();
                }
                lowerInstr(instr, slots, out);
            }

            if (!(b.terminator instanceof Mir.ThrowTerm))
                out.add(new JvmLir.LabelMark(Math.max(1, lastLine), blockEndLabel(fn, b.id)));

            Mir.Terminator term = b.terminator;
            if (term != null) {
                if (term.line() > 0 && term.line() != lastLine) {
                    out.add(new JvmLir.LineMark(term.line()));
                    lastLine = term.line();
                }
                Map<Integer, List<PhiMove>> outMoves = edgeMoves.getOrDefault(b.id, Map.of());
                if (term instanceof Mir.JumpTerm jt) {
                    emitParallelMoves(outMoves.get(jt.targetBlockId()), term.line(), out, maxLocals);
                    out.add(new JvmLir.GotoOp(term.line(), blockLabel(fn, jt.targetBlockId())));
                } else if (term instanceof Mir.BranchTerm bt) {
                    int condSlot = slots.getOrDefault(bt.condition().id(), 0);
                    List<PhiMove> trueMoves = outMoves.get(bt.trueBlockId());
                    List<PhiMove> falseMoves = outMoves.get(bt.falseBlockId());
                    String trueLbl = blockLabel(fn, bt.trueBlockId());
                    String falseLbl = blockLabel(fn, bt.falseBlockId());
                    String trueTrampoline = (trueMoves != null && !trueMoves.isEmpty()) ? "edge_" + b.id + "_to_" + bt.trueBlockId() : trueLbl;
                    String falseTrampoline = (falseMoves != null && !falseMoves.isEmpty()) ? "edge_" + b.id + "_to_" + bt.falseBlockId() : falseLbl;
                    out.add(new JvmLir.BranchOp(term.line(), condSlot, trueTrampoline, falseTrampoline));
                    if (!trueTrampoline.equals(trueLbl)) {
                        out.add(new JvmLir.LabelMark(term.line(), trueTrampoline));
                        emitParallelMoves(trueMoves, term.line(), out, maxLocals);
                        out.add(new JvmLir.GotoOp(term.line(), trueLbl));
                    }
                    if (!falseTrampoline.equals(falseLbl)) {
                        out.add(new JvmLir.LabelMark(term.line(), falseTrampoline));
                        emitParallelMoves(falseMoves, term.line(), out, maxLocals);
                        out.add(new JvmLir.GotoOp(term.line(), falseLbl));
                    }
                } else if (term instanceof Mir.SwitchTerm st) {
                    int selSlot = slots.getOrDefault(st.selector().id(), 0);
                    Map<Integer, String> caseMap = new LinkedHashMap<>();
                    Map<Integer, String> trampolines = new LinkedHashMap<>();
                    for (Mir.SwitchCase sc : st.cases()) {
                        int targetId = sc.targetBlockId();
                        List<PhiMove> moves = outMoves.get(targetId);
                        if (moves != null && !moves.isEmpty()) {
                            String tramp = trampolines.computeIfAbsent(targetId, tid -> "sw_edge_" + b.id + "_to_" + tid);
                            caseMap.put(sc.key(), tramp);
                        } else {
                            caseMap.put(sc.key(), blockLabel(fn, targetId));
                        }
                    }
                    int defId = st.defaultBlockId();
                    List<PhiMove> defMoves = outMoves.get(defId);
                    String defTargetLabel;
                    if (defMoves != null && !defMoves.isEmpty()) {
                        defTargetLabel = trampolines.computeIfAbsent(defId, tid -> "sw_edge_" + b.id + "_to_" + tid);
                    } else {
                        defTargetLabel = blockLabel(fn, defId);
                    }
                    out.add(new JvmLir.SwitchOp(term.line(), selSlot, defTargetLabel, caseMap, st.tableSwitch()));
                    for (Map.Entry<Integer, String> tr : trampolines.entrySet()) {
                        int tid = tr.getKey();
                        out.add(new JvmLir.LabelMark(term.line(), tr.getValue()));
                        emitParallelMoves(outMoves.get(tid), term.line(), out, maxLocals);
                        out.add(new JvmLir.GotoOp(term.line(), blockLabel(fn, tid)));
                    }
                } else if (term instanceof Mir.ReturnTerm rt) {
                    int vSlot = rt.value() != null ? slots.getOrDefault(rt.value().id(), -1) : -1;
                    out.add(new JvmLir.ReturnOp(term.line(), vSlot, fn.returnType));
                } else if (term instanceof Mir.ThrowTerm tt) {
                    int eSlot = slots.getOrDefault(tt.exception().id(), 0);
                    out.add(new JvmLir.ThrowOp(term.line(), eSlot));
                    out.add(new JvmLir.LabelMark(term.line(), blockEndLabel(fn, b.id)));
                } else if (term instanceof Mir.UnreachableTerm ut) {
                    out.add(new JvmLir.ReturnOp(ut.line(), -1, fn.returnType));
                }
            }
            debug.finish(out, localScopes);
        }

        List<JvmLir.ExceptionRegion> excRegions = new ArrayList<>();
        int landingPadIndex = 0;
        for (Mir.ExceptionEdge ee : fn.exceptionEdges) {
            if (fn.dominatorTree != null && (!fn.dominatorTree.isReachable(ee.startBlockId()) || !fn.dominatorTree.isReachable(ee.handlerBlockId()))) {
                continue;
            }
            int catchSlot = 0;
            Mir.Block handlerBlk = fn.blocks.get(ee.handlerBlockId());
            if (!handlerBlk.instructions.isEmpty() && handlerBlk.instructions.getFirst() instanceof Mir.CatchEntryInstr cei && cei.result() != null) {
                catchSlot = slots.getOrDefault(cei.result().id(), 0);
            }
            List<PhiMove> moves = edgeMoves.getOrDefault(ee.startBlockId(), Map.of()).get(ee.handlerBlockId());
            String handler = blockLabel(fn, ee.handlerBlockId());
            if (moves != null && !moves.isEmpty()) {
                String pad = "exception_edge_" + landingPadIndex++;
                int line = Math.max(1, lastLine);
                out.add(new JvmLir.LabelMark(line, pad));
                emitParallelMoves(moves, line, out, maxLocals);
                out.add(new JvmLir.GotoOp(line, handler));
                handler = pad;
            }
            excRegions.add(new JvmLir.ExceptionRegion(
                blockLabel(fn, ee.startBlockId()),
                blockEndLabel(fn, ee.endBlockId()),
                handler,
                ee.catchJvmInternal(),
                catchSlot
            ));
        }

        String desc = (fn.hirSource != null && fn.hirSource.symbol() != null)
            ? fn.hirSource.symbol().descriptor()
            : buildDescriptor(fn);

        return new JvmLir.Function(
            fn.name,
            fn.ownerClass,
            fn.isStatic,
            fn.isConstructor,
            desc,
            fn.returnType,
            debug.maxLocals,
            slots,
            alloc.intervals(),
            List.copyOf(out),
            List.copyOf(excRegions),
            List.copyOf(localScopes),
            List.of(),
            fn.hirSource == null ? null : fn.hirSource.symbol()
        );
    }


    private String buildDescriptor(Mir.Function fn) {
        StringBuilder sb = new StringBuilder("(");
        int start = (!fn.isStatic && fn.ownerClass != null) ? 1 : 0;
        for (int i = start; i < fn.parameters.size(); i++) {
            sb.append(fn.parameters.get(i).type().descriptor());
        }
        return sb.append(')').append(fn.returnType.descriptor()).toString();
    }

    private record PhiMove(int dstSlot, int srcSlot, IrType type) {}

    private record MovePlan(List<PhiMove> moves, int scratchWidth) {}

    private void emitParallelMoves(List<PhiMove> moves, int line, List<JvmLir.LirInstr> out, int scratchSlot) {
        for (var move : scheduleParallelMoves(moves,scratchSlot).moves())
            out.add(new JvmLir.MoveSlot(line,move.dstSlot(),move.srcSlot(),move.type()));
    }

    private static MovePlan scheduleParallelMoves(List<PhiMove> moves, int scratchSlot) {
        if (moves == null || moves.isEmpty()) return new MovePlan(List.of(),0);
        List<PhiMove> remaining = new ArrayList<>(moves);
        List<PhiMove> scheduled = new ArrayList<>();
        int nextScratch = scratchSlot;
        while (!remaining.isEmpty()) {
            boolean progress = false;
            for (int i = 0; i < remaining.size(); i++) {
                PhiMove candidate = remaining.get(i);
                boolean dstIsSrc = false;
                for (int j = 0; j < remaining.size(); j++) {
                    if (i != j && rangesOverlap(candidate.dstSlot, candidate.type.slots(),
                            remaining.get(j).srcSlot, remaining.get(j).type.slots())) {
                        dstIsSrc = true;
                        break;
                    }
                }
                if (!dstIsSrc) {
                    scheduled.add(candidate);
                    remaining.remove(i);
                    progress = true;
                    break;
                }
            }
            if (!progress) {
                PhiMove cycle = remaining.removeFirst();
                scheduled.add(new PhiMove(nextScratch,cycle.srcSlot,cycle.type));
                remaining.add(new PhiMove(cycle.dstSlot, nextScratch, cycle.type));
                nextScratch += cycle.type.slots();
            }
        }
        return new MovePlan(List.copyOf(scheduled),nextScratch-scratchSlot);
    }

    private static boolean rangesOverlap(int a, int aw, int b, int bw) {
        return a < b + bw && b < a + aw;
    }

    private String blockLabel(Mir.Function fn, int id) {
        return "bb" + id + "_" + fn.blocks.get(id).label;
    }

    private String blockEndLabel(Mir.Function fn, int id) {
        return "bb" + id + "_end_" + fn.blocks.get(id).label;
    }

    private void lowerInstr(Mir.Instr instr, Map<Integer, Integer> slots, List<JvmLir.LirInstr> out) {
        int line = instr.line();
        if (instr instanceof Mir.ConstInstr ci) {
            out.add(new JvmLir.LoadConst(line, slots.get(ci.result().id()), ci.result().type(), ci.literal()));
        } else if (instr instanceof Mir.CopyInstr cp) {
            int dst = slots.get(cp.result().id());
            int src = slots.get(cp.source().id());
            if (dst != src) out.add(new JvmLir.MoveSlot(line, dst, src, cp.result().type()));
        } else if (instr instanceof Mir.CatchEntryInstr ce) {
            out.add(new JvmLir.CatchStoreOp(line, slots.get(ce.result().id()), ce.catchJvmInternal()));
        } else if (instr instanceof Mir.UnaryInstr ui) {
            out.add(new JvmLir.UnaryOp(line, slots.get(ui.result().id()), ui.operator(), slots.get(ui.operand().id()), ui.result().type()));
        } else if (instr instanceof Mir.BinaryInstr bi) {
            out.add(new JvmLir.BinaryOp(line, slots.get(bi.result().id()), bi.operator(),
                slots.get(bi.left().id()), slots.get(bi.right().id()),
                bi.result().type(), bi.left().type(), bi.right().type()));
        } else if (instr instanceof Mir.FieldLoadInstr fl) {
            int recv = fl.receiver() != null ? slots.get(fl.receiver().id()) : -1;
            out.add(new JvmLir.GetField(line, slots.get(fl.result().id()), recv, fl.owner(), fl.fieldName(),
                fl.result().type(), fl.isStatic(), fl.fieldSymbol(), fl.javaField()));
        } else if (instr instanceof Mir.FieldStoreInstr fs) {
            int recv = fs.receiver() != null ? slots.get(fs.receiver().id()) : -1;
            out.add(new JvmLir.PutField(line, recv, fs.owner(), fs.fieldName(),
                slots.get(fs.value().id()), fs.value().type(), fs.isStatic(), fs.fieldSymbol(), fs.javaField()));
        } else if (instr instanceof Mir.ArrayLoadInstr al) {
            out.add(new JvmLir.ArrayGet(line, slots.get(al.result().id()), slots.get(al.array().id()),
                al.array().type().className(), slots.get(al.index().id()), al.result().type(), al.javaComponent(), al.genericSignature()));
        } else if (instr instanceof Mir.ArrayStoreInstr as) {
            out.add(new JvmLir.ArrayPut(line, slots.get(as.array().id()), as.array().type().className(),
                slots.get(as.index().id()), slots.get(as.value().id()), as.value().type(), as.javaComponent(), as.genericSignature()));
        } else if (instr instanceof Mir.ForwardCtorInstr ci) {
            out.add(new JvmLir.ForwardCtorOp(line, slots.get(ci.receiver().id()), ci.owner(), ci.arguments().stream().map(a -> slots.get(a.id())).toList(),
                ci.arguments().stream().map(Mir.Value::type).toList(), ci.target(), ci.javaConstructor(), ci.useDefaults(), ci.enumPrefix()));
        } else if (instr instanceof Mir.RawStoreInstr rs) {
            out.add(new JvmLir.RawStoreOp(line, rs.receiver() == null ? -1 : slots.get(rs.receiver().id()), rs.owner(), rs.name(), rs.storageType(),
                slots.get(rs.value().id()), rs.value().type(), rs.isStatic()));
        } else if (instr instanceof Mir.EnumEntryInstr ee) {
            out.add(new JvmLir.EnumEntryOp(line, ee.owner(), ee.name(), ee.ordinal(), ee.arguments().stream().map(a -> slots.get(a.id())).toList(),
                ee.arguments().stream().map(Mir.Value::type).toList(), ee.target(), ee.plan()));
        } else if (instr instanceof Mir.EnumValuesInstr ev) {
            out.add(new JvmLir.EnumValuesOp(line, ev.owner(), ev.entries()));
        } else if (instr instanceof Mir.ConstructorInitInstr ci) {
            out.add(new JvmLir.ConstructorInitOp(line, slots.get(ci.receiver().id()), ci.owner(),
                ci.arguments().stream().map(a -> slots.get(a.id())).toList(), ci.arguments().stream().map(Mir.Value::type).toList(),
                ci.target(), ci.plan(), ci.javaConstructor(), ci.enumPrefix(), ci.enumSuper()));
        } else if (instr instanceof Mir.NativeCallInstr nc) {
            out.add(new JvmLir.NativeCallOp(line,nc.result()==null?-1:slots.get(nc.result().id()),nc.result()==null?IrType.VOID:nc.result().type(),nc.spec(),nc.arguments().stream().map(a->slots.get(a.id())).toList(),nc.arguments().stream().map(Mir.Value::type).toList()));
        } else if (instr instanceof Mir.CallInstr ci) {
            int dst = ci.result() != null ? slots.get(ci.result().id()) : -1;
            int recv = ci.receiver() != null ? slots.get(ci.receiver().id()) : -1;
            List<Integer> args = ci.arguments().stream().map(a -> slots.get(a.id())).toList();
            List<IrType> argTypes = ci.arguments().stream().map(Mir.Value::type).toList();
            out.add(new JvmLir.InvokeOp(line, dst, ci.result() != null ? ci.result().type() : IrType.VOID,
                ci.targetOwner(), ci.targetName(), recv, args, argTypes, ci.isVirtual(),
                ci.irkutTarget(), ci.invocationPlan(), ci.javaMethod(), ci.rawCall(), ci.rawMethodCall()));
        } else if (instr instanceof Mir.NewObjectInstr no) {
            List<Integer> args = no.arguments().stream().map(a -> slots.get(a.id())).toList();
            List<IrType> argTypes = no.arguments().stream().map(Mir.Value::type).toList();
            out.add(new JvmLir.NewObjOp(line, slots.get(no.result().id()), no.className(), args, argTypes, no.rawNewObj()));
        } else if (instr instanceof Mir.NewArrayInstr na) {
            out.add(new JvmLir.NewArrOp(line, slots.get(na.result().id()), na.elementType(), slots.get(na.length().id()), na.rawList(), na.rawNewArray()));
        } else if (instr instanceof Mir.CastInstr ca) {
            out.add(new JvmLir.CastOp(line, slots.get(ca.result().id()), slots.get(ca.source().id()),
                ca.source().type(), ca.result().type(), ca.targetType(), ca.jvmInternal(), ca.safe()));
        } else if (instr instanceof Mir.InstanceOfInstr io) {
            out.add(new JvmLir.InstanceOfOp(line, slots.get(io.result().id()), slots.get(io.source().id()),
                io.source().type(), io.targetType(), io.jvmInternal()));
        } else if (instr instanceof Mir.PrintInstr pr) {
            List<Integer> args = new ArrayList<>();
            List<IrType> argTypes = new ArrayList<>();
            if (pr.value() != null) { args.add(slots.get(pr.value().id())); argTypes.add(pr.value().type()); }
            if (pr.end() != null) { args.add(slots.get(pr.end().id())); argTypes.add(pr.end().type()); }
            out.add(new JvmLir.InvokeOp(line, -1, IrType.VOID, "java/io/PrintStream", "print", -1, args, argTypes, true, null, null, null, null, null));
        } else if (instr instanceof Mir.ConcatInstr cc) {
            List<Integer> pSlots = cc.parts().stream().map(p -> slots.get(p.id())).toList();
            List<IrType> pTypes = cc.parts().stream().map(Mir.Value::type).toList();
            out.add(new JvmLir.ConcatOp(line, slots.get(cc.result().id()), pSlots, pTypes, cc.strictString()));
        } else if (instr instanceof Mir.LambdaInstr li) {
            List<Integer> cSlots = li.captureValues().stream().map(c -> slots.get(c.id())).toList();
            out.add(new JvmLir.LambdaOp(line, slots.get(li.result().id()), li.lambdaSyntax(), cSlots));
        } else if (instr instanceof Mir.AnonymousClassInstr ac) {
            List<Integer> sSlots = ac.superArgs().stream().map(a -> slots.get(a.id())).toList();
            List<Integer> cSlots = ac.captureValues().stream().map(c -> slots.get(c.id())).toList();
            out.add(new JvmLir.AnonClassOp(line, slots.get(ac.result().id()), ac.anonSyntax(), sSlots, cSlots));
        } else if (instr instanceof Mir.ConvertInstr cv) {
            out.add(new JvmLir.ConvertOp(line, slots.get(cv.result().id()), slots.get(cv.source().id()),
                cv.source().type(), cv.targetType(), cv.numericCast()));
        } else if (instr instanceof Mir.CheckNotNullInstr cnn) {
            out.add(new JvmLir.CheckNotNullOp(line, slots.get(cnn.result().id()), slots.get(cnn.source().id()),
                cnn.source().type(), cnn.result().type()));
        }
    }
}
