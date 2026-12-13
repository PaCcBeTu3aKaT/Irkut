package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class LocalArrayScalarization {
    private LocalArrayScalarization() {}
    private static final String OWNER = "иркут/коллекции/Массив";
    private static final int MAX_LENGTH = 8, MAX_PHIS = 96, MAX_ALLOCATIONS = 16;
    record Allocation(Mir.Instr instruction, int block, int length, IrType type) {}
    record Access(int index, Mir.Value stored) {}

    static void run(Mir.Function fn) {
        if (fn.isConstructor || fn.dominatorTree == null || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b -> !b.exceptionalSuccessors.isEmpty())) return;
        var constants=constants(fn);
        var allocations = new ArrayList<Allocation>();
        for (var b : fn.blocks) if(fn.dominatorTree.isReachable(b.id)) for(var i:b.instructions) {
            var a=allocation(i,b.id,constants,true);
            if(a!=null) allocations.add(a);
        }
        int budget=MAX_PHIS, count=0;
        for(var a:allocations) {
            if(count>=MAX_ALLOCATIONS)break;
            int cost=scalarize(fn,a,constants,budget);
            if(cost>=0){budget-=cost;count++;}
        }
    }

    static Map<Integer,Integer> constants(Mir.Function fn) {
        var constants = new HashMap<Integer,Integer>();
        for (var b : fn.blocks) for (var i : b.instructions)
            if (i instanceof Mir.ConstInstr c && c.result().type().equals(IrType.INT) && c.literal() instanceof Number n)
                constants.put(c.result().id(), n.intValue());
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks) for(var i:b.instructions)
                if(i instanceof Mir.CopyInstr c && c.result().type().equals(IrType.INT) && constants.containsKey(c.source().id()) && !constants.containsKey(c.result().id())) {
                    constants.put(c.result().id(),constants.get(c.source().id())); changed=true;
                }
        } while(changed);
        return constants;
    }
    static Allocation allocation(Mir.Instr ins,int block,Map<Integer,Integer> constants,boolean smallOnly) {
        if(ins.result()==null || !OWNER.replace('/','.').equals(ins.result().type().className()) || ins.result().type().nullable())return null;
        String signature; Mir.Value length;
        if(ins instanceof Mir.NewArrayInstr a && a.rawList()!=null && a.rawList().genericType!=null && a.rawList().genericType.startsWith("Массив<")) {
            signature=a.rawList().genericType;length=a.length();
        } else if(ins instanceof Mir.NewObjectInstr a && a.rawNewObj()!=null && a.rawNewObj().javaConstructor!=null && a.rawNewObj().binaryConstructorPlan==null &&
            OWNER.equals(a.rawNewObj().javaConstructor.owner()) && "(I)V".equals(a.rawNewObj().javaConstructor.descriptor()) &&
            !a.rawNewObj().javaConstructor.expandedVarargs() && a.arguments().size()==1) {
            signature=a.rawNewObj().genericType;length=a.arguments().getFirst();
        } else return null;
        int kind=PrimitiveCollectionTypes.kind(signature,"Массив");
        Integer n=constants.get(length.id());
        if(kind==0 || !length.type().equals(IrType.INT) || smallOnly && (n==null || n<0 || n>MAX_LENGTH))return null;
        return new Allocation(ins,block,n==null?-1:n,PrimitiveCollectionTypes.type(kind));
    }
    static boolean alias(Mir.Instr i,Set<Integer> aliases) {
        return i instanceof Mir.CopyInstr c && c.result().type().equals(c.source().type()) && aliases.contains(c.source().id());
    }
    static Access access(Mir.Instr ins,Allocation a,Set<Integer> aliases,Map<Integer,Integer> constants,boolean boundedOnly) {
        Mir.Value idx, stored=null;
        if(ins instanceof Mir.ArrayStoreInstr s && aliases.contains(s.array().id()) && s.javaComponent()==null &&
            PrimitiveCollectionTypes.kind(s.genericSignature(),"Массив")!=0 &&
            PrimitiveCollectionTypes.type(PrimitiveCollectionTypes.kind(s.genericSignature(),"Массив")).equals(a.type) && s.value().type().equals(a.type)) {
            idx=s.index();stored=s.value();
        } else if(ins instanceof Mir.CallInstr c && c.receiver()!=null && aliases.contains(c.receiver().id()) &&
            OWNER.equals(c.targetOwner()) && c.isVirtual() && c.irkutTarget()==null && c.rawCall()==null && c.invocationPlan()==null) {
            boolean get=false,set=false;
            String suffix=MemoryIterationPlan.suffix(a.type);
            if(c.javaMethod()==null && c.rawMethodCall()==null) {
                get=c.targetName().equals("получить_"+suffix+"$irk$bounded");
                set=c.targetName().equals("установить_"+suffix+"$irk$bounded");
            } else if(c.javaMethod()!=null && c.rawMethodCall()!=null && !c.rawMethodCall().safe && c.rawMethodCall().binaryMethodPlan==null) {
                var m=c.javaMethod();
                if(!OWNER.equals(m.owner()) || m.isStatic() || m.isInterface() || !m.name().equals(c.targetName()))return null;
                if(m.name().equals("размер") && m.descriptor().equals("()I") && c.arguments().isEmpty() && c.result()!=null && c.result().type().equals(IrType.INT))
                    return new Access(-1,null);
                int kind=PrimitiveCollectionTypes.kind(c.rawMethodCall().object.genericType,"Массив");
                if(kind==0 || !PrimitiveCollectionTypes.type(kind).equals(a.type))return null;
                get=m.name().equals("получить") && m.descriptor().equals("(I)Ljava/lang/Object;");
                set=m.name().equals("установить") && m.descriptor().equals("(ILjava/lang/Object;)V");
            }
            if(get && c.arguments().size()==1 && c.result()!=null && c.result().type().equals(a.type))idx=c.arguments().getFirst();
            else if(set && c.arguments().size()==2 && c.result()==null && c.arguments().getLast().type().equals(a.type)) {
                idx=c.arguments().getFirst();stored=c.arguments().getLast();
            } else return null;
        } else return null;
        Integer index=constants.get(idx.id());
        if(!idx.type().equals(IrType.INT))return null;
        if(index==null||index<0||a.length>=0&&index>=a.length)return boundedOnly?null:new Access(-2,stored);
        return new Access(index,stored);
    }
    static Mir.Value terminalUse(Mir.Terminator term) {
        return switch(term) {case Mir.BranchTerm b->b.condition();case Mir.SwitchTerm s->s.selector();case Mir.ReturnTerm r->r.value();case Mir.ThrowTerm t->t.exception();default->null;};
    }
    private static Object zero(IrType type) {
        return switch(type.kind()) {case BOOL->false;case LONG->0L;case FLOAT->0.0f;case DOUBLE->0.0;default->0;};
    }
    static void copy(Mir.Function fn, List<Mir.Instr> out,int line,Mir.Value result,Mir.Value value) {
        var type=result.type();
        if(type.equals(IrType.BYTE)||type.equals(IrType.SHORT)||type.equals(IrType.CHAR)) {
            var wide=new Mir.Value(fn.nextValueId++,IrType.INT,"$array_scalar_wide");
            out.add(new Mir.ConvertInstr(line,wide,value,IrType.INT,false));
            out.add(new Mir.ConvertInstr(line,result,wide,type,false));
        } else if(type.equals(IrType.BOOL)) {
            var one=new Mir.Value(fn.nextValueId++,IrType.BOOL,"$array_scalar_true");
            out.add(new Mir.ConstInstr(line,one,true));
            out.add(new Mir.BinaryInstr(line,result,"&",value,one));
        } else out.add(new Mir.CopyInstr(line,result,value));
    }
    static int scalarize(Mir.Function fn,Allocation a,Map<Integer,Integer> constants,int budget) {
        var aliases=new HashSet<Integer>();aliases.add(a.instruction.result().id());
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks)for(var i:b.instructions)if(alias(i,aliases)&&aliases.add(i.result().id()))changed=true;
        }while(changed);
        var accesses=new IdentityHashMap<Mir.Instr,Access>();
        var needed=new HashSet<Integer>();needed.add(a.block);
        for(var b:fn.blocks) {
            for(var p:b.phis)if(p.incomingByBlock().values().stream().anyMatch(v->aliases.contains(v.id())))return -1;
            var term=terminalUse(b.terminator);if(term!=null&&aliases.contains(term.id()))return -1;
            for(var i:b.instructions) {
                if(IrVerifier.operandsOf(i).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                if(!fn.dominatorTree.isReachable(b.id)||!fn.dominatorTree.dominates(a.block,b.id))return -1;
                if(i instanceof Mir.DebugBindInstr || alias(i,aliases))continue;
                var acc=access(i,a,aliases,constants,true);
                if(acc==null)return -1;
                accesses.put(i,acc);needed.add(b.id);
            }
        }
        var queue=new ArrayDeque<>(needed);
        while(!queue.isEmpty()) {
            int id=queue.removeFirst();if(id==a.block)continue;
            for(int pred:fn.blocks.get(id).predecessors) {
                if(!fn.dominatorTree.isReachable(pred)||!fn.dominatorTree.dominates(a.block,pred))return -1;
                if(needed.add(pred))queue.add(pred);
            }
        }
        if(needed.size()>32)return -1;
        var placements=new ArrayList<Set<Integer>>();
        int cost=0;
        for(int slot=0;slot<a.length;slot++) {
            var definitions=new java.util.TreeSet<Integer>();definitions.add(a.block);
            for(var b:fn.blocks)for(var i:b.instructions) {
                var acc=accesses.get(i);
                if(acc!=null&&acc.index==slot&&acc.stored!=null)definitions.add(b.id);
            }
            var phiBlocks=new java.util.TreeSet<Integer>();
            var pending=new ArrayDeque<>(definitions);
            while(!pending.isEmpty())for(int frontier:fn.dominatorTree.dominanceFrontier(pending.removeFirst()))
                if(frontier!=a.block&&needed.contains(frontier)&&phiBlocks.add(frontier)&&!definitions.contains(frontier))pending.add(frontier);
            placements.add(phiBlocks);cost+=phiBlocks.size();
        }
        if(cost>budget)return -1;
        var entry=new HashMap<Integer,Map<Integer,Mir.Value>>();
        var exit=new HashMap<Integer,List<Mir.Value>>();
        for(int i=0;i<a.length;i++)for(int id:placements.get(i))
            entry.computeIfAbsent(id,k->new LinkedHashMap<>()).put(i,new Mir.Value(fn.nextValueId++,a.type,"$array_scalar_"+i));
        var traversal=new ArrayDeque<Integer>();traversal.push(a.block);
        while(!traversal.isEmpty()) {
            var b=fn.blocks.get(traversal.pop());
            var current=b.id==a.block?new ArrayList<Mir.Value>():new ArrayList<>(exit.get(fn.dominatorTree.immediateDominator(b.id)));
            entry.getOrDefault(b.id,Map.of()).forEach(current::set);
            var out=new ArrayList<Mir.Instr>();
            for(var i:b.instructions) {
                if(i==a.instruction) {
                    if(a.length>0) {
                        var initial=new Mir.Value(fn.nextValueId++,a.type,"$array_scalar_zero");
                        out.add(new Mir.ConstInstr(i.line(),initial,zero(a.type)));
                        for(int k=0;k<a.length;k++)current.add(initial);
                    }
                } else if(alias(i,aliases)) {
                    continue;
                } else if(i instanceof Mir.DebugBindInstr d && d.value()!=null && aliases.contains(d.value().id())) {
                    out.add(new Mir.DebugBindInstr(d.line(),d.local(),null));
                } else if(accesses.containsKey(i)) {
                    var acc=accesses.get(i);
                    if(acc.index==-1)out.add(new Mir.ConstInstr(i.line(),i.result(),a.length));
                    else if(acc.stored!=null)current.set(acc.index,acc.stored);
                    else copy(fn,out,i.line(),i.result(),current.get(acc.index));
                } else out.add(i);
            }
            exit.put(b.id,current);
            b.instructions.clear();b.instructions.addAll(out);
            for(int child:fn.dominatorTree.children(b.id))if(needed.contains(child))traversal.push(child);
        }
        // Debug-only aliases can occur outside the backwards-closed access region.
        for(var b:fn.blocks)if(!needed.contains(b.id)) {
            var out=new ArrayList<Mir.Instr>();
            for(var i:b.instructions) {
                if(alias(i,aliases))continue;
                if(i instanceof Mir.DebugBindInstr d&&d.value()!=null&&aliases.contains(d.value().id()))out.add(new Mir.DebugBindInstr(d.line(),d.local(),null));
                else out.add(i);
            }
            b.instructions.clear();b.instructions.addAll(out);
        }
        for(var b:fn.blocks)for(var e:entry.getOrDefault(b.id,Map.of()).entrySet()) {
            int i=e.getKey();
            var incoming=new LinkedHashMap<Integer,Mir.Value>();
            for(int pred:b.predecessors)incoming.put(pred,exit.get(pred).get(i));
            b.phis.add(new Mir.Phi(e.getValue(),"$array_scalar_"+i,incoming));
        }
        return cost;
    }
}
