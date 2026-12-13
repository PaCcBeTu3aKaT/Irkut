package irkut.ir.irkir;

final class TailDispatchCost {
    private TailDispatchCost() {}

    static long estimate(Mir.Function fn,boolean coalesce) {
        var lir=new MirToJvmLir(coalesce).lowerFunction(fn);
        long cost=16L+8L*lir.exceptionRegions().size();
        for(var i:lir.instructions())cost+=switch(i) {
            case JvmLir.LineMark x -> 0;
            case JvmLir.LabelMark x -> 0;
            case JvmLir.MoveSlot x -> 4;
            case JvmLir.LoadConst x -> 5;
            case JvmLir.GotoOp x -> 3;
            case JvmLir.BranchOp x -> 8;
            case JvmLir.SwitchOp x -> 16L+(x.tableSwitch()?4L:8L)*x.cases().size();
            case JvmLir.InvokeOp x -> 5L+2L*x.argSlots().size()+(x.receiverSlot()>=0?2:0)+(x.dstSlot()>=0?2:0);
            case JvmLir.ReturnOp x -> x.valueSlot()<0?1:3;
            case JvmLir.ThrowOp x -> 3;
            case JvmLir.BinaryOp x -> 7;
            case JvmLir.UnaryOp x -> 5;
            case JvmLir.ConvertOp x -> 7;
            default -> 8;
        };
        return cost;
    }
}
