package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class ScalarCfgInlining {
    private ScalarCfgInlining() {}
    private record Candidate(Mir.Function fn,List<Mir.Block> blocks,int cost) {}

    public static Mir.Module run(Mir.Module module,Hir.Module hir,boolean exactEnabled) { return run(module,hir,exactEnabled,false); }
    public static Mir.Module run(Mir.Module module,Hir.Module hir,boolean exactEnabled,boolean hierarchy) {
        return run(module,hir,exactEnabled,hierarchy,false);
    }

    public static Mir.Module run(Mir.Module module,Hir.Module hir,boolean exactEnabled,boolean hierarchy,boolean siteCost) {
        var targets=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Candidate>();
        var classes=new HashMap<String,Hir.ClassDecl>();for(var cls:hir.classes())classes.put(cls.name(),cls);
        for(var fn:module.functions()) {
            var candidate=candidate(fn);if(candidate!=null)targets.put(fn.hirSource.symbol(),candidate);
        }
        var result=new ArrayList<Mir.Function>();
        for(var fn:module.functions())result.add(rewrite(fn,targets,classes,exactEnabled,hierarchy,module.entryInternalName(),siteCost,false));
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(result));
    }

    static boolean explicitEligible(Mir.Function fn) {
        return fn.isStatic && fn.ownerClass==null && candidate(fn,true)!=null;
    }

    public static Mir.Module runExplicit(Mir.Module module) {
        var targets=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Candidate>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null
            &&fn.hirSource.symbol().syntax.inlineRequired&&explicitEligible(fn))
            targets.put(fn.hirSource.symbol(),candidate(fn,true));
        if(targets.isEmpty())return module;
        var result=new ArrayList<Mir.Function>();
        for(var fn:module.functions())result.add(rewrite(fn,targets,Map.of(),false,false,module.entryInternalName(),false,true));
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(result));
    }

    private static Candidate candidate(Mir.Function fn) { return candidate(fn,false); }

    private static Candidate candidate(Mir.Function fn,boolean explicit) {
        if(!ControlFlowRewrite.ordinary(fn)||!fn.exceptionEdges.isEmpty()||!fn.returnType.isPrimitive()
            ||(fn.isStatic&&fn.ownerClass!=null)||fn.parameters.stream().skip(fn.isStatic?0:1).anyMatch(p->!p.type().isPrimitive())
            ||(!explicit&&!fn.loopTree.loops().isEmpty()))return null;
        var reachable=fn.blocks.stream().filter(b->fn.dominatorTree.isReachable(b.id)).toList();
        if(reachable.size()<(explicit?1:2)||reachable.size()>(explicit?24:12)||!fn.blocks.get(fn.entryBlockId).phis.isEmpty())return null;
        int cost=0,returns=0;
        for(var b:reachable) {
            for(var p:b.phis)if(!p.result().type().isPrimitive())return null;
            for(var ins:b.instructions) {
                if(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr)continue;
                if(!ScalarInstructionCloner.scalarInstruction(ins))return null;
                cost++;
            }
            cost+=b.phis.size()+1;
            switch(b.terminator) {
                case Mir.ReturnTerm r -> {if(r.value()==null||!r.value().type().equals(fn.returnType))return null;returns++;}
                case Mir.JumpTerm j -> {}
                case Mir.BranchTerm t -> {if(!t.condition().type().equals(IrType.BOOL))return null;}
                case Mir.SwitchTerm t -> {if(!t.selector().type().equals(IrType.INT))return null;}
                default -> {return null;}
            }
        }
        return returns==0||cost>(explicit?128:48)?null:new Candidate(fn,reachable,cost);
    }

    static int priority(int depth,int known,int cost) {
        return Math.min(depth,16)*1024+Math.min(known,8)*64+48-cost;
    }

    private static int sitePriority(Mir.Block block,int depth,Set<Integer> constants,Map<SemanticAnalyzer.FunctionSymbol,Candidate> targets) {
        int best=-1;
        for(var ins:block.instructions)if(ins instanceof Mir.CallInstr call) {
            var candidate=targets.get(call.irkutTarget());
            if(candidate==null)continue;
            int known=(int)call.arguments().stream().filter(v->constants.contains(v.id())).count();
            int score=priority(depth,known,candidate.cost());
            best=Math.max(best,score);
        }
        return best;
    }

    private static Mir.Function rewrite(Mir.Function fn,Map<SemanticAnalyzer.FunctionSymbol,Candidate> targets,Map<String,Hir.ClassDecl> classes,boolean exactEnabled,boolean hierarchy,String entryOwner,boolean siteCost,boolean explicit) {
        if(!fn.exceptionEdges.isEmpty()||fn.isConstructor||fn.entryBlockId!=0||fn.blocks.size()>128)return fn;
        var exact=exactEnabled?ExactReceiverTypes.analyze(fn,classes,hierarchy):Map.<Integer,Hir.ClassDecl>of();
        var blocks=new ArrayList<Mir.Block>();var layout=new ArrayList<Integer>();
        for(var b:fn.blocks){blocks.add(ControlFlowRewrite.copy(b,id->id));layout.add(b.id);}
        int next=fn.nextValueId,budget=explicit?512:128,blockBudget=explicit?96:24;
        boolean changed=false;
        var depths=new HashMap<Integer,Integer>();
        var constants=new HashSet<Integer>();
        if(siteCost) {
            constants.addAll(IntegerConstants.collect(fn).keySet());
            for(var b:fn.blocks) {
                depths.put(b.id,fn.loopTree.loopDepthOf(b.id));
                for(var ins:b.instructions)if(ins instanceof Mir.ConstInstr c && c.result().type().isPrimitive())constants.add(c.result().id());
            }
        }
        Queue<Integer> work=siteCost?new PriorityQueue<>(Comparator.<Integer>comparingInt(id->sitePriority(blocks.get(id),depths.getOrDefault(id,0),constants,targets)).reversed().thenComparingInt(Integer::intValue)):new ArrayDeque<>();
        for(var b:fn.blocks)work.add(b.id);
        while(!work.isEmpty()) {
            var b=blocks.get(work.remove());
            for(int i=0;i<b.instructions.size();i++) {
                if(!(b.instructions.get(i) instanceof Mir.CallInstr call)||call.irkutTarget()==null||call.javaMethod()!=null||call.result()==null)continue;
                var resolved=hierarchy&&exactEnabled&&call.receiver()!=null?ExactVirtualTargets.resolve(call,exact.get(call.receiver().id()),classes):null;
                var c=targets.get(resolved==null?call.irkutTarget():resolved);if(c==null||c.fn()==fn||c.cost()>budget||c.blocks().size()+1>blockBudget||!c.fn().returnType.equals(call.result().type()))continue;
                int offset=c.fn().isStatic?0:1;
                if(offset==0) {
                    if(call.receiver()!=null||call.isVirtual()||call.rawCall()==null||(fn.ownerClass!=null&&!fn.ownerClass.equals(entryOwner)))continue;
                } else {
                    if(call.receiver()==null||call.rawMethodCall()==null||call.rawMethodCall().safe||exact.get(call.receiver().id())==null||(resolved==null&&exact.get(call.receiver().id())!=classes.get(c.fn().ownerClass)))continue;
                }
                var args=ControlFlowRewrite.arguments(call,c.fn(),offset,resolved!=null);if(args==null)continue;
                var values=new HashMap<Integer,Mir.Value>();
                for(int p=offset;p<c.fn().parameters.size();p++)values.put(c.fn().parameters.get(p).id(),args.get(p-offset));
                var ids=new HashMap<Integer,Integer>();int start=blocks.size();
                for(var old:c.blocks()) {
                    ids.put(old.id,start+ids.size());
                    for(var phi:old.phis)values.put(phi.result().id(),new Mir.Value(next++,phi.result().type(),"$cfg_phi"));
                    for(var ins:old.instructions)if(ins.result()!=null)values.put(ins.result().id(),new Mir.Value(next++,ins.result().type(),"$cfg_inline"));
                }
                int join=start+ids.size();
                var scope=new LinkedHashSet<>(b.debugScopeAtEntry);
                for(int j=0;j<i;j++)if(b.instructions.get(j) instanceof Mir.DebugScopeInstr ds){if(ds.enter())scope.add(ds.local());else scope.remove(ds.local());}
                var continuation=new Mir.Block(join,"inline.continuation");continuation.debugScopeAtEntry.addAll(scope);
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
                for(var old:c.blocks()) {
                    var clone=new Mir.Block(ids.get(old.id),"inline."+old.label);clone.debugScopeAtEntry.addAll(scope);
                    for(var phi:old.phis) {
                        var incoming=new LinkedHashMap<Integer,Mir.Value>();
                        phi.incomingByBlock().forEach((id,v)->{if(ids.containsKey(id))incoming.put(ids.get(id),values.get(v.id()));});
                        clone.phis.add(new Mir.Phi(values.get(phi.result().id()),"$inline",incoming));
                    }
                    for(var ins:old.instructions)if(!(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr))clone.instructions.add(ScalarInstructionCloner.remap(ins,values.get(ins.result().id()),values,call.line()));
                    if(old.terminator instanceof Mir.ReturnTerm r) {
                        returned.put(clone.id,values.get(r.value().id()));clone.terminator=new Mir.JumpTerm(call.line(),join);
                    } else clone.terminator=ControlFlowRewrite.terminator(old.terminator,ids::get,v->values.get(v.id()),call.line());
                    blocks.add(clone);
                }
                continuation.phis.add(new Mir.Phi(call.result(),"$inline_result",returned));blocks.add(continuation);
                b.instructions.subList(i,b.instructions.size()).clear();b.terminator=new Mir.JumpTerm(call.line(),ids.get(c.fn().entryBlockId));
                int position=layout.indexOf(b.id)+1;
                for(int id=start;id<=join;id++)layout.add(position++,id);
                if(siteCost)depths.put(join,depths.getOrDefault(b.id,0));
                work.add(join);
                budget-=c.cost();blockBudget-=c.blocks().size()+1;changed=true;break;
            }
        }
        if(!changed)return fn;
        var renumber=new int[blocks.size()];for(int i=0;i<layout.size();i++)renumber[layout.get(i)]=i;
        var ordered=new ArrayList<Mir.Block>();for(int id:layout)ordered.add(ControlFlowRewrite.copy(blocks.get(id),old->renumber[old]));
        return ControlFlowRewrite.rebuild(fn,fn.parameters,ordered,renumber[fn.entryBlockId],next);
    }
}
