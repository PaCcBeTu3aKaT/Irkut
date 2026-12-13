package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MutualTailRecursion {
    private static final int MAX_FUNCTIONS=512, MAX_GROUP=4, MAX_BLOCKS=64, MAX_COST=192, MAX_VALUES=1024;
    private MutualTailRecursion() {}
    private record Tail(int index, Mir.Function target, List<Mir.Value> arguments,TailDefaultArguments.Prepared prepared) {}
    private record Body(Mir.Function fn, List<Mir.Block> blocks, Map<Integer,Tail> tails,int next) {}
    private record Bank(List<IrType> types,Map<Mir.Function,List<Integer>> slots) {}
    private record Clone(Body body, Map<Integer,Integer> ids, Map<Integer,Mir.Value> values) {}

    public static Mir.Module run(Mir.Module module,Hir.Module hir,boolean members,boolean defaults,boolean effects,boolean shared,boolean computed,boolean memory,boolean rich,boolean genericOwners,boolean largeGroups,boolean cfg,boolean nullableBank,boolean debugBindings,boolean referenceDefaults,boolean protectedGroups,boolean localCalls,boolean transitiveCalls,boolean referenceCalls,boolean arrayWrites,boolean genericAlpha,boolean dispatchCost,boolean coalesce) {
        var leaves=localCalls?TailScalarCalls.analyze(module,transitiveCalls,referenceCalls&&referenceDefaults,arrayWrites):Set.<SemanticAnalyzer.FunctionSymbol>of();
        var owners=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Hir.ClassDecl>();
        for(var cls:hir.classes())for(var method:cls.methods())if(method.symbol()!=null)owners.put(method.symbol(),cls);
        if(module.functions().size()>MAX_FUNCTIONS)return module;
        var primary=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.name.equals(fn.hirSource.symbol().syntax.name)&&!fn.isConstructor)
            primary.put(fn.hirSource.symbol(),fn);
        var edges=new IdentityHashMap<Mir.Function,Set<Mir.Function>>();
        var reverse=new IdentityHashMap<Mir.Function,Set<Mir.Function>>();
        for(var fn:module.functions()){edges.put(fn,new LinkedHashSet<>());reverse.put(fn,new LinkedHashSet<>());}
        for(var fn:module.functions())for(var b:fn.blocks) {
            if(fn.dominatorTree==null||!fn.dominatorTree.isReachable(b.id))continue;
            for(var i:b.instructions)if(i instanceof Mir.CallInstr c) {
                var target=primary.get(c.irkutTarget());if(target!=null){edges.get(fn).add(target);reverse.get(target).add(fn);}
            }
        }
        var done=new HashSet<Mir.Function>();var rewritten=new IdentityHashMap<Mir.Function,Mir.Function>();
        var helpers=new ArrayList<Mir.Function>();
        for(var fn:module.functions()) {
            if(done.contains(fn))continue;
            var component=reachable(fn,edges);component.retainAll(reachable(fn,reverse));done.addAll(component);
            if(component.size()<2||component.size()>(largeGroups&&shared?8:MAX_GROUP))continue;
            var group=module.functions().stream().filter(component::contains).toList();
            var bodies=new ArrayList<Body>();int blocks=0,cost=0,values=0;boolean valid=true;
            for(var member:group) {
                var body=inspect(member,fn,component,primary,owners,members,defaults,effects,computed,memory,rich,genericOwners,largeGroups,cfg,referenceDefaults,protectedGroups,genericAlpha,leaves);if(body==null){valid=false;break;}
                bodies.add(body);blocks+=body.blocks().size();values+=body.next();cost+=member.parameters.size();
                for(var t:body.tails().values()){cost+=t.prepared().cost();blocks+=t.prepared().extraBlocks();}
                for(var b:body.blocks())cost+=b.phis.size()+b.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr)).count()+1;
            }
            boolean large=group.size()>MAX_GROUP;
            if(!valid||blocks>(large?128:MAX_BLOCKS)||cost>(large?384:MAX_COST)||values>(large?2048:MAX_VALUES))continue;
            var trial=new IdentityHashMap<Mir.Function,Mir.Function>();
            Bank bank=shared?bank(group,nullableBank):null;
            if(bank!=null && cost*(group.size()-1)>group.size()*(bank.types().size()+4)+group.size()+1) {
                String helperName="$irk$tail$"+module.functions().indexOf(group.getFirst());
                String owner=fn.ownerClass==null?module.entryInternalName():owners.get(fn.hirSource.symbol()).internalName();
                var helper=expand(group.getFirst(),bodies,helperName,bank,debugBindings);
                if(helper!=null) {
                    for(int i=0;i<group.size();i++) {
                        var member=group.get(i);var wrapper=wrapper(member,owner,helperName,i,bank);
                        if(!IrVerifier.verifyFunction(wrapper).isEmpty()){trial.clear();break;}
                        trial.put(member,wrapper);
                    }
                    if(trial.size()==group.size()) {
                        if(dispatchCost&&!large) {
                            var alternatives=new IdentityHashMap<Mir.Function,Mir.Function>();
                            for(var member:group) {
                                var alternative=expand(member,bodies,null,null,debugBindings);
                                if(alternative==null)break;
                                alternatives.put(member,alternative);
                            }
                            if(alternatives.size()==group.size()) {
                                long sharedCost=TailDispatchCost.estimate(helper,coalesce),cloneCost=0;
                                for(var member:group) {
                                    sharedCost+=TailDispatchCost.estimate(trial.get(member),coalesce);
                                    cloneCost+=TailDispatchCost.estimate(alternatives.get(member),coalesce);
                                }
                                if(sharedCost>=cloneCost) {rewritten.putAll(alternatives);continue;}
                            }
                        }
                        rewritten.putAll(trial);helpers.add(helper);continue;
                    }
                }
                trial.clear();
            }
            if(large)continue;
            for(var member:group) {
                var replacement=expand(member,bodies,null,null,debugBindings);if(replacement==null){valid=false;break;}
                trial.put(member,replacement);
            }
            if(valid)rewritten.putAll(trial);
        }
        var all=new ArrayList<>(module.functions().stream().map(f->rewritten.getOrDefault(f,f)).toList());all.addAll(helpers);
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(all));
    }

    private static Set<Mir.Function> reachable(Mir.Function start,Map<Mir.Function,Set<Mir.Function>> edges) {
        var result=new LinkedHashSet<Mir.Function>();var queue=new ArrayDeque<Mir.Function>();queue.add(start);
        while(!queue.isEmpty()){var fn=queue.removeFirst();if(result.add(fn))queue.addAll(edges.get(fn));}
        return result;
    }

    private static boolean supportedType(IrType type) {return type.isPrimitive()||type.isReference();}
    private static boolean supported(Mir.Instr ins,boolean effects,boolean memory,boolean referenceDefaults) {
        if(referenceDefaults&&ins instanceof Mir.ConvertInstr c&&!c.numericCast()&&c.targetType().equals(c.result().type())&&c.targetType().nullable()&&c.targetType().isReference()) {
            var from=c.source().type();
            if(from.equals(IrType.NULL)||from.isReference()&&from.asNullable().equals(c.targetType()))return true;
            if(effects&&memory&&from.isPrimitive()&&from.asNullable().equals(c.targetType()))return true;
        }
        if(effects&&(ins instanceof Mir.PrintInstr||ins instanceof Mir.CheckNotNullInstr))return true;
        if(referenceDefaults&&ins instanceof Mir.BinaryInstr b&&b.result().type().equals(IrType.BOOL)&&b.left().type().isReference()&&b.right().type().isReference()&&Set.of("===","!==").contains(b.operator()))return true;
        if(referenceDefaults&&effects&&memory&&ins instanceof Mir.BinaryInstr b&&b.result().type().equals(IrType.BOOL)&&TailDefaultArguments.referenceComparison(b.left().type(),b.right().type(),b.operator()))return true;
        if(ScalarInstructionCloner.scalarInstruction(ins)||ins instanceof Mir.ConvertInstr c&&TailRecursion.identityWidening(c))return true;
        return ins instanceof Mir.CopyInstr c&&supportedType(c.result().type())&&c.result().type().equals(c.source().type())
            ||ins instanceof Mir.ConstInstr k&&supportedType(k.result().type());
    }
    private static boolean compatibleTypeParameters(Mir.Function fn,Mir.Function first,boolean alpha) {
        var a=fn.hirSource.symbol().syntax;
        var b=first.hirSource.symbol().syntax;
        return a.typeParameters.equals(b.typeParameters)||alpha&&fn.ownerClass==null&&first.ownerClass==null
            &&a.typeBounds.isEmpty()&&b.typeBounds.isEmpty()&&a.typeParameters.size()==b.typeParameters.size();
    }

    private static Body inspect(Mir.Function fn,Mir.Function first,Set<Mir.Function> group,Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> primary,Map<SemanticAnalyzer.FunctionSymbol,Hir.ClassDecl> owners,boolean members,boolean defaults,boolean effects,boolean computed,boolean memory,boolean rich,boolean genericOwners,boolean largeGroups,boolean cfg,boolean referenceDefaults,boolean protectedGroups,boolean genericAlpha,Set<SemanticAnalyzer.FunctionSymbol> leaves) {
        if(!TailRecursion.ordinary(fn,true,members)||(!members&&(!fn.isStatic||fn.ownerClass!=null))||fn.dominatorTree==null||fn.entryBlockId!=0
            ||!java.util.Objects.equals(fn.ownerClass,first.ownerClass)||fn.isStatic!=first.isStatic
            ||!compatibleTypeParameters(fn,first,genericAlpha)
            ||(fn.ownerClass!=null&&!TailRecursion.eligible(fn,owners.get(fn.hirSource.symbol()),true,genericOwners,protectedGroups))
            ||!fn.returnType.equals(first.returnType)||!protectedGroups&&!fn.exceptionEdges.isEmpty()||fn.exceptionEdges.stream().anyMatch(e->e.startBlockId()!=e.endBlockId())||fn.blocks.size()>MAX_BLOCKS||fn.nextValueId>MAX_VALUES
            ||fn.parameters.stream().anyMatch(p->!supportedType(p.type()))||!fn.blocks.getFirst().phis.isEmpty()||!fn.blocks.getFirst().predecessors.isEmpty()
            ||!protectedGroups&&fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return null;
        var blocks=fn.blocks.stream().filter(b->fn.dominatorTree.isReachable(b.id)).toList();var tails=new LinkedHashMap<Integer,Tail>();int next=fn.nextValueId;
        for(var b:blocks) {
            if(b.phis.stream().anyMatch(p->!supportedType(p.result().type())))return null;
            for(int j=0;j<b.instructions.size();j++) {
                var i=b.instructions.get(j);
                if(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr)continue;
                if(i instanceof Mir.CallInstr c) {
                    var target=primary.get(c.irkutTarget());
                    if(!group.contains(target)) {
                        if(effects&&memory&&target!=null&&leaves.contains(c.irkutTarget())&&target.ownerClass==null&&target.isStatic&&c.receiver()==null&&!c.isVirtual()&&c.rawCall()!=null&&c.javaMethod()==null&&c.invocationPlan()!=null&&!c.invocationPlan().hasOmissions()&&c.invocationPlan().target()==target.hirSource.symbol()&&target.hirSource.symbol().syntax.typeParameters.isEmpty())continue;
                        if(effects&&memory&&c.irkutTarget()==null&&c.javaMethod()!=null&&c.rawMethodCall()!=null&&!c.rawMethodCall().safe&&c.rawMethodCall().binaryMethodPlan==null&&c.invocationPlan()==null)continue;
                        return null;
                    }
                    if(!b.exceptionalSuccessors.isEmpty()||c.javaMethod()!=null||!dispatch(c,fn,target)||!target.name.equals(c.targetName())
                        ||!target.returnType.equals(c.result()==null?IrType.VOID:c.result().type())||!TailRecursion.returnsCall(fn,b,j,c,true))return null;
                    int offset=target.isStatic?0:1;
                    var prepared=TailDefaultArguments.prepare(c,target,fn,offset,true,defaults,computed,rich,cfg,referenceDefaults,leaves,next);if(prepared==null||(!effects||!memory)&&prepared.prefix().stream().anyMatch(instruction->instruction instanceof Mir.CallInstr))return null;
                    next=prepared.next();var args=new ArrayList<Mir.Value>();if(offset==1)args.add(c.receiver());args.addAll(prepared.values());
                    if(offset==1&&!target.parameters.getFirst().type().equals(c.receiver().type()))return null;
                    tails.put(b.id,new Tail(j,target,List.copyOf(args),prepared));
                } else if(!(protectedGroups&&i instanceof Mir.CatchEntryInstr)&&!supported(i,effects,memory,referenceDefaults) && !(effects&&memory&&(i instanceof Mir.FieldLoadInstr||i instanceof Mir.FieldStoreInstr||i instanceof Mir.ArrayLoadInstr||i instanceof Mir.ArrayStoreInstr)))return null;
            }
            switch(b.terminator) {
                case Mir.ReturnTerm r -> {if(!fn.returnType.equals(r.value()==null?IrType.VOID:r.value().type()))return null;}
                case Mir.JumpTerm j -> {}
                case Mir.ThrowTerm t -> {if(!protectedGroups)return null;}
                case Mir.BranchTerm t -> {if(!t.condition().type().equals(IrType.BOOL))return null;}
                case Mir.SwitchTerm t -> {if(!t.selector().type().equals(IrType.INT))return null;}
                default -> {return null;}
            }
        }
        return tails.isEmpty()?null:new Body(fn,blocks,tails,next);
    }

    private static boolean dispatch(Mir.CallInstr c,Mir.Function caller,Mir.Function target) {
        if(target.ownerClass==null)return c.receiver()==null&&!c.isVirtual()&&c.rawCall()!=null;
        if(c.rawMethodCall()==null||c.rawMethodCall().safe||c.rawMethodCall().binaryMethodPlan!=null)return false;
        if(target.isStatic)return c.receiver()==null&&!c.isVirtual();
        return c.isVirtual()&&TailRecursion.sameReceiver(c,caller);
    }

    private static Bank bank(List<Mir.Function> group,boolean nullableBank) {
        var types=new ArrayList<IrType>();var slots=new IdentityHashMap<Mir.Function,List<Integer>>();
        for(var fn:group) {
            var occupied=new HashSet<Integer>();var mapping=new ArrayList<Integer>();
            for(var p:fn.parameters) {
                int index=-1;
                for(int i=0;i<types.size();i++)if(types.get(i).equals(p.type())&&!occupied.contains(i)){index=i;break;}
                if(index<0){index=types.size();types.add(p.type());}
                occupied.add(index);mapping.add(index);
            }
            slots.put(fn,List.copyOf(mapping));
        }
        if(types.stream().mapToInt(IrType::slots).sum()>253)return null;
        for(var fn:group) {
            if(!fn.isStatic&&slots.get(fn).getFirst()!=0)return null;
            for(int i=0;i<types.size();i++)if(types.get(i).isReference()&&!slots.get(fn).contains(i)&&(!nullableBank||!types.get(i).nullable()||types.get(i).equals(IrType.NULL)))return null;
        }
        return new Bank(List.copyOf(types),slots);
    }

    private static Mir.Value map(Map<Integer,Mir.Value> values,Mir.Value value) {return value==null?null:values.get(value.id());}

    private static Mir.Function wrapper(Mir.Function fn,String owner,String name,int selector,Bank bank) {
        var block=new Mir.Block(0,"mutual.preheader");int next=fn.nextValueId;int line=fn.blocks.getFirst().terminator.line();
        var key=new Mir.Value(next++,IrType.INT,"$mutual_entry");block.instructions.add(new Mir.ConstInstr(line,key,selector));
        var args=new ArrayList<Mir.Value>();var mapping=bank.slots().get(fn);
        for(int i=0;i<bank.types().size();i++) {
            int position=mapping.indexOf(i);
            if(position>=0)args.add(fn.parameters.get(position));
            else {
                var type=bank.types().get(i);var zero=new Mir.Value(next++,type,"$mutual_unused");
                block.instructions.add(new Mir.ConstInstr(line,zero,type.isReference()?null:type.equals(IrType.BOOL)?Boolean.FALSE:0));args.add(zero);
            }
        }
        args.add(key);
        var result=fn.returnType.equals(IrType.VOID)?null:new Mir.Value(next++,fn.returnType,"$mutual_result");
        block.instructions.add(new Mir.CallInstr(line,result,owner,name,null,List.copyOf(args),false,null,null,null,null));
        block.terminator=new Mir.ReturnTerm(line,result);
        return ControlFlowRewrite.rebuild(fn,fn.parameters,List.of(block),0,next,List.of());
    }

    private static Mir.Function expand(Mir.Function entry,List<Body> bodies,String helperName,Bank bank,boolean debugBindings) {
        int next=0,blockId=1;var params=new ArrayList<Mir.Value>();
        if(bank==null)for(var p:entry.parameters)params.add(new Mir.Value(next++,p.type(),p.debugName()));
        else for(var type:bank.types())params.add(new Mir.Value(next++,type,"$mutual_input"));
        var selector=helperName==null?null:new Mir.Value(next++,IrType.INT,"$mutual_entry");
        var clones=new IdentityHashMap<Mir.Function,Clone>();
        for(var body:bodies) {
            var ids=new LinkedHashMap<Integer,Integer>();var values=new HashMap<Integer,Mir.Value>();
            for(int j=0;j<body.fn().parameters.size();j++) {
                var p=body.fn().parameters.get(j);
                values.put(p.id(),!entry.isStatic&&j==0?params.getFirst():new Mir.Value(next++,p.type(),"$mutual_"+p.debugName()));
            }
            for(var b:body.blocks()) {
                ids.put(b.id,blockId++);
                for(var p:b.phis)values.put(p.result().id(),new Mir.Value(next++,p.result().type(),"$mutual_phi"));
                for(var i:b.instructions)if(i.result()!=null)values.put(i.result().id(),new Mir.Value(next++,i.result().type(),"$mutual_value"));
            }
            for(var tail:body.tails().values())for(var b:tail.prepared().blocks()) {
                for(var p:b.phis)values.put(p.result().id(),new Mir.Value(next++,p.result().type(),"$mutual_default_phi"));
                for(var i:b.instructions)values.put(i.result().id(),new Mir.Value(next++,i.result().type(),"$mutual_default"));
            }
            clones.put(body.fn(),new Clone(body,ids,values));
        }
        var debugMaps=new IdentityHashMap<Mir.Function,Map<Mir.DebugLocal,Mir.DebugLocal>>();
        int debugId=0;
        if(debugBindings)for(var body:bodies) {
            var locals=new LinkedHashSet<Mir.DebugLocal>();
            for(var block:body.blocks()) {
                locals.addAll(block.debugScopeAtEntry);
                for(var i:block.instructions) {
                    if(i instanceof Mir.DebugBindInstr d)locals.add(d.local());
                    if(i instanceof Mir.DebugScopeInstr d)locals.add(d.local());
                }
            }
            var mapped=new LinkedHashMap<Mir.DebugLocal,Mir.DebugLocal>();
            for(var local:locals.stream().sorted(java.util.Comparator.comparingInt(Mir.DebugLocal::id)).toList())
                mapped.put(local,new Mir.DebugLocal(debugId++,local.name(),local.type()));
            debugMaps.put(body.fn(),mapped);
        }
        if(debugId>256)return null;
        var incoming=new IdentityHashMap<Mir.Function,Map<Integer,List<Mir.Value>>>();
        for(var body:bodies)incoming.put(body.fn(),new LinkedHashMap<>());
        var pre=new Mir.Block(0,helperName==null?"mutual.preheader":"mutual.dispatch");
        int line=entry.blocks.getFirst().terminator.line();
        if(helperName==null) {
            incoming.get(entry).put(0,params);
            pre.terminator=new Mir.JumpTerm(line,clones.get(entry).ids().get(0));
        } else {
            var cases=new ArrayList<Mir.SwitchCase>();
            for(int i=0;i<bodies.size();i++) {
                var member=bodies.get(i).fn();incoming.get(member).put(0,bank.slots().get(member).stream().map(params::get).toList());
                if(i>0)cases.add(new Mir.SwitchCase(i,clones.get(member).ids().get(0)));
            }
            pre.terminator=new Mir.SwitchTerm(line,selector,clones.get(entry).ids().get(0),List.copyOf(cases),true);
        }
        var blocks=new ArrayList<Mir.Block>();blocks.add(pre);var extra=new ArrayList<Mir.Block>();
        for(var body:bodies) {
            var clone=clones.get(body.fn());var ids=clone.ids();var values=clone.values();
            var debug=debugMaps.getOrDefault(body.fn(),Map.of());
            for(var old:body.blocks()) {
                var b=new Mir.Block(ids.get(old.id),"mutual."+body.fn().name+"."+old.label);
                if(debugBindings)for(var local:old.debugScopeAtEntry)b.debugScopeAtEntry.add(debug.get(local));
                for(var p:old.phis) {
                    var in=new LinkedHashMap<Integer,Mir.Value>();p.incomingByBlock().forEach((id,v)->{if(ids.containsKey(id))in.put(ids.get(id),values.get(v.id()));});
                    b.phis.add(new Mir.Phi(values.get(p.result().id()),"$mutual_phi",in));
                }
                var tail=body.tails().get(old.id);int limit=tail==null?old.instructions.size():tail.index();
                for(int j=0;j<limit;j++) {
                    var i=old.instructions.get(j);
                    if(i instanceof Mir.DebugBindInstr d){if(debugBindings)b.instructions.add(new Mir.DebugBindInstr(d.line(),debug.get(d.local()),map(values,d.value())));continue;}
                    if(i instanceof Mir.DebugScopeInstr d){if(debugBindings)b.instructions.add(new Mir.DebugScopeInstr(d.line(),debug.get(d.local()),d.enter()));continue;}
                    if(i instanceof Mir.PrintInstr p)b.instructions.add(new Mir.PrintInstr(p.line(),p.value()==null?null:values.get(p.value().id()),p.end()==null?null:values.get(p.end().id())));
                    else if(i instanceof Mir.CatchEntryInstr c)b.instructions.add(new Mir.CatchEntryInstr(c.line(),map(values,c.result()),c.catchJvmInternal()));
                    else if(i instanceof Mir.CheckNotNullInstr c)b.instructions.add(new Mir.CheckNotNullInstr(c.line(),values.get(c.result().id()),values.get(c.source().id())));
                    else if(i instanceof Mir.FieldLoadInstr f)b.instructions.add(new Mir.FieldLoadInstr(f.line(),values.get(f.result().id()),map(values,f.receiver()),f.owner(),f.fieldName(),f.isStatic(),f.fieldSymbol(),f.javaField()));
                    else if(i instanceof Mir.FieldStoreInstr f)b.instructions.add(new Mir.FieldStoreInstr(f.line(),map(values,f.receiver()),f.owner(),f.fieldName(),map(values,f.value()),f.isStatic(),f.fieldSymbol(),f.javaField()));
                    else if(i instanceof Mir.ArrayLoadInstr a)b.instructions.add(new Mir.ArrayLoadInstr(a.line(),map(values,a.result()),map(values,a.array()),map(values,a.index()),a.javaComponent(),a.genericSignature()));
                    else if(i instanceof Mir.ArrayStoreInstr a)b.instructions.add(new Mir.ArrayStoreInstr(a.line(),map(values,a.array()),map(values,a.index()),map(values,a.value()),a.javaComponent(),a.genericSignature()));
                    else if(i instanceof Mir.CallInstr c)b.instructions.add(new Mir.CallInstr(c.line(),map(values,c.result()),c.targetOwner(),c.targetName(),map(values,c.receiver()),c.arguments().stream().map(v->map(values,v)).toList(),c.isVirtual(),c.irkutTarget(),c.invocationPlan(),c.javaMethod(),c.rawCall(),c.rawMethodCall()));
                    else b.instructions.add(ScalarInstructionCloner.remap(i,values.get(i.result().id()),values,i.line()));
                }
                for(int successor:old.exceptionalSuccessors)b.exceptionalSuccessors.add(ids.get(successor));
                if(tail==null)b.terminator=ControlFlowRewrite.terminator(old.terminator,ids::get,v->values.get(v.id()));
                else {
                    int exit=TailDefaultArguments.emit(tail.prepared(),b,extra,blockId,values,clones.get(tail.target()).ids().get(0),old.instructions.get(tail.index()).line());
                    if(debugBindings) {
                        var end=exit==b.id?b:extra.get(exit-blockId);
                        for(var local:debug.values())end.instructions.add(new Mir.DebugBindInstr(old.terminator.line(),local,null));
                    }
                    incoming.get(tail.target()).put(exit,tail.arguments().stream().map(v->values.get(v.id())).toList());
                }
                blocks.add(b);
            }
        }
        blocks.addAll(extra);
        for(var body:bodies) {
            var clone=clones.get(body.fn());var b=blocks.get(clone.ids().get(0));
            for(int j=entry.isStatic?0:1;j<body.fn().parameters.size();j++) {
                var param=body.fn().parameters.get(j);var in=new LinkedHashMap<Integer,Mir.Value>();
                for(var e:incoming.get(body.fn()).entrySet())in.put(e.getKey(),e.getValue().get(j));
                b.phis.add(new Mir.Phi(clone.values().get(param.id()),"$mutual_param",in));
            }
        }
        var reachable=new boolean[blocks.size()];var queue=new ArrayDeque<Integer>();queue.add(0);
        while(!queue.isEmpty()){int id=queue.removeFirst();if(!reachable[id]){reachable[id]=true;queue.addAll(blocks.get(id).allSuccessorIds());}}
        var ids=new int[blocks.size()];Arrays.fill(ids,-1);int size=0;for(int i=0;i<ids.length;i++)if(reachable[i])ids[i]=size++;
        var live=new ArrayList<Mir.Block>();
        for(var b:blocks)if(reachable[b.id]) {
            for(int j=0;j<b.phis.size();j++) {
                var p=b.phis.get(j);var in=new LinkedHashMap<Integer,Mir.Value>();
                p.incomingByBlock().forEach((id,v)->{if(reachable[id]&&blocks.get(id).allSuccessorIds().contains(b.id))in.put(id,v);});
                b.phis.set(j,new Mir.Phi(p.result(),p.variableName(),in));
            }
            live.add(ControlFlowRewrite.copy(b,id->ids[id]));
        }
        var source=entry;
        if(helperName!=null) {
            params.add(selector);
            source=new Mir.Function(helperName,entry.ownerClass,true,false,params,entry.returnType,List.of(),0,next,List.of(),null);
        }
        var edges=new ArrayList<Mir.ExceptionEdge>();
        for(var body:bodies)for(var e:body.fn().exceptionEdges) {
            var mapped=clones.get(body.fn()).ids();
            Integer start=mapped.get(e.startBlockId()),handler=mapped.get(e.handlerBlockId());
            if(start==null||!reachable[start])continue;
            if(handler==null||!reachable[handler])return null;
            edges.add(new Mir.ExceptionEdge(ids[start],ids[start],ids[handler],e.catchJvmInternal(),e.catchVarName()));
        }
        var result=ControlFlowRewrite.rebuild(source,params,live,0,next,edges);
        return IrVerifier.verifyFunction(result).isEmpty()?result:null;
    }
}
