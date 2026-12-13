package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HigherOrderCfgCalls {
    private static final int BLOCK_LIMIT=12, COST_LIMIT=64, CALL_LIMIT=16;
    record Plan(Mir.Function function,int parameter,String iface,List<Mir.Block> blocks,Set<Integer> aliases,Set<Integer> arrays,Map<Mir.CallInstr,HigherOrderScalarCalls.Plan> nested,int calls,int cost) {}
    record Expansion(Plan plan,HigherOrderScalarCalls.SamExpansion sam) {}
    private final ModuleCallTargets targets;
    private final Map<Mir.Function,Plan> plans=new IdentityHashMap<>();
    private final Map<String,String> sam;
    private final HigherOrderScalarCalls linear;
    private final boolean memory, writes;

    HigherOrderCfgCalls(Mir.Module module,Map<String,String> sam,HigherOrderScalarCalls linear,boolean memory,boolean writes) {
        targets=new ModuleCallTargets(module);this.sam=sam;this.linear=linear;this.memory=memory;this.writes=memory&&writes;
        for(var fn:module.functions()) {
            var p=certify(fn);if(p!=null)plans.put(fn,p);
        }
    }

    private Plan certify(Mir.Function fn) {
        if(!targets.unique(fn)||!ControlFlowRewrite.ordinary(fn)||!fn.isStatic||fn.ownerClass!=null
            ||!fn.returnType.isPrimitive()||!fn.exceptionEdges.isEmpty()||fn.dominatorTree==null
            ||fn.blocks.size()<2||fn.blocks.size()>BLOCK_LIMIT||!fn.blocks.get(fn.entryBlockId).phis.isEmpty())return null;
        int parameter=-1;String iface=null;
        var arrays=new HashSet<Integer>();
        for(int i=0;i<fn.parameters.size();i++) {
            var t=fn.parameters.get(i).type();if(t.isPrimitive())continue;
            if(memory&&CfgArrayReads.array(t)) {arrays.add(fn.parameters.get(i).id());if(arrays.size()>2)return null;continue;}
            if(parameter!=-1||t.nullable()||!t.descriptor().startsWith("Ljava/util/function/")||!t.descriptor().endsWith(";"))return null;
            iface=t.descriptor().substring(1,t.descriptor().length()-1);
            if(!sam.containsKey(iface.substring("java/util/function/".length())))return null;
            parameter=i;
        }
        if(parameter<0)return null;
        var blocks=fn.blocks.stream().filter(b->fn.dominatorTree.isReachable(b.id)).toList();
        if(blocks.size()<2||blocks.stream().mapToInt(b->b.phis.size()+1+(int)b.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr)&&!(i instanceof Mir.DebugScopeInstr)).count()).sum()>COST_LIMIT)return null;
        var aliases=new HashSet<Integer>();aliases.add(fn.parameters.get(parameter).id());
        final String known=iface;
        boolean changed;
        do {
            changed=false;
            for(var b:blocks)for(var ins:b.instructions)if(ins.result()!=null&&!aliases.contains(ins.result().id())
                &&aliases.stream().anyMatch(a->HigherOrderScalarCalls.alias(ins,a,known)))changed|=aliases.add(ins.result().id());
        }while(changed);
        do {
            changed=false;
            for(var b:blocks)for(var ins:b.instructions)if(CfgArrayReads.alias(ins,arrays))changed|=arrays.add(ins.result().id());
        }while(changed);
        int calls=0,cost=0,returns=0;
        var nested=new IdentityHashMap<Mir.CallInstr,HigherOrderScalarCalls.Plan>();
        for(var b:blocks) {
            if(!b.exceptionalSuccessors.isEmpty())return null;
            for(var phi:b.phis)if(!phi.result().type().isPrimitive()||phi.incomingByBlock().values().stream().anyMatch(v->!v.type().isPrimitive()))return null;
            cost+=1+b.phis.size();
            for(var ins:b.instructions) {
                if(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr)continue;
                cost++;
                if(ins.result()!=null&&aliases.contains(ins.result().id()))continue;
                if(ScalarInstructionCloner.scalarInstruction(ins)||CfgArrayReads.alias(ins,arrays)||CfgArrayReads.read(ins,arrays)||writes&&CfgArrayReads.write(ins,arrays))continue;
                if(!(ins instanceof Mir.CallInstr call))return null;
                if(call.receiver()!=null&&aliases.contains(call.receiver().id())&&HigherOrderScalarCalls.samCall(call,iface,sam))calls++;
                else {
                    HigherOrderScalarCalls.Plan plan=null;
                    for(int alias:aliases) {plan=linear.resolve(call,alias,iface,fn);if(plan!=null)break;}
                    if(plan==null||plan.depth()>3)return null;
                    nested.put(call,plan);calls+=plan.calls();cost+=plan.cost();
                }
                if(cost>COST_LIMIT||calls>CALL_LIMIT)return null;
            }
            switch(b.terminator) {
                case Mir.ReturnTerm r -> {if(r.value()==null||!r.value().type().equals(fn.returnType))return null;returns++;}
                case Mir.JumpTerm j -> {}
                case Mir.BranchTerm t -> {if(!t.condition().type().equals(IrType.BOOL))return null;}
                case Mir.SwitchTerm t -> {if(!t.selector().type().equals(IrType.INT))return null;}
                default -> {return null;}
            }
            if(cost>COST_LIMIT||calls>CALL_LIMIT)return null;
        }
        return calls==0||returns==0?null:new Plan(fn,parameter,iface,blocks,Set.copyOf(aliases),Set.copyOf(arrays),Map.copyOf(nested),calls,cost);
    }

    Plan resolve(Mir.CallInstr call,int alias,String iface,Mir.Function caller,Map<Integer,Mir.Instr> definitions) {
        var target=targets.resolve(call);if(target==null||target==caller||caller.ownerClass!=null)return null;
        var p=plans.get(target);if(p==null||!p.iface().equals(iface))return null;
        for(int i=0;i<target.parameters.size();i++) {
            var actual=ModuleCallTargets.argument(call,i);var formal=target.parameters.get(i);
            if(i==p.parameter()) {
                if(actual.id()!=alias||!(actual.type().descriptor().equals("L"+iface+";")||actual.type().equals(IrType.OBJECT)))return null;
            }else if(p.arrays().contains(formal.id())) {
                if(CfgArrayReads.actual(actual,formal.type(),definitions)==null)return null;
            }else if(!formal.type().equals(actual.type())||!actual.type().isPrimitive())return null;
        }
        return p;
    }

    static Mir.Function expand(Mir.Function fn,Map<Mir.Instr,Expansion> expansions,Map<Integer,Mir.Instr> definitions) {
        if(expansions.isEmpty())return fn;
        var blocks=new ArrayList<Mir.Block>();var layout=new ArrayList<Integer>();
        for(var b:fn.blocks){blocks.add(ControlFlowRewrite.copy(b,id->id));layout.add(b.id);}
        for(int pos=0;pos<layout.size();pos++) {
            var b=blocks.get(layout.get(pos));
            for(int i=0;i<b.instructions.size();i++) {
                var expansion=expansions.get(b.instructions.get(i));if(expansion==null)continue;
                var call=(Mir.CallInstr)b.instructions.get(i);var plan=expansion.plan();
                var values=new HashMap<Integer,Mir.Value>();
                for(int p=0;p<plan.function().parameters.size();p++)if(p!=plan.parameter()) {
                    var formal=plan.function().parameters.get(p);var actual=ModuleCallTargets.argument(call,p);
                    values.put(formal.id(),plan.arrays().contains(formal.id())?CfgArrayReads.actual(actual,formal.type(),definitions):actual);
                }
                var ids=new HashMap<Integer,Integer>();int start=blocks.size();
                for(var old:plan.blocks()) {
                    ids.put(old.id,start+ids.size());
                    for(var phi:old.phis)values.put(phi.result().id(),fresh(fn,phi.result()));
                    for(var ins:old.instructions)if(ins.result()!=null&&!plan.aliases().contains(ins.result().id()))values.put(ins.result().id(),fresh(fn,ins.result()));
                }
                int join=start+ids.size();
                var continuation=new Mir.Block(join,"closure.cfg.continuation");
                continuation.debugScopeAtEntry.addAll(b.debugScopeAtEntry);
                continuation.instructions.addAll(b.instructions.subList(i+1,b.instructions.size()));continuation.terminator=b.terminator;
                for(int successor:continuation.terminator.successorIds().stream().distinct().toList()) {
                    var dst=blocks.get(successor);
                    for(int j=0;j<dst.phis.size();j++) {
                        var phi=dst.phis.get(j);var incoming=new LinkedHashMap<>(phi.incomingByBlock());
                        var v=incoming.remove(b.id);if(v!=null)incoming.put(join,v);
                        dst.phis.set(j,new Mir.Phi(phi.result(),phi.variableName(),incoming));
                    }
                }
                var returned=new LinkedHashMap<Integer,Mir.Value>();
                for(var old:plan.blocks()) {
                    var clone=new Mir.Block(ids.get(old.id),"closure.cfg."+old.label);clone.debugScopeAtEntry.addAll(b.debugScopeAtEntry);
                    for(var phi:old.phis) {
                        var incoming=new LinkedHashMap<Integer,Mir.Value>();
                        phi.incomingByBlock().forEach((id,v)->{if(ids.containsKey(id))incoming.put(ids.get(id),values.get(v.id()));});
                        clone.phis.add(new Mir.Phi(values.get(phi.result().id()),"$closure_cfg",incoming));
                    }
                    for(var ins:old.instructions) {
                        if(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr||ins.result()!=null&&plan.aliases().contains(ins.result().id()))continue;
                        var result=ins.result()==null?null:values.get(ins.result().id());
                        if(CfgArrayReads.read(ins,plan.arrays())||CfgArrayReads.write(ins,plan.arrays()))clone.instructions.add(CfgArrayReads.remap(ins,result,values,call.line()));
                        else if(ins instanceof Mir.CallInstr inner) {
                            var nested=plan.nested().get(inner);
                            if(nested!=null)HigherOrderScalarCalls.expand(nested,inner,values,fn,call.line(),result,clone.instructions,expansion.sam());
                            else expansion.sam().expand(inner.arguments().stream().map(v->values.get(v.id())).toList(),result,clone.instructions);
                        }
                        else clone.instructions.add(ScalarInstructionCloner.remap(ins,result,values,call.line()));
                    }
                    if(old.terminator instanceof Mir.ReturnTerm ret) {
                        returned.put(clone.id,values.get(ret.value().id()));clone.terminator=new Mir.JumpTerm(call.line(),join);
                    }else clone.terminator=ControlFlowRewrite.terminator(old.terminator,ids::get,v->values.get(v.id()),call.line());
                    blocks.add(clone);
                }
                continuation.phis.add(new Mir.Phi(call.result(),"$closure_cfg_result",returned));blocks.add(continuation);
                b.instructions.subList(i,b.instructions.size()).clear();b.terminator=new Mir.JumpTerm(call.line(),ids.get(plan.function().entryBlockId));
                int at=pos+1;for(int id=start;id<=join;id++)layout.add(at++,id);
                break;
            }
        }
        var renumber=new int[blocks.size()];for(int i=0;i<layout.size();i++)renumber[layout.get(i)]=i;
        var ordered=new ArrayList<Mir.Block>();for(int id:layout)ordered.add(ControlFlowRewrite.copy(blocks.get(id),old->renumber[old]));
        var result=ControlFlowRewrite.rebuild(fn,fn.parameters,ordered,renumber[fn.entryBlockId],fn.nextValueId);
        var errors=IrVerifier.verifyFunction(result);if(!errors.isEmpty())throw new IllegalStateException("Closure CFG: "+errors.getFirst());
        return result;
    }

    private static Mir.Value fresh(Mir.Function fn,Mir.Value v) {return new Mir.Value(fn.nextValueId++,v.type(),"$closure_cfg");}
}
