package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;

final class LocalArrayReadMotion {
    private LocalArrayReadMotion() {}
    private static final int MAX_BLOCKS=128, MAX_ARRAYS=16, MAX_MOVES=16;

    static void run(Mir.Function fn, boolean indexDomains, boolean countedLoops) {
        if(fn.isConstructor || fn.dominatorTree==null || fn.loopTree==null || fn.loopTree.loops().isEmpty() ||
            fn.blocks.size()>MAX_BLOCKS || !fn.exceptionEdges.isEmpty() || fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())) return;
        var constants=LocalArrayScalarization.constants(fn);
        var domains=indexDomains?ArrayIndexDomains.collect(fn,constants,countedLoops):java.util.Map.<Integer,ArrayIndexDomains.Domain>of();
        var arrays=new ArrayList<LocalArrayScalarization.Allocation>();
        var definitions=new HashMap<Integer,Integer>();
        for(var p:fn.parameters) definitions.put(p.id(),fn.entryBlockId);
        for(var b:fn.blocks) {
            for(var p:b.phis) definitions.put(p.result().id(),b.id);
            for(var i:b.instructions) {
                if(i.result()!=null) definitions.put(i.result().id(),b.id);
                var a=LocalArrayScalarization.allocation(i,b.id,constants,false);
                if(a!=null && a.length()>=0 && fn.dominatorTree.isReachable(b.id)) arrays.add(a);
            }
        }
        if(arrays.size()>MAX_ARRAYS)return;
        var loops=new ArrayList<>(fn.loopTree.loops());
        loops.sort(Comparator.comparingInt(LoopTree.NaturalLoop::depth).reversed());
        int remaining=MAX_MOVES;
        for(var a:arrays) {
            var aliases=new HashSet<Integer>();aliases.add(a.instruction().result().id());
            boolean changed;
            do {changed=false;for(var b:fn.blocks)for(var i:b.instructions)
                if(LocalArrayScalarization.alias(i,aliases)&&aliases.add(i.result().id()))changed=true;
            } while(changed);
            var accesses=new IdentityHashMap<Mir.Instr,LocalArrayScalarization.Access>();
            boolean escaped=false;
            for(var b:fn.blocks) {
                if(b.phis.stream().anyMatch(p->p.incomingByBlock().values().stream().anyMatch(v->aliases.contains(v.id())))) {escaped=true;break;}
                var term=LocalArrayScalarization.terminalUse(b.terminator);
                if(term!=null&&aliases.contains(term.id())) {escaped=true;break;}
                for(var i:b.instructions) {
                    if(IrVerifier.operandsOf(i).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                    if(i instanceof Mir.DebugBindInstr || LocalArrayScalarization.alias(i,aliases))continue;
                    var access=LocalArrayScalarization.access(i,a,aliases,constants,false);
                    if(access==null || !fn.dominatorTree.isReachable(b.id) || !fn.dominatorTree.dominates(a.block(),b.id)) {escaped=true;break;}
                    accesses.put(i,access);
                }
                if(escaped)break;
            }
            if(escaped)continue;
            for(var loop:loops) {
                var body=loop.bodyBlocks();int header=loop.headerBlock();
                if(body.contains(a.block()) || body.stream().anyMatch(id->!fn.dominatorTree.dominates(header,id)))continue;
                var incoming=fn.blocks.get(header).predecessors.stream().filter(id->!body.contains(id)).toList();
                if(incoming.size()!=1)continue;
                var pre=fn.blocks.get(incoming.getFirst());
                if(!(pre.terminator instanceof Mir.JumpTerm j) || j.targetBlockId()!=header || !fn.dominatorTree.strictlyDominates(pre.id,header) ||
                    !fn.dominatorTree.dominates(a.block(),pre.id))continue;
                boolean unknownWrite=false;
                var written=new ArrayList<ArrayIndexDomains.Domain>();
                for(int id:body)for(var i:fn.blocks.get(id).instructions) {
                    var acc=accesses.get(i);
                    if(acc!=null && acc.stored()!=null) {
                        var range=ArrayIndexDomains.proven(i,acc,a,domains);
                        if(range==null)unknownWrite=true;else written.add(range);
                    }
                }
                for(int id:body.stream().sorted().toList()) {
                    var block=fn.blocks.get(id);
                    var it=block.instructions.iterator();
                    while(it.hasNext() && remaining>0) {
                        var i=it.next();var access=accesses.get(i);
                        var range=access==null?null:ArrayIndexDomains.proven(i,access,a,domains);
                        if(access==null || access.stored()!=null || !(i instanceof Mir.CallInstr c) || c.result()==null ||
                            (access.index()!=-1 && (range==null || unknownWrite || written.stream().anyMatch(range::overlaps))) ||
                            c.arguments().stream().anyMatch(v->!definitions.containsKey(v.id()) ||
                                body.contains(definitions.get(v.id())) || !fn.dominatorTree.dominates(definitions.get(v.id()),pre.id))) continue;
                        var moved=new Mir.CallInstr(c.line(),c.result(),c.targetOwner(),c.targetName(),a.instruction().result(),
                            c.arguments(),c.isVirtual(),c.irkutTarget(),c.invocationPlan(),c.javaMethod(),c.rawCall(),c.rawMethodCall());
                        it.remove();pre.instructions.add(moved);accesses.put(moved,access);definitions.put(c.result().id(),pre.id);remaining--;
                    }
                    if(remaining==0)return;
                }
            }
        }
    }
}
