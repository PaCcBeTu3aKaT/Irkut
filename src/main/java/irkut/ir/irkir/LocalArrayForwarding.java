package irkut.ir.irkir;

import java.util.HashMap;
import java.util.Map;

final class LocalArrayForwarding {
    private LocalArrayForwarding() {}
    private static final String OWNER = "иркут/коллекции/Массив";
    private record Index(Integer constant, int id) {}
    private static final class State {
        final IrType type;
        final Map<Index, Mir.Value> contents = new HashMap<>();
        State(IrType type) { this.type = type; }
    }
    private record Access(Mir.Value array, Mir.Value index, Mir.Value stored) {}

    private static Index index(Mir.Value value, Map<Integer,Integer> constants) {
        Integer c = constants.get(value.id());
        return new Index(c, c == null ? value.id() : -1);
    }
    private static Access access(Mir.Instr ins, Map<Integer,State> states) {
        if (ins instanceof Mir.ArrayStoreInstr s && states.containsKey(s.array().id()) && s.javaComponent() == null &&
            PrimitiveCollectionTypes.kind(s.genericSignature(),"Массив") != 0 && s.value().type().equals(states.get(s.array().id()).type) &&
            PrimitiveCollectionTypes.type(PrimitiveCollectionTypes.kind(s.genericSignature(),"Массив")).equals(s.value().type()) && s.index().type().equals(IrType.INT))
            return new Access(s.array(),s.index(),s.value());
        if (!(ins instanceof Mir.CallInstr c) || c.receiver() == null || !OWNER.equals(c.targetOwner()) || !states.containsKey(c.receiver().id()) ||
            !c.isVirtual() || c.irkutTarget() != null || c.rawCall() != null || c.invocationPlan() != null || c.arguments().isEmpty() ||
            !c.arguments().getFirst().type().equals(IrType.INT)) return null;
        var type = states.get(c.receiver().id()).type;
        String suffix = MemoryIterationPlan.suffix(type);
        boolean get = false, set = false;
        if (c.javaMethod() == null && c.rawMethodCall() == null) {
            get = c.targetName().equals("получить_"+suffix+"$irk$bounded");
            set = c.targetName().equals("установить_"+suffix+"$irk$bounded");
        } else if (c.javaMethod()!=null && c.rawMethodCall()!=null && !c.rawMethodCall().safe && c.rawMethodCall().binaryMethodPlan==null) {
            var m = c.javaMethod();
            int kind = PrimitiveCollectionTypes.kind(c.rawMethodCall().object.genericType,"Массив");
            if (kind!=0 && PrimitiveCollectionTypes.type(kind).equals(type) && OWNER.equals(m.owner()) && !m.isStatic() && !m.isInterface() && m.name().equals(c.targetName())) {
                get = m.name().equals("получить") && m.descriptor().equals("(I)Ljava/lang/Object;");
                set = m.name().equals("установить") && m.descriptor().equals("(ILjava/lang/Object;)V");
            }
        }
        if (get && c.arguments().size() == 1 && c.result() != null && c.result().type().equals(type))
            return new Access(c.receiver(),c.arguments().getFirst(),null);
        if (set && c.arguments().size() == 2 && c.result() == null && c.arguments().getLast().type().equals(type))
            return new Access(c.receiver(),c.arguments().getFirst(),c.arguments().getLast());
        return null;
    }
    static void run(Mir.Function fn) {
        if (fn.isConstructor || !fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())) return;
        var constants = new HashMap<Integer,Integer>();
        for (var block : fn.blocks) for (var ins : block.instructions)
            if (ins instanceof Mir.ConstInstr c && c.result().type().equals(IrType.INT) && c.literal() instanceof Number n) constants.put(c.result().id(),n.intValue());
        for (var block : fn.blocks) {
            var states = new HashMap<Integer,State>();
            for (int i = 0; i < block.instructions.size(); i++) {
                var ins = block.instructions.get(i);
                if (ins instanceof Mir.NewArrayInstr a && a.rawList()!=null && a.rawList().genericType!=null && a.rawList().genericType.startsWith("Массив<") &&
                    OWNER.replace('/','.').equals(a.result().type().className())) {
                    int kind=PrimitiveCollectionTypes.kind(a.rawList().genericType,"Массив");
                    if (kind!=0) { states.put(a.result().id(),new State(PrimitiveCollectionTypes.type(kind))); continue; }
                }
                if (ins instanceof Mir.DebugBindInstr || ins instanceof Mir.DebugScopeInstr) continue;
                var access = access(ins,states);
                if (access != null) {
                    var state = states.get(access.array().id());
                    var idx = index(access.index(),constants);
                    if (access.stored()!=null) {
                        state.contents.keySet().removeIf(k -> idx.constant()==null || k.constant()==null || k.constant().equals(idx.constant()));
                        state.contents.put(idx,access.stored());
                    } else {
                        var prior=state.contents.get(idx);
                        if (prior!=null) {
                            var result = ins.result();
                            if (state.type.equals(IrType.BYTE) || state.type.equals(IrType.SHORT) || state.type.equals(IrType.CHAR)) {
                                var widened = new Mir.Value(fn.nextValueId++,IrType.INT,"$arrayForwardWide");
                                block.instructions.set(i,new Mir.ConvertInstr(ins.line(),widened,prior,IrType.INT,false));
                                block.instructions.add(++i,new Mir.ConvertInstr(ins.line(),result,widened,state.type,false));
                            } else if (state.type.equals(IrType.BOOL)) {
                                var one = new Mir.Value(fn.nextValueId++,IrType.BOOL,"$arrayForwardTrue");
                                block.instructions.set(i,new Mir.ConstInstr(ins.line(),one,true));
                                block.instructions.add(++i,new Mir.BinaryInstr(ins.line(),result,"&",prior,one));
                            } else block.instructions.set(i,new Mir.CopyInstr(ins.line(),result,prior));
                            state.contents.put(idx,result);
                        } else state.contents.put(idx,ins.result());
                    }
                    continue;
                }
                for (var operand : IrVerifier.operandsOf(ins)) if (operand != null) states.remove(operand.id());
            }
        }
    }
}
