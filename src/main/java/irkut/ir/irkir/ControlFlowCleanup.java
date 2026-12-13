package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ControlFlowCleanup {
    private ControlFlowCleanup() {}

    static Mir.Function run(Mir.Function fn) { return run(fn,false); }

    static Mir.Function run(Mir.Function fn, boolean deadControl) {
        if (fn.isConstructor || !fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())) return fn;
        Map<Integer,Object> constants = new HashMap<>();
        Map<Integer,Mir.Value> copies = new HashMap<>();
        for (var b:fn.blocks) for (var ins:b.instructions) {
            if (ins instanceof Mir.ConstInstr c) {
                if (c.result().type().equals(IrType.BOOL) && c.literal() instanceof Boolean v) constants.put(c.result().id(),v);
                else if (c.result().type().equals(IrType.INT) && c.literal() instanceof Number n) constants.put(c.result().id(),n.intValue());
            }
            if (ins instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type())) copies.put(c.result().id(),c.source());
        }
        var terms=new Mir.Terminator[fn.blocks.size()]; boolean changed=false;
        var extra=new HashMap<Integer,List<Mir.Instr>>();int next=fn.nextValueId;
        for (var b:fn.blocks) {
            var term=b.terminator;
            if (term instanceof Mir.BranchTerm branch) {
                Object condition=constant(branch.condition(),constants,copies);
                if (branch.trueBlockId()==branch.falseBlockId()) term=new Mir.JumpTerm(branch.line(),branch.trueBlockId());
                else if (condition instanceof Boolean v) term=new Mir.JumpTerm(branch.line(),v?branch.trueBlockId():branch.falseBlockId());
                else if (deadControl && equivalentArms(fn,b,branch.successorIds())) term=new Mir.JumpTerm(branch.line(),branch.trueBlockId());
            } else if (term instanceof Mir.SwitchTerm sw) {
                if (constant(sw.selector(),constants,copies) instanceof Integer v) {
                    int dest=sw.defaultBlockId();
                    for (var c:sw.cases()) if(c.key()==v){dest=c.targetBlockId();break;}
                    term=new Mir.JumpTerm(sw.line(),dest);
                } else if (deadControl && equivalentArms(fn,b,sw.successorIds())) term=new Mir.JumpTerm(sw.line(),sw.defaultBlockId());
                else if(deadControl) {
                    var targets=scalarSwitchTargets(fn,b,sw);
                    if(!targets.isEmpty()) {
                        int dest=targets.get(sw.defaultBlockId());
                        var cases=sw.cases().stream().map(c->new Mir.SwitchCase(c.key(),targets.get(c.targetBlockId()))).filter(c->c.targetBlockId()!=dest).toList();
                        if(cases.isEmpty())term=new Mir.JumpTerm(sw.line(),dest);
                        else if(cases.size()==1) {
                            var c=cases.getFirst();
                            var key=new Mir.Value(next++,IrType.INT,"$scalar_dispatch_key");
                            var eq=new Mir.Value(next++,IrType.BOOL,"$scalar_dispatch_match");
                            extra.put(b.id,List.of(new Mir.ConstInstr(sw.line(),key,c.key()),new Mir.BinaryInstr(sw.line(),eq,"==",sw.selector(),key)));
                            term=new Mir.BranchTerm(sw.line(),eq,c.targetBlockId(),dest);
                        } else term=new Mir.SwitchTerm(sw.line(),sw.selector(),dest,cases,sw.tableSwitch());
                    }
                }
            }
            terms[b.id]=term;
            changed|=term!=b.terminator;
        }
        if(!changed)return fn;
        var reachable=new boolean[fn.blocks.size()];
        var todo=new ArrayDeque<Integer>();todo.add(fn.entryBlockId);
        while(!todo.isEmpty()) {
            int id=todo.removeFirst();if(reachable[id])continue;reachable[id]=true;
            for(int succ:terms[id].successorIds())if(!reachable[succ])todo.add(succ);
        }
        int[] ids=new int[reachable.length];Arrays.fill(ids,-1);
        int count=0;for(int i=0;i<ids.length;i++)if(reachable[i])ids[i]=count++;
        var blocks=new ArrayList<Mir.Block>();
        for(var old:fn.blocks)if(reachable[old.id]) {
            var b=new Mir.Block(ids[old.id],old.label);
            b.debugScopeAtEntry.addAll(old.debugScopeAtEntry);
            b.instructions.addAll(old.instructions);b.instructions.addAll(extra.getOrDefault(old.id,List.of()));
            b.terminator=ControlFlowRewrite.terminator(terms[old.id],id->ids[id],v->v);
            for(var p:old.phis) {
                var incoming=new LinkedHashMap<Integer,Mir.Value>();
                p.incomingByBlock().forEach((id,v)->{if(reachable[id]&&terms[id].successorIds().contains(old.id))incoming.put(ids[id],v);});
                b.phis.add(new Mir.Phi(p.result(),p.variableName(),incoming));
            }
            blocks.add(b);
        }
        var result=ControlFlowRewrite.rebuild(fn,fn.parameters,blocks,ids[fn.entryBlockId],next);
        return IrVerifier.verifyFunction(result).isEmpty()?result:fn;
    }
    private static Map<Integer,Integer> scalarSwitchTargets(Mir.Function fn,Mir.Block source,Mir.SwitchTerm sw) {
        var ids=new java.util.LinkedHashSet<Integer>();ids.add(sw.defaultBlockId());ids.addAll(sw.successorIds());
        if(ids.size()<2||ids.size()>4)return Map.of();
        int join=-1;
        for(int id:ids) {
            var b=fn.blocks.get(id);
            if(!b.label.startsWith("array.scalar.index.")||!b.phis.isEmpty()||!b.instructions.isEmpty()||!b.predecessors.equals(List.of(source.id))||!(b.terminator instanceof Mir.JumpTerm j))return Map.of();
            if(join<0)join=j.targetBlockId();else if(join!=j.targetBlockId())return Map.of();
            if(!b.debugScopeAtEntry.equals(fn.blocks.get(sw.defaultBlockId()).debugScopeAtEntry))return Map.of();
        }
        var representatives=new LinkedHashMap<List<Integer>,Integer>();var targets=new HashMap<Integer,Integer>();
        for(int id:ids) {
            var signature=new ArrayList<Integer>();
            for(var p:fn.blocks.get(join).phis) {
                var v=p.incomingByBlock().get(id);if(v==null)return Map.of();signature.add(v.id());
            }
            targets.put(id,representatives.computeIfAbsent(List.copyOf(signature),k->id));
        }
        return representatives.size()<ids.size() || sw.cases().size()==1?targets:Map.of();
    }
    private record Arm(int join, int predecessor) {}

    private static Arm emptyArm(Mir.Function fn,int source,int start) {
        int pred=source, current=start;
        var seen=new java.util.HashSet<Integer>();
        seen.add(source);
        for (int budget=0;budget<32;budget++) {
            if (!seen.add(current)) return null;
            var b=fn.blocks.get(current);
            if (b.predecessors.size()!=1) return new Arm(current,pred);
            if (b.predecessors.getFirst()!=pred || !b.phis.isEmpty() || !b.instructions.isEmpty() ||
                !(b.terminator instanceof Mir.JumpTerm jump)) return null;
            pred=current;current=jump.targetBlockId();
        }
        return null;
    }

    private static boolean equivalentArms(Mir.Function fn,Mir.Block source,List<Integer> successors) {
        if (fn.dominatorTree==null || successors.size()>32) return false;
        var arms=new java.util.ArrayList<Arm>();
        for (int target:successors.stream().distinct().toList()) {
            var arm=emptyArm(fn,source.id,target);
            if (arm==null || arm.join()==source.id) return false;
            arms.add(arm);
        }
        if (arms.size()<2) return false;
        var first=arms.getFirst();
        if (arms.stream().anyMatch(a->a.join()!=first.join())) return false;
        var join=fn.blocks.get(first.join());
        if (!fn.dominatorTree.strictlyDominates(source.id,join.id)) return false;
        for (var phi:join.phis) {
            var value=phi.incomingByBlock().get(first.predecessor());
            if(value==null) return false;
            for(var arm:arms) {
                var other=phi.incomingByBlock().get(arm.predecessor());
                if(other==null || value.id()!=other.id()) return false;
            }
        }
        return true;
    }

    private static Object constant(Mir.Value value,Map<Integer,Object> constants,Map<Integer,Mir.Value> copies) {
        Mir.Value next;
        while((next=copies.get(value.id()))!=null&&next.id()!=value.id())value=next;
        return constants.get(value.id());
    }
}
