package irkut.ir.irkir;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HigherOrderScalarCalls {
    private static final int BODY_LIMIT=32, DEPTH_LIMIT=4, CALL_LIMIT=16, PLAN_LIMIT=128;
    record Plan(Mir.Function function,int parameter,String iface,List<Mir.Instr> instructions,
                Mir.Value returned,Map<Mir.CallInstr,Plan> nested,Set<Integer> aliases,int calls,int cost,int depth) {}
    private final ModuleCallTargets targets;
    private final Map<Mir.Function,Plan> plans=new IdentityHashMap<>();
    private final Set<Mir.Function> active=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<String,String> sam;

    HigherOrderScalarCalls(Mir.Module module,Map<String,String> sam) {
        targets=new ModuleCallTargets(module);this.sam=sam;
        for(var fn:module.functions())certify(fn,1);
    }

    static boolean alias(Mir.Instr ins,int id,String iface) {
        if(ins instanceof Mir.CopyInstr copy)return copy.source().id()==id&&copy.source().type().equals(copy.result().type());
        if(ins instanceof Mir.ConvertInstr cv)return cv.source().id()==id&&!cv.numericCast()
            &&cv.source().type().descriptor().equals("L"+iface+";")&&cv.targetType().equals(IrType.OBJECT)&&cv.result().type().equals(IrType.OBJECT);
        return false;
    }

    private Plan certify(Mir.Function fn,int depth) {
        if(depth>DEPTH_LIMIT)return null;
        if(plans.containsKey(fn)) {var p=plans.get(fn);return depth+p.depth()-1<=DEPTH_LIMIT?p:null;}
        if(!active.add(fn))return null;
        Plan p;
        try {p=analyze(fn,depth);}finally{active.remove(fn);}
        if(p!=null)plans.put(fn,p);
        return p;
    }

    private Plan analyze(Mir.Function fn,int depth) {
        if(!targets.unique(fn)||!ControlFlowRewrite.ordinary(fn)||!fn.isStatic||fn.ownerClass!=null
            ||!fn.returnType.isPrimitive()||fn.blocks.size()!=1||!fn.exceptionEdges.isEmpty())return null;
        int parameter=-1;String iface=null;
        for(int i=0;i<fn.parameters.size();i++) {
            var type=fn.parameters.get(i).type();if(type.isPrimitive())continue;
            if(parameter!=-1||type.nullable()||!type.descriptor().startsWith("Ljava/util/function/")||!type.descriptor().endsWith(";"))return null;
            iface=type.descriptor().substring(1,type.descriptor().length()-1);
            if(!sam.containsKey(iface.substring("java/util/function/".length())))return null;
            parameter=i;
        }
        if(parameter<0)return null;
        var block=fn.blocks.getFirst();
        if(!block.phis.isEmpty()||!(block.terminator instanceof Mir.ReturnTerm ret)||ret.value()==null||!ret.value().type().equals(fn.returnType))return null;
        var instructions=block.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr)&&!(i instanceof Mir.DebugScopeInstr)).toList();
        if(instructions.size()>BODY_LIMIT)return null;
        final String knownIface=iface;
        var aliases=new HashSet<Integer>();aliases.add(fn.parameters.get(parameter).id());
        var nested=new IdentityHashMap<Mir.CallInstr,Plan>();int calls=0,cost=1,maxDepth=1;
        for(var ins:instructions) {
            if(ins.result()!=null&&aliases.stream().anyMatch(a->alias(ins,a,knownIface))) {
                aliases.add(ins.result().id());continue;
            }
            if(ScalarInstructionCloner.scalarInstruction(ins)){cost++;continue;}
            if(!(ins instanceof Mir.CallInstr call))return null;
            if(call.receiver()!=null&&aliases.contains(call.receiver().id())&&samCall(call,iface,sam)) {calls++;}
            else {
                var target=targets.resolve(call);if(target==null)return null;
                var plan=certify(target,depth+1);
                if(plan==null||!plan.iface().equals(iface)||!validArguments(call,plan,aliases))return null;
                nested.put(call,plan);calls+=plan.calls();cost+=plan.cost();maxDepth=Math.max(maxDepth,1+plan.depth());
            }
            if(calls>CALL_LIMIT||cost>PLAN_LIMIT)return null;
        }
        return calls==0||cost>PLAN_LIMIT?null:new Plan(fn,parameter,iface,instructions,ret.value(),Map.copyOf(nested),Set.copyOf(aliases),calls,cost,maxDepth);
    }

    static boolean samCall(Mir.CallInstr call,String iface,Map<String,String> sam) {
        var java=call.javaMethod();
        if(call.receiver()==null||!call.receiver().type().descriptor().equals("L"+iface+";")||call.result()==null||!call.result().type().isPrimitive()
            ||call.invocationPlan()!=null||call.irkutTarget()!=null||!call.isVirtual()||java==null||java.isStatic()||!java.isInterface()||java.expandedVarargs()
            ||!iface.equals(java.owner())||!java.name().equals(call.targetName())||!sam.get(iface.substring("java/util/function/".length())).equals(java.name()+java.descriptor())
            ||call.arguments().stream().anyMatch(v->!v.type().isPrimitive()))return false;
        return java.descriptor().equals("("+String.join("",call.arguments().stream().map(v->v.type().descriptor()).toList())+")"+call.result().type().descriptor());
    }

    private static boolean validArguments(Mir.CallInstr call,Plan plan,Set<Integer> aliases) {
        for(int i=0;i<plan.function().parameters.size();i++) {
            var actual=ModuleCallTargets.argument(call,i);var formal=plan.function().parameters.get(i);
            if(i==plan.parameter()) {
                if(!aliases.contains(actual.id())||!(actual.type().descriptor().equals("L"+plan.iface()+";")||actual.type().equals(IrType.OBJECT)))return false;
            }else if(!formal.type().equals(actual.type())||!actual.type().isPrimitive())return false;
        }
        return true;
    }

    Plan resolve(Mir.CallInstr call,int alias,String iface,Mir.Function caller) {
        var target=targets.resolve(call);if(target==null||target==caller||caller.ownerClass!=null)return null;
        var plan=plans.get(target);
        return plan!=null&&plan.iface().equals(iface)&&validArguments(call,plan,Set.of(alias))?plan:null;
    }

    interface SamExpansion {void expand(List<Mir.Value> arguments,Mir.Value result,List<Mir.Instr> out);}

    static void expand(Plan plan,Mir.CallInstr call,Map<Integer,Mir.Value> outer,Mir.Function caller,int line,
                       Mir.Value result,List<Mir.Instr> out,SamExpansion sam) {
        var values=new HashMap<Integer,Mir.Value>();
        for(int i=0;i<plan.function().parameters.size();i++)if(i!=plan.parameter()) {
            var actual=ModuleCallTargets.argument(call,i);values.put(plan.function().parameters.get(i).id(),outer==null?actual:outer.get(actual.id()));
        }
        for(var ins:plan.instructions()) {
            if(ins.result()!=null&&plan.aliases().contains(ins.result().id()))continue;
            var dst=new Mir.Value(caller.nextValueId++,ins.result().type(),"$higher_order_scalar");
            if(ins instanceof Mir.CallInstr inner) {
                var nested=plan.nested().get(inner);
                if(nested!=null)expand(nested,inner,values,caller,line,dst,out,sam);
                else sam.expand(inner.arguments().stream().map(v->values.get(v.id())).toList(),dst,out);
            }else out.add(ScalarInstructionCloner.remap(ins,dst,values,line));
            values.put(ins.result().id(),dst);
        }
        out.add(new Mir.CopyInstr(line,result,values.get(plan.returned().id())));
    }
}
