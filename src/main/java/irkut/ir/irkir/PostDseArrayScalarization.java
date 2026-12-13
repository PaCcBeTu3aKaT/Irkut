package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

final class PostDseArrayScalarization {
    private static final int MAX_LENGTH=64, MAX_SLOTS=8, MAX_CASES=8, MAX_CANDIDATES=16;
    private PostDseArrayScalarization() {}

    static Mir.Function run(Mir.Function fn, boolean domainsEnabled, boolean countedLoops) {
        if (fn.isConstructor || fn.dominatorTree==null || fn.blocks.size()>128 || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())) return fn;
        var ids=new ArrayList<Integer>();
        var constants=LocalArrayScalarization.constants(fn);
        for(var b:fn.blocks) if(fn.dominatorTree.isReachable(b.id)) for(var i:b.instructions) {
            var a=LocalArrayScalarization.allocation(i,b.id,constants,false);
            if(a!=null && a.length()>=0 && a.length()<=MAX_LENGTH) ids.add(i.result().id());
        }
        if(ids.size()>MAX_CANDIDATES)return fn;
        for(int id:ids) fn=attempt(fn,id,domainsEnabled,countedLoops);
        return fn;
    }

    private static Mir.Function attempt(Mir.Function fn,int id,boolean domainsEnabled, boolean countedLoops) {
        var constants=LocalArrayScalarization.constants(fn);
        LocalArrayScalarization.Allocation allocation=null;
        for(var b:fn.blocks) for(var i:b.instructions) if(i.result()!=null && i.result().id()==id)
            allocation=LocalArrayScalarization.allocation(i,b.id,constants,false);
        if(allocation==null)return fn;
        var a=allocation;
        var aliases=new HashSet<Integer>();aliases.add(id);
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks) for(var i:b.instructions)
                if(LocalArrayScalarization.alias(i,aliases)&&aliases.add(i.result().id()))changed=true;
        }while(changed);
        var domains=domainsEnabled?ArrayIndexDomains.collect(fn,constants,countedLoops):Map.<Integer,ArrayIndexDomains.Domain>of();
        var dynamic=new IdentityHashMap<Mir.Instr,ArrayIndexDomains.Domain>();
        var slots=new HashSet<Integer>();int cases=0;
        for(var b:fn.blocks) {
            for(var p:b.phis)if(p.incomingByBlock().values().stream().anyMatch(v->aliases.contains(v.id())))return fn;
            var t=LocalArrayScalarization.terminalUse(b.terminator);if(t!=null&&aliases.contains(t.id()))return fn;
            for(var i:b.instructions) {
                if(IrVerifier.operandsOf(i).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                if(!fn.dominatorTree.isReachable(b.id)||!fn.dominatorTree.dominates(a.block(),b.id))return fn;
                if(i instanceof Mir.DebugBindInstr || LocalArrayScalarization.alias(i,aliases))continue;
                var access=LocalArrayScalarization.access(i,a,aliases,constants,false);
                if(access==null)return fn;
                if(access.index()==-1)continue;
                var domain=ArrayIndexDomains.proven(i,access,a,domains);
                if(domain==null||domain.width()>MAX_SLOTS)return fn;
                for(int k=domain.lo();k<=domain.hi();k++)slots.add(k);
                if(slots.size()>MAX_SLOTS)return fn;
                if(access.index()==-2) {
                    if(!domainsEnabled||domain.width()>4)return fn;
                    if(access.stored()!=null && fn.loopTree!=null && fn.loopTree.loops().stream().anyMatch(l->l.bodyBlocks().contains(b.id)))return fn;
                    dynamic.put(i,domain);cases+=(int)domain.width();if(cases>MAX_CASES||dynamic.size()>2)return fn;
                }
            }
        }
        if(fn.blocks.size()+cases+dynamic.size()>128)return fn;
        var blocks=new ArrayList<Mir.Block>();var layout=new ArrayList<Integer>();
        for(var b:fn.blocks){blocks.add(ControlFlowRewrite.copy(b,x->x));layout.add(b.id);}
        int next=fn.nextValueId;
        for(int at=0;at<blocks.size();at++) {
            var b=blocks.get(at);
            for(int j=0;j<b.instructions.size();j++) {
                var ins=b.instructions.get(j);var d=dynamic.get(ins);if(d==null)continue;
                var selector=ins instanceof Mir.ArrayStoreInstr s?s.index():((Mir.CallInstr)ins).arguments().getFirst();
                int start=blocks.size(),join=start+(int)d.width();
                var scope=new LinkedHashSet<>(b.debugScopeAtEntry);
                for(int k=0;k<j;k++)if(b.instructions.get(k) instanceof Mir.DebugScopeInstr ds){if(ds.enter())scope.add(ds.local());else scope.remove(ds.local());}
                var tail=new Mir.Block(join,"array.scalar.continuation");tail.debugScopeAtEntry.addAll(scope);
                tail.instructions.addAll(b.instructions.subList(j+1,b.instructions.size()));tail.terminator=b.terminator;
                for(int succ:tail.terminator.successorIds().stream().distinct().toList()) {
                    var dst=blocks.get(succ);
                    for(int k=0;k<dst.phis.size();k++) {
                        var phi=dst.phis.get(k);var incoming=new LinkedHashMap<>(phi.incomingByBlock());
                        var v=incoming.remove(b.id);if(v!=null)incoming.put(join,v);
                        dst.phis.set(k,new Mir.Phi(phi.result(),phi.variableName(),incoming));
                    }
                }
                var branches=new ArrayList<Mir.SwitchCase>();var values=new LinkedHashMap<Integer,Mir.Value>();
                for(int k=d.lo();k<=d.hi();k++) {
                    int bid=start+k-d.lo();var arm=new Mir.Block(bid,"array.scalar.index."+k);arm.debugScopeAtEntry.addAll(scope);
                    var index=new Mir.Value(next++,IrType.INT,"$scalar_index");arm.instructions.add(new Mir.ConstInstr(ins.line(),index,k));
                    Mir.Value result=ins.result()==null?null:new Mir.Value(next++,ins.result().type(),"$scalar_element");
                    if(ins instanceof Mir.ArrayStoreInstr s)arm.instructions.add(new Mir.ArrayStoreInstr(s.line(),s.array(),index,s.value(),s.javaComponent(),s.genericSignature()));
                    else {var c=(Mir.CallInstr)ins;var args=new ArrayList<>(c.arguments());args.set(0,index);
                        arm.instructions.add(new Mir.CallInstr(c.line(),result,c.targetOwner(),c.targetName(),c.receiver(),args,c.isVirtual(),c.irkutTarget(),c.invocationPlan(),c.javaMethod(),c.rawCall(),c.rawMethodCall()));}
                    if(result!=null)values.put(bid,result);
                    arm.terminator=new Mir.JumpTerm(ins.line(),join);blocks.add(arm);
                    if(k<d.hi())branches.add(new Mir.SwitchCase(k,bid));
                }
                if(ins.result()!=null)tail.phis.add(new Mir.Phi(ins.result(),"$scalar_element",values));
                blocks.add(tail);b.instructions.subList(j,b.instructions.size()).clear();
                if(d.width()==1)b.terminator=new Mir.JumpTerm(ins.line(),start);
                else if(d.width()==2) {
                    var key=new Mir.Value(next++,IrType.INT,"$scalar_key");var eq=new Mir.Value(next++,IrType.BOOL,"$scalar_match");
                    b.instructions.add(new Mir.ConstInstr(ins.line(),key,d.lo()));b.instructions.add(new Mir.BinaryInstr(ins.line(),eq,"==",selector,key));
                    b.terminator=new Mir.BranchTerm(ins.line(),eq,start,start+1);
                } else b.terminator=new Mir.SwitchTerm(ins.line(),selector,join-1,branches,true);
                int pos=layout.indexOf(b.id)+1;for(int k=start;k<=join;k++)layout.add(pos++,k);
                break;
            }
        }
        int[] renumber=new int[blocks.size()];for(int i=0;i<layout.size();i++)renumber[layout.get(i)]=i;
        var ordered=new ArrayList<Mir.Block>();for(int bid:layout)ordered.add(ControlFlowRewrite.copy(blocks.get(bid),x->renumber[x]));
        var candidate=ControlFlowRewrite.rebuild(fn,fn.parameters,ordered,renumber[fn.entryBlockId],next);
        var expandedConstants=LocalArrayScalarization.constants(candidate);
        LocalArrayScalarization.Allocation expanded=null;
        for(var b:candidate.blocks)for(var i:b.instructions)if(i.result()!=null&&i.result().id()==id)
            expanded=LocalArrayScalarization.allocation(i,b.id,expandedConstants,false);
        if(expanded==null||LocalArrayScalarization.scalarize(candidate,expanded,expandedConstants,96)<0)return fn;
        return IrVerifier.verifyFunction(candidate).isEmpty()?candidate:fn;
    }
}
