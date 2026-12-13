package irkut.ir.irkir;

import java.util.HashMap;
import java.util.Map;

final class IntegerConstants {
    private IntegerConstants() {}
    private static boolean integer(IrType type) { return type.equals(IrType.INT)||type.equals(IrType.LONG); }
    private static long narrow(IrType type,long value) { return type.equals(IrType.INT)?(int)value:value; }
    static Map<Integer,Long> collect(Mir.Function fn) {
        var result=new HashMap<Integer,Long>();
        for(int pass=0;pass<8;pass++) {
            int before=result.size();
            for(var b:fn.blocks)for(var ins:b.instructions) {
                if(ins.result()==null||!integer(ins.result().type())||result.containsKey(ins.result().id()))continue;
                var type=ins.result().type();
                Long value=null;
                if(ins instanceof Mir.ConstInstr c && c.literal() instanceof Number n)value=n.longValue();
                else if(ins instanceof Mir.CopyInstr c&&c.source().type().equals(type))value=result.get(c.source().id());
                else if(ins instanceof Mir.ConvertInstr c&&c.targetType().equals(type)&&integer(c.source().type())) {
                    var v=result.get(c.source().id());
                    if(v!=null&&(type.equals(IrType.LONG)||v==(int)(long)v))value=v;
                } else if(ins instanceof Mir.UnaryInstr u&&u.operand().type().equals(type)) {
                    var v=result.get(u.operand().id());if(v!=null)value=switch(u.operator()){case "-" -> -v;case "~" -> ~v;default -> null;};
                } else if(ins instanceof Mir.BinaryInstr op&&op.left().type().equals(type)&&op.right().type().equals(type)) {
                    var a=result.get(op.left().id());var c=result.get(op.right().id());
                    if(a!=null&&c!=null)value=switch(op.operator()){case "+"->a+c;case "-"->a-c;case "*"->a*c;case "&"->a&c;case "|"->a|c;case "^"->a^c;default->null;};
                }
                if(value!=null)result.put(ins.result().id(),narrow(type,value));
            }
            if(result.size()==before)break;
        }
        return result;
    }
}
