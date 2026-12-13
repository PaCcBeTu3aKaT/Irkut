package irkut.ir.irkir;

import java.util.Map;

final class ScalarInstructionCloner {
    private ScalarInstructionCloner() {}
    static Mir.Instr remap(Mir.Instr ins, Mir.Value result, Map<Integer,Mir.Value> values, int line) {
        return switch(ins) {
            case Mir.ConstInstr c -> new Mir.ConstInstr(line,result,c.literal());
            case Mir.CopyInstr c -> new Mir.CopyInstr(line,result,values.get(c.source().id()));
            case Mir.BinaryInstr b -> new Mir.BinaryInstr(line,result,b.operator(),values.get(b.left().id()),values.get(b.right().id()));
            case Mir.UnaryInstr u -> new Mir.UnaryInstr(line,result,u.operator(),values.get(u.operand().id()));
            case Mir.ConvertInstr c -> new Mir.ConvertInstr(line,result,values.get(c.source().id()),c.targetType(),c.numericCast());
            default -> throw new IllegalArgumentException("Unsupported scalar instruction");
        };
    }
    static boolean scalarInstruction(Mir.Instr ins) {
        return ins.result()!=null && ins.result().type().isPrimitive()
            && (ins instanceof Mir.ConstInstr || ins instanceof Mir.CopyInstr || ins instanceof Mir.BinaryInstr
                || ins instanceof Mir.UnaryInstr || ins instanceof Mir.ConvertInstr)
            && IrVerifier.operandsOf(ins).stream().allMatch(v->v!=null&&v.type().isPrimitive());
    }
}
