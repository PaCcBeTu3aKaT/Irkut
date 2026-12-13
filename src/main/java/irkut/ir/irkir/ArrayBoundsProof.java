package irkut.ir.irkir;

import java.util.HashMap;
import java.util.Map;

final class ArrayBoundsProof {
    private static final String OWNER = "иркут/коллекции/Массив";
    private final Mir.Function fn;
    private final Map<Integer,Mir.Value> copies;
    private final Map<Integer,Mir.Instr> definitions = new HashMap<>();

    ArrayBoundsProof(Mir.Function fn,Map<Integer,Mir.Value> copies) {
        this.fn=fn;this.copies=copies;
        for (var b:fn.blocks) for (var i:b.instructions) if(i.result()!=null) definitions.put(i.result().id(),i);
    }
    private Mir.Value canonical(Mir.Value value) {
        Mir.Value next;
        while ((next=copies.get(value.id()))!=null && next.id()!=value.id()) value=next;
        return value;
    }
    private boolean same(Mir.Value a,Mir.Value b) { return a!=null && b!=null && canonical(a).id()==canonical(b).id(); }
    private Mir.Instr definition(Mir.Value value) { return definitions.get(canonical(value).id()); }
    private boolean ordinaryArrayCall(Mir.CallInstr call) {
        var method=call.javaMethod();
        var raw=call.rawMethodCall();
        return OWNER.equals(call.targetOwner()) && call.receiver()!=null && method!=null && OWNER.equals(method.owner()) &&
            !method.isStatic() && !method.isInterface() && raw!=null && !raw.safe && raw.binaryMethodPlan==null;
    }
    private boolean lengthOf(Mir.Value length,Mir.Value receiver) {
        return definition(length) instanceof Mir.CallInstr call && ordinaryArrayCall(call) && call.javaMethod().name().equals("размер") &&
            call.javaMethod().descriptor().equals("()I") && same(call.receiver(),receiver);
    }
    private boolean guarded(Mir.Block block,Mir.Value receiver,Mir.Value index) {
        for (var source:fn.blocks) {
            if (!(source.terminator instanceof Mir.BranchTerm branch) || branch.trueBlockId()==branch.falseBlockId()) continue;
            if (!(definition(branch.condition()) instanceof Mir.BinaryInstr cmp)) continue;
            int success=-1;
            if (cmp.operator().equals("<") && same(cmp.left(),index) && lengthOf(cmp.right(),receiver)) success=branch.trueBlockId();
            else if (cmp.operator().equals(">") && same(cmp.right(),index) && lengthOf(cmp.left(),receiver)) success=branch.trueBlockId();
            else if (cmp.operator().equals(">=") && same(cmp.left(),index) && lengthOf(cmp.right(),receiver)) success=branch.falseBlockId();
            else if (cmp.operator().equals("<=") && same(cmp.right(),index) && lengthOf(cmp.left(),receiver)) success=branch.falseBlockId();
            if (success>=0 && success!=source.id && fn.blocks.get(success).predecessors.equals(java.util.List.of(source.id)) &&
                fn.dominatorTree.dominates(success,block.id)) return true;
        }
        return false;
    }
    Mir.Instr specialize(Mir.Block block,Mir.CallInstr call,long minIndex,long maxIndex,java.util.function.ToLongFunction<Mir.Value> lowerBound) {
        if(minIndex<0 || !ordinaryArrayCall(call) || call.arguments().isEmpty() || !call.arguments().getFirst().type().equals(IrType.INT))return call;
        var raw=call.rawMethodCall(); var method=call.javaMethod();
        int kind=PrimitiveCollectionTypes.kind(raw.object.genericType,"Массив");
        if(kind==0)return call;
        var type=PrimitiveCollectionTypes.type(kind);
        boolean get=method.name().equals("получить") && method.descriptor().equals("(I)Ljava/lang/Object;") &&
            call.result()!=null && call.result().type().equals(type) && call.arguments().size()==1;
        boolean set=method.name().equals("установить") && method.descriptor().equals("(ILjava/lang/Object;)V") &&
            call.result()==null && call.arguments().size()==2 && call.arguments().getLast().type().equals(type);
        if(!get&&!set)return call;
        var index=call.arguments().getFirst();
        boolean valid=definition(call.receiver()) instanceof Mir.NewArrayInstr arr && arr.rawList()!=null &&
            arr.rawList().genericType!=null && arr.rawList().genericType.startsWith("Массив<") &&
            maxIndex<lowerBound.applyAsLong(arr.length());
        if(!valid&&!guarded(block,call.receiver(),index))return call;
        return new Mir.CallInstr(call.line(),call.result(),OWNER,(get?"получить_":"установить_")+MemoryIterationPlan.suffix(type)+"$irk$bounded",
            call.receiver(),call.arguments(),true,null,null,null,null,null);
    }
}
