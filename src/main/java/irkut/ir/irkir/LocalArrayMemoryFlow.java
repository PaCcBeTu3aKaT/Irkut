package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class LocalArrayMemoryFlow {
    private LocalArrayMemoryFlow() {}
    private static final int MAX_BLOCKS=128, MAX_ARRAYS=16, MAX_INDICES=16;

    static void run(Mir.Function fn, boolean joins) {
        if(fn.isConstructor||fn.dominatorTree==null||!fn.exceptionEdges.isEmpty()||fn.blocks.size()>MAX_BLOCKS||
            fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return;
        var constants=LocalArrayScalarization.constants(fn);
        var candidates=new ArrayList<LocalArrayScalarization.Allocation>();
        for(var b:fn.blocks)if(fn.dominatorTree.isReachable(b.id))for(var i:b.instructions) {
            var a=LocalArrayScalarization.allocation(i,b.id,constants,false);
            if(a!=null)candidates.add(a);
        }
        if(candidates.size()>MAX_ARRAYS)return;
        int[] budget = {32};
        for(var a:candidates)forward(fn,a,constants,joins,budget);
    }

    private static void forward(Mir.Function fn,LocalArrayScalarization.Allocation a,Map<Integer,Integer> constants,boolean joins,int[] budget) {
        var aliases=new HashSet<Integer>();aliases.add(a.instruction().result().id());
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks)for(var i:b.instructions)
                if(LocalArrayScalarization.alias(i,aliases)&&aliases.add(i.result().id()))changed=true;
        }while(changed);
        var accesses=new IdentityHashMap<Mir.Instr,LocalArrayScalarization.Access>();
        var indices=new HashSet<Integer>();
        var definitions=new HashMap<Integer,Integer>();
        var copies=new HashMap<Integer,Mir.Value>();
        for(var p:fn.parameters)definitions.put(p.id(),fn.entryBlockId);
        for(var b:fn.blocks) {
            for(var p:b.phis) {
                definitions.put(p.result().id(),b.id);
                if(p.incomingByBlock().values().stream().anyMatch(v->aliases.contains(v.id())))return;
            }
            var term=LocalArrayScalarization.terminalUse(b.terminator);
            if(term!=null&&aliases.contains(term.id()))return;
            for(var i:b.instructions) {
                if(i.result()!=null)definitions.put(i.result().id(),b.id);
                if(i instanceof Mir.CopyInstr c && c.result().type().isPrimitive() && c.result().type().equals(c.source().type()))copies.put(c.result().id(),c.source());
                if(IrVerifier.operandsOf(i).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                if(!fn.dominatorTree.isReachable(b.id)||!fn.dominatorTree.dominates(a.block(),b.id))return;
                if(i instanceof Mir.DebugBindInstr||LocalArrayScalarization.alias(i,aliases))continue;
                var access=LocalArrayScalarization.access(i,a,aliases,constants,false);
                if(access==null)return;
                accesses.put(i,access);
                if(access.index()>=0)indices.add(access.index());
            }
        }
        if(indices.isEmpty()||indices.size()>MAX_INDICES)return;
        var exits=new HashMap<Integer,Map<Integer,Mir.Value>>();
        for(var b:fn.blocks)exits.put(b.id,Map.of());
        int limit=fn.blocks.size()*indices.size()+1;
        do {
            changed=false;
            for(var b:fn.blocks) {
                if(!fn.dominatorTree.isReachable(b.id)||!fn.dominatorTree.dominates(a.block(),b.id))continue;
                var facts=incoming(fn,b,a,exits,definitions);
                for(var i:b.instructions)transfer(i,a,accesses,facts,copies);
                if(!facts.equals(exits.get(b.id))){exits.put(b.id,Map.copyOf(facts));changed=true;}
            }
            if(--limit<0)return;
        }while(changed);
        for(var b:fn.blocks) {
            if(!fn.dominatorTree.isReachable(b.id)||!fn.dominatorTree.dominates(a.block(),b.id))continue;
            var facts=incoming(fn,b,a,exits,definitions);
            var candidatesAtJoin=joins?joinCandidates(fn,b,a,exits,definitions,indices):new HashMap<Integer,Map<Integer,Mir.Value>>();
            var out=new ArrayList<Mir.Instr>();
            for(var i:b.instructions) {
                var access=accesses.get(i);
                var value=access==null||access.stored()!=null||access.index()<0?null:facts.get(access.index());
                if(access!=null && access.stored()==null && access.index()>=0 && value==null && budget[0]>0) {
                    var incoming=candidatesAtJoin.remove(access.index());
                    if(incoming!=null) {
                        value=new Mir.Value(fn.nextValueId++,a.type(),"$array_memory_join_"+access.index());
                        b.phis.add(new Mir.Phi(value,"$array_memory_join_"+access.index(),incoming));
                        budget[0]--;
                    }
                }
                if(value!=null && value.id()!=i.result().id())LocalArrayScalarization.copy(fn,out,i.line(),i.result(),value);
                else out.add(i);
                if(i==a.instruction() || access!=null && access.stored()!=null && access.index()==-2) candidatesAtJoin.clear();
                else if(access!=null && access.stored()!=null) candidatesAtJoin.remove(access.index());
                transfer(i,a,accesses,facts,copies);
            }
            b.instructions.clear();b.instructions.addAll(out);
        }
    }

    private static HashMap<Integer,Map<Integer,Mir.Value>> joinCandidates(Mir.Function fn,Mir.Block block,
            LocalArrayScalarization.Allocation a,Map<Integer,Map<Integer,Mir.Value>> exits,
            Map<Integer,Integer> definitions,java.util.Set<Integer> indices) {
        var result=new HashMap<Integer,Map<Integer,Mir.Value>>();
        if(block.id==a.block() || block.predecessors.size()<2 || block.predecessors.size()>8 ||
            block.predecessors.stream().anyMatch(p->!fn.dominatorTree.isReachable(p) ||
                !fn.dominatorTree.dominates(a.block(),p) || fn.dominatorTree.dominates(block.id,p))) return result;
        for(int index:indices) {
            var incoming=new java.util.LinkedHashMap<Integer,Mir.Value>();
            for(int pred:block.predecessors) {
                var value=exits.get(pred).get(index);
                if(value==null || !value.type().equals(a.type()) || !definitions.containsKey(value.id()) ||
                    !fn.dominatorTree.dominates(definitions.get(value.id()),pred)) break;
                incoming.put(pred,value);
            }
            if(incoming.size()==block.predecessors.size() && incoming.values().stream().map(Mir.Value::id).distinct().count()>1)
                result.put(index,incoming);
        }
        return result;
    }

    private static Map<Integer,Mir.Value> incoming(Mir.Function fn,Mir.Block block,LocalArrayScalarization.Allocation a,
            Map<Integer,Map<Integer,Mir.Value>> exits,Map<Integer,Integer> definitions) {
        var facts=new HashMap<Integer,Mir.Value>();
        if(block.id==a.block()||block.predecessors.isEmpty())return facts;
        boolean first=true;
        for(int p:block.predecessors) {
            var edge=exits.get(p);
            if(first){facts.putAll(edge);first=false;}
            else facts.entrySet().removeIf(e->!e.getValue().equals(edge.get(e.getKey())));
        }
        facts.entrySet().removeIf(e->{Integer d=definitions.get(e.getValue().id());return d==null||!fn.dominatorTree.strictlyDominates(d,block.id);});
        return facts;
    }

    private static void transfer(Mir.Instr i,LocalArrayScalarization.Allocation a,
            Map<Mir.Instr,LocalArrayScalarization.Access> accesses,Map<Integer,Mir.Value> facts,Map<Integer,Mir.Value> copies) {
        if(i==a.instruction()){facts.clear();return;}
        var access=accesses.get(i);
        if(access==null||access.index()==-1)return;
        if(access.index()==-2) {if(access.stored()!=null)facts.clear();return;}
        var value=access.stored()!=null?access.stored():i.result();
        while(copies.containsKey(value.id()))value=copies.get(value.id());
        facts.put(access.index(),value);
    }
}
