package irkut.ir.irkir;

import irkut.ast.Ast;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class GenericInstantiations {
    private GenericInstantiations() {}

    public static Map<String,Integer> collect(Mir.Module module) {
        Map<String,Integer> table=new TreeMap<>();
        for (var fn:module.functions()) for (var block:fn.blocks) for (var ins:block.instructions) {
            if (ins instanceof Mir.CallInstr call) {
                Ast.Expr syntax=call.rawCall()!=null?call.rawCall():call.rawMethodCall();
                if (syntax==null) continue;
                var target=call.irkutTarget();
                if (target!=null && !syntax.typeBindings.isEmpty()) {
                    var owner=target.ownerClass==null?target.syntax.module:target.ownerClass;
                    add(table,"call "+owner+"::"+target.syntax.name+target.descriptor()+" "+new TreeMap<>(syntax.typeBindings));
                }
                if (syntax instanceof Ast.MethodCall method && isGeneric(method.object.genericType))
                    add(table,"receiver "+method.object.genericType+"::"+method.name);
            } else if (ins instanceof Mir.NewObjectInstr allocation && allocation.rawNewObj()!=null) {
                var syntax=allocation.rawNewObj();
                if (isGeneric(syntax.genericType)) add(table,"new "+syntax.genericType);
            } else if (ins instanceof Mir.NewArrayInstr array) {
                Ast.Expr syntax=array.rawNewArray()!=null?array.rawNewArray():array.rawList();
                if (syntax!=null && isGeneric(syntax.genericType)) add(table,"array "+syntax.genericType);
            }
        }
        return java.util.Collections.unmodifiableMap(table);
    }

    private static boolean isGeneric(String signature) {return signature!=null&&signature.contains("<");}
    private static void add(Map<String,Integer> table,String key){table.merge(key,1,Integer::sum);}

    public static String dump(Map<String,Integer> table) {
        if(table.isEmpty())return "";
        StringBuilder text=new StringBuilder("=== Generic instantiations (before optimization) ===\n");
        table.forEach((key,count)->text.append("  ").append(key).append(" sites=").append(count).append('\n'));
        return text.toString();
    }
}
