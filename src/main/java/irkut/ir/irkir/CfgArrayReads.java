package irkut.ir.irkir;

import java.util.Map;
import java.util.Set;

final class CfgArrayReads {
    private static final String OWNER="иркут/коллекции/Массив";
    private CfgArrayReads() {}

    static boolean array(IrType type) {
        return !type.nullable() && (type.descriptor().equals("L"+OWNER+";") ||
            type.kind()==IrType.Kind.ARRAY && type.descriptor().length()==2 && "ZBSCIJFD".indexOf(type.descriptor().charAt(1))>=0);
    }

    static boolean alias(Mir.Instr ins,Set<Integer> arrays) {
        return ins instanceof Mir.CopyInstr c && arrays.contains(c.source().id()) && c.result().type().equals(c.source().type()) && array(c.result().type());
    }

    static boolean read(Mir.Instr ins,Set<Integer> arrays) {
        if(ins.result()==null || !ins.result().type().isPrimitive())return false;
        if(ins instanceof Mir.ArrayLoadInstr a && arrays.contains(a.array().id()) && a.index().type().equals(IrType.INT)) {
            if(a.array().type().kind()==IrType.Kind.ARRAY)
                return a.genericSignature()==null && a.array().type().descriptor().equals("["+a.result().type().descriptor());
            int kind=PrimitiveCollectionTypes.kind(a.genericSignature(),"Массив");
            return a.array().type().descriptor().equals("L"+OWNER+";") && a.javaComponent()==null && kind!=0 && PrimitiveCollectionTypes.type(kind).equals(a.result().type());
        }
        if(ins instanceof Mir.FieldLoadInstr f)
            return !f.isStatic() && f.receiver()!=null && arrays.contains(f.receiver().id()) && f.receiver().type().kind()==IrType.Kind.ARRAY &&
                f.fieldSymbol()==null && f.javaField()==null && f.fieldName().equals("length") && f.result().type().equals(IrType.INT);
        if(!(ins instanceof Mir.CallInstr c) || c.receiver()==null || !arrays.contains(c.receiver().id()) || !c.receiver().type().descriptor().equals("L"+OWNER+";"))return false;
        var allocation=new LocalArrayScalarization.Allocation(null,0,-1,c.result().type());
        var access=LocalArrayScalarization.access(c,allocation,arrays,Map.of(),false);
        return access!=null && access.stored()==null;
    }

    static boolean write(Mir.Instr ins,Set<Integer> arrays) {
        if(ins instanceof Mir.ArrayStoreInstr a && arrays.contains(a.array().id()) && a.index().type().equals(IrType.INT) && a.value().type().isPrimitive()) {
            if(a.array().type().kind()==IrType.Kind.ARRAY)
                return a.genericSignature()==null && a.array().type().descriptor().equals("["+a.value().type().descriptor());
            int kind=PrimitiveCollectionTypes.kind(a.genericSignature(),"Массив");
            return a.array().type().descriptor().equals("L"+OWNER+";") && a.javaComponent()==null && kind!=0 && PrimitiveCollectionTypes.type(kind).equals(a.value().type());
        }
        if(!(ins instanceof Mir.CallInstr c) || c.result()!=null || c.receiver()==null || !arrays.contains(c.receiver().id()) || !c.receiver().type().descriptor().equals("L"+OWNER+";") || c.arguments().size()!=2 || !c.arguments().getLast().type().isPrimitive())return false;
        var allocation=new LocalArrayScalarization.Allocation(null,0,-1,c.arguments().getLast().type());
        var access=LocalArrayScalarization.access(c,allocation,arrays,Map.of(),false);
        return access!=null && access.stored()!=null;
    }

    static Mir.Value actual(Mir.Value value,IrType type,Map<Integer,Mir.Instr> definitions) {
        if(value.type().equals(type))return value;
        if(!value.type().equals(IrType.OBJECT))return null;
        var def=definitions.get(value.id());
        if(def instanceof Mir.ConvertInstr c && !c.numericCast() && c.targetType().equals(IrType.OBJECT) && c.source().type().equals(type))return c.source();
        return null;
    }

    static Mir.Instr remap(Mir.Instr ins,Mir.Value result,Map<Integer,Mir.Value> values,int line) {
        return switch(ins) {
            case Mir.ArrayLoadInstr a -> new Mir.ArrayLoadInstr(line,result,values.get(a.array().id()),values.get(a.index().id()),a.javaComponent(),a.genericSignature());
            case Mir.ArrayStoreInstr a -> new Mir.ArrayStoreInstr(line,values.get(a.array().id()),values.get(a.index().id()),values.get(a.value().id()),a.javaComponent(),a.genericSignature());
            case Mir.FieldLoadInstr f -> new Mir.FieldLoadInstr(line,result,values.get(f.receiver().id()),f.owner(),f.fieldName(),f.isStatic(),f.fieldSymbol(),f.javaField());
            case Mir.CallInstr c -> new Mir.CallInstr(line,result,c.targetOwner(),c.targetName(),values.get(c.receiver().id()),c.arguments().stream().map(v->values.get(v.id())).toList(),c.isVirtual(),c.irkutTarget(),c.invocationPlan(),c.javaMethod(),c.rawCall(),c.rawMethodCall());
            default -> ScalarInstructionCloner.remap(ins,result,values,line);
        };
    }
}
