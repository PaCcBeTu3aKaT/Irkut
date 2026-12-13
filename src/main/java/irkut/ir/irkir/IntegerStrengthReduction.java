package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.Map;

final class IntegerStrengthReduction {
    private IntegerStrengthReduction() {}
    private static boolean integral(IrType t) { return t.equals(IrType.INT) || t.equals(IrType.LONG); }
    private static Long literal(Map<Integer,Long> constants, Mir.Value v) { return constants.get(v.id()); }
    static void run(Mir.Function fn) {
        if (!fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        var constants = IntegerConstants.collect(fn);
        for (var b : fn.blocks) {
            var output = new ArrayList<Mir.Instr>();
            for (var ins : b.instructions) {
                if (!(ins instanceof Mir.BinaryInstr op) || !integral(op.result().type()) ||
                    !op.left().type().equals(op.result().type()) || !op.right().type().equals(op.result().type())) { output.add(ins); continue; }
                var type = op.result().type();
                Mir.Value value = op.left();
                Long k = literal(constants,op.right());
                String operator = op.operator();
                if (operator.equals("*") && k == null) { k = literal(constants,op.left()); value = op.right(); }
                if (k == null) { output.add(ins); continue; }
                if ((operator.equals("*") && k == 1) || ((operator.equals("+") || operator.equals("-") || operator.equals("|") || operator.equals("^")) && k == 0)) {
                    output.add(new Mir.CopyInstr(op.line(),op.result(),value)); continue;
                }
                if (operator.equals("*") && k == -1) { output.add(new Mir.UnaryInstr(op.line(),op.result(),"-",value)); continue; }
                if (operator.equals("*") && k == 0) { output.add(new Mir.ConstInstr(op.line(),op.result(),number(type,0))); continue; }
                boolean multiply = operator.equals("*");
                boolean div = operator.equals("//");
                boolean rem = operator.equals("%");
                if (!(multiply || div || rem) || (k <= 0 && !(multiply && k == (type.equals(IrType.INT) ? Integer.MIN_VALUE : Long.MIN_VALUE)))) {
                    output.add(ins); continue;
                }
                long bits = type.equals(IrType.INT) ? k & 0xffffffffL : k;
                if (Long.bitCount(bits) != 1) { output.add(ins); continue; }
                int shift = Long.numberOfTrailingZeros(bits);
                if (div && shift == 0) { output.add(new Mir.CopyInstr(op.line(),op.result(),value)); continue; }
                if (rem && shift == 0) { output.add(new Mir.ConstInstr(op.line(),op.result(),number(type,0))); continue; }
                var constant = new Mir.Value(fn.nextValueId++, rem ? type : IrType.INT,"$strength");
                output.add(new Mir.ConstInstr(op.line(),constant,rem ? number(type,k-1) : Integer.valueOf(shift)));
                output.add(new Mir.BinaryInstr(op.line(),op.result(),multiply ? "<<" : div ? ">>" : "&",value,constant));
            }
            b.instructions.clear(); b.instructions.addAll(output);
        }
    }
    private static Object number(IrType t,long v) {
        if (t.equals(IrType.INT)) return Integer.valueOf((int)v);
        return Long.valueOf(v);
    }
}
