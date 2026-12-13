package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HeapEscapeAnalysis {
    private HeapEscapeAnalysis() {}
    interface Resolver { Mir.Function exactTarget(Mir.Function caller, Mir.CallInstr call); }
    private record Flow(Mir.Function target,int parameter,BitSet origins) {}
    private record Local(BitSet escaped,List<Flow> flows) {}

    static Map<Mir.Function,List<Integer>> analyze(Mir.Module module,Resolver resolver,Map<String,Hir.ClassDecl> classes) {
        var locals=new IdentityHashMap<Mir.Function,Local>();
        var summaries=new IdentityHashMap<Mir.Function,BitSet>();
        var callers=new IdentityHashMap<Mir.Function,Set<Mir.Function>>();
        for(var fn:module.functions()) {
            var local=local(fn,resolver,classes);locals.put(fn,local);summaries.put(fn,(BitSet)local.escaped.clone());
            for(var flow:local.flows)callers.computeIfAbsent(flow.target,k->new LinkedHashSet<>()).add(fn);
        }
        var work=new ArrayDeque<>(module.functions());
        var queued=java.util.Collections.newSetFromMap(new IdentityHashMap<Mir.Function,Boolean>());queued.addAll(module.functions());
        while(!work.isEmpty()) {
            var fn=work.removeFirst();queued.remove(fn);var result=(BitSet)locals.get(fn).escaped.clone();
            for(var flow:locals.get(fn).flows)if(summaries.get(flow.target).get(flow.parameter))result.or(flow.origins);
            if(!result.equals(summaries.get(fn))) {
                summaries.put(fn,result);
                for(var caller:callers.getOrDefault(fn,Set.of()))if(queued.add(caller))work.addLast(caller);
            }
        }
        var out=new IdentityHashMap<Mir.Function,List<Integer>>();
        for(var fn:module.functions()) {
            var result=new ArrayList<Integer>();
            for(int i=0;i<fn.parameters.size();i++)if(fn.parameters.get(i).type().isReference()&&!summaries.get(fn).get(i))result.add(i);
            out.put(fn,List.copyOf(result));
        }
        return out;
    }
    private static boolean reachable(Mir.Function fn,Mir.Block block) {return fn.dominatorTree==null||fn.dominatorTree.isReachable(block.id);}
    private static boolean alias(Mir.Instr ins) {
        return ins instanceof Mir.CopyInstr c&&c.result().type().isReference()&&c.source().type().isReference()
            ||ins instanceof Mir.ConvertInstr cv&&!cv.numericCast()&&cv.source().type().isReference()&&cv.result().type().isReference()
                &&(cv.targetType().equals(IrType.OBJECT)||cv.source().type().equals(cv.targetType()))
            ||ins instanceof Mir.CheckNotNullInstr cn&&cn.source().type().isReference()&&cn.result().type().isReference();
    }
    private static boolean merge(Map<Integer,BitSet> origins,Mir.Value result,List<Mir.Value> inputs) {
        if(!result.type().isReference())return false;
        var next=new BitSet();for(var input:inputs)if(input!=null)next.or(origins.getOrDefault(input.id(),new BitSet()));
        if(next.isEmpty())return false;
        var old=origins.computeIfAbsent(result.id(),k->new BitSet());int before=old.cardinality();old.or(next);return before!=old.cardinality();
    }
    private static boolean safeFieldRead(Mir.FieldLoadInstr f,Map<String,Hir.ClassDecl> classes) {
        if(f.isStatic()||f.receiver()==null||!f.result().type().isPrimitive()||f.fieldSymbol()==null||f.javaField()!=null)return false;
        if(!f.fieldSymbol().property)return true;
        var cls=classes.get(f.fieldSymbol().ownerClass);
        return cls!=null&&cls.isFinal()&&!f.fieldSymbol().syntax.computed();
    }
    private static Local local(Mir.Function fn,Resolver resolver,Map<String,Hir.ClassDecl> classes) {
        var origins=new HashMap<Integer,BitSet>();
        for(int i=0;i<fn.parameters.size();i++)if(fn.parameters.get(i).type().isReference()) {
            var bit=new BitSet();bit.set(i);origins.put(fn.parameters.get(i).id(),bit);
        }
        boolean changed;
        do {
            changed=false;
            for(var block:fn.blocks)if(reachable(fn,block)) {
                for(var phi:block.phis)changed|=merge(origins,phi.result(),List.copyOf(phi.incomingByBlock().values()));
                for(var ins:block.instructions)if(alias(ins))changed|=merge(origins,ins.result(),IrVerifier.operandsOf(ins));
            }
        }while(changed);
        var escaped=new BitSet();var flows=new ArrayList<Flow>();
        java.util.function.Consumer<Mir.Value> mark=v->{if(v!=null){var bits=origins.get(v.id());if(bits!=null)escaped.or(bits);}};
        for(var block:fn.blocks)if(reachable(fn,block)) {
            for(var ins:block.instructions) {
                if(alias(ins)||ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr||ins instanceof Mir.InstanceOfInstr
                    ||ins instanceof Mir.FieldLoadInstr f&&safeFieldRead(f,classes)
                    ||ins instanceof Mir.BinaryInstr b&&(b.operator().equals("===")||b.operator().equals("!=="))&&b.left().type().isReference()&&b.right().type().isReference())continue;
                if(ins instanceof Mir.CallInstr call) {
                    var target=resolver.exactTarget(fn,call);var actual=target==null?null:actuals(call,target);
                    if(actual!=null) {
                        for(int i=0;i<actual.size();i++) {
                            var bits=origins.get(actual.get(i).id());if(bits!=null&&!bits.isEmpty())flows.add(new Flow(target,i,(BitSet)bits.clone()));
                        }
                        continue;
                    }
                }
                IrVerifier.operandsOf(ins).forEach(mark);
            }
            switch(block.terminator) {
                case Mir.ReturnTerm r -> mark.accept(r.value());
                case Mir.ThrowTerm t -> mark.accept(t.exception());
                case Mir.BranchTerm b -> mark.accept(b.condition());
                case Mir.SwitchTerm s -> mark.accept(s.selector());
                default -> {}
            }
        }
        return new Local(escaped,List.copyOf(flows));
    }
    private static List<Mir.Value> actuals(Mir.CallInstr call,Mir.Function target) {
        if(target.isConstructor||target.isStatic!=(call.receiver()==null)||call.invocationPlan()!=null&&call.invocationPlan().hasOmissions())return null;
        int offset=target.isStatic?0:1;
        if(target.parameters.size()!=call.arguments().size()+offset)return null;
        var values=new ArrayList<Mir.Value>();var seen=new java.util.HashSet<Integer>();
        if(offset==1)values.add(call.receiver());
        for(int i=0;i<call.arguments().size();i++) {
            int at=call.invocationPlan()==null?i:call.invocationPlan().argumentForParameter(i);
            if(at<0||at>=call.arguments().size()||!seen.add(at))return null;
            var arg=call.arguments().get(at);var formal=target.parameters.get(i+offset).type();
            if(!(arg.type().equals(formal)||arg.type().isReference()&&formal.isReference()))return null;
            values.add(arg);
        }
        return values;
    }
}
