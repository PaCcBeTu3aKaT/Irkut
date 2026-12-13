package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class LocalScalarClosures {
    private static final int BODY_LIMIT=16, CALL_LIMIT=16, FUNCTION_BUDGET=256;
    private static final String PREFIX="java/util/function/";
    private static final Map<String,String> SAM=Map.ofEntries(
        Map.entry("IntUnaryOperator","applyAsInt(I)I"), Map.entry("IntBinaryOperator","applyAsInt(II)I"),
        Map.entry("LongUnaryOperator","applyAsLong(J)J"), Map.entry("LongBinaryOperator","applyAsLong(JJ)J"),
        Map.entry("DoubleUnaryOperator","applyAsDouble(D)D"), Map.entry("DoubleBinaryOperator","applyAsDouble(DD)D"),
        Map.entry("IntPredicate","test(I)Z"), Map.entry("LongPredicate","test(J)Z"),
        Map.entry("DoublePredicate","test(D)Z"), Map.entry("IntSupplier","getAsInt()I"),
        Map.entry("LongSupplier","getAsLong()J"), Map.entry("DoubleSupplier","getAsDouble()D"),
        Map.entry("BooleanSupplier","getAsBoolean()Z"));
    private record Key(String owner,String name) {}
    private record Body(Mir.Function function,List<Mir.Instr> instructions,Mir.Value returned) {}
    private record Site(Mir.Block block,int order,Mir.Instr instruction) {}
    private record Candidate(Mir.LambdaInstr lambda,Site site) {}
    private record Accepted(Mir.LambdaInstr lambda,Body body,List<Site> sites,List<Mir.Instr> copies,
                            Map<Mir.Instr,HigherOrderScalarCalls.Plan> plans,Map<Mir.Instr,HigherOrderCfgCalls.Plan> cfgPlans,
                            int cost,int addedBlocks,int priority) {}
    private LocalScalarClosures() {}

    public static Mir.Module run(Mir.Module module) {return run(module,false,false,false);}

    public static Mir.Module run(Mir.Module module,boolean interprocedural) {return run(module,interprocedural,false,false);}

    public static Mir.Module run(Mir.Module module,boolean interprocedural,boolean cfgEnabled,boolean siteCost) {
        return run(module,interprocedural,cfgEnabled,siteCost,false);
    }

    public static Mir.Module run(Mir.Module module,boolean interprocedural,boolean cfgEnabled,boolean siteCost,boolean memory) {
        return run(module,interprocedural,cfgEnabled,siteCost,memory,false);
    }

    public static Mir.Module run(Mir.Module module,boolean interprocedural,boolean cfgEnabled,boolean siteCost,boolean memory,boolean writes) {
        Map<Key,Body> bodies=new HashMap<>();
        Set<Key> duplicate=new HashSet<>();
        for(var fn:module.functions()) {
            if(fn.hirSource==null||fn.hirSource.symbol()!=null||!fn.isStatic||fn.isConstructor
                ||!fn.name.startsWith("$irk$lambda$")||fn.blocks.size()!=1||!fn.exceptionEdges.isEmpty()
                ||!fn.returnType.isPrimitive()||fn.parameters.stream().anyMatch(v->!v.type().isPrimitive()))continue;
            var block=fn.blocks.getFirst();
            if(!block.phis.isEmpty()||!(block.terminator instanceof Mir.ReturnTerm ret)||ret.value()==null
                ||!ret.value().type().equals(fn.returnType))continue;
            var body=block.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr)&&!(i instanceof Mir.DebugScopeInstr)).toList();
            if(body.size()>BODY_LIMIT||body.stream().anyMatch(i->!ScalarInstructionCloner.scalarInstruction(i)
                ||i.effects().contains(Mir.Effect.ALLOCATES)||i.effects().contains(Mir.Effect.READS_MEMORY)
                ||i.effects().contains(Mir.Effect.WRITES_MEMORY)||i.effects().contains(Mir.Effect.IO_OR_NATIVE)))continue;
            var key=new Key(fn.ownerClass,fn.name);
            if(bodies.putIfAbsent(key,new Body(fn,body,ret.value()))!=null)duplicate.add(key);
        }
        duplicate.forEach(bodies::remove);
        var higher=interprocedural?new HigherOrderScalarCalls(module,SAM):null;
        var cfg=interprocedural&&cfgEnabled?new HigherOrderCfgCalls(module,SAM,higher,memory,writes):null;
        var rewritten=new ArrayList<Mir.Function>();
        for(var fn:module.functions())rewritten.add(rewrite(fn,bodies,higher,cfg,siteCost&&cfg!=null));
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(rewritten));
    }

    private static Mir.Function rewrite(Mir.Function fn,Map<Key,Body> bodies,HigherOrderScalarCalls higher,HigherOrderCfgCalls cfg,boolean siteCost) {
        if(!fn.exceptionEdges.isEmpty()||fn.isConstructor||fn.dominatorTree==null)return fn;
        Map<Integer,List<Site>> uses=new HashMap<>();
        Map<Integer,Mir.Instr> definitions=new HashMap<>();
        Set<Integer> blocked=new HashSet<>();
        List<Candidate> candidates=new ArrayList<>();
        for(var block:fn.blocks) {
            for(var phi:block.phis)for(var value:phi.incomingByBlock().values())if(value!=null)blocked.add(value.id());
            for(int i=0;i<block.instructions.size();i++) {
                var ins=block.instructions.get(i);var site=new Site(block,i,ins);
                if(ins.result()!=null)definitions.put(ins.result().id(),ins);
                if(ins instanceof Mir.LambdaInstr lambda)candidates.add(new Candidate(lambda,site));
                for(var operand:IrVerifier.operandsOf(ins))if(operand!=null)uses.computeIfAbsent(operand.id(),k->new ArrayList<>()).add(site);
            }
            switch(block.terminator) {
                case Mir.ReturnTerm t -> {if(t.value()!=null)blocked.add(t.value().id());}
                case Mir.ThrowTerm t -> blocked.add(t.exception().id());
                case Mir.BranchTerm t -> blocked.add(t.condition().id());
                case Mir.SwitchTerm t -> blocked.add(t.selector().id());
                default -> {}
            }
        }
        Map<Mir.Instr,List<Mir.Instr>> replacements=new IdentityHashMap<>();
        Map<Mir.Instr,HigherOrderCfgCalls.Expansion> cfgExpansions=new IdentityHashMap<>();
        int budget=FUNCTION_BUDGET,blockBudget=24;
        var accepted=new ArrayList<Accepted>();
        var constants=new HashSet<Integer>();
        if(siteCost) {
            constants.addAll(IntegerConstants.collect(fn).keySet());
            for(var block:fn.blocks)for(var ins:block.instructions)if(ins instanceof Mir.ConstInstr c&&c.result().type().isPrimitive())constants.add(c.result().id());
        }
        for(var candidate:candidates) {
            var lambda=candidate.lambda();var syntax=lambda.lambdaSyntax();
            if(syntax==null||syntax.samInterface==null||syntax.samMethod==null||syntax.samDescriptor==null
                ||syntax.boxReturn||syntax.discardExpressionResult||syntax.generatedName==null
                ||syntax.captures.size()!=lambda.captureValues().size()||syntax.captures.stream().anyMatch(c->c.mutableCapture)
                ||lambda.captureValues().stream().anyMatch(v->!v.type().isPrimitive()))continue;
            var iface=syntax.samInterface.replace('.','/');
            if(!iface.startsWith(PREFIX)||!Objects.equals(SAM.get(iface.substring(PREFIX.length())),syntax.samMethod+syntax.samDescriptor)
                ||!Objects.equals(syntax.samDescriptor,syntax.instantiatedDescriptor==null?syntax.samDescriptor:syntax.instantiatedDescriptor)
                ||!lambda.result().type().descriptor().equals("L"+iface+";"))continue;
            var body=bodies.get(new Key(fn.ownerClass,syntax.generatedName));
            if(body==null||body.function()==fn)continue;
            var params=body.function().parameters;int caps=lambda.captureValues().size();
            if(params.size()<caps||params.size()!=caps+syntax.parameters.size())continue;
            String desc="("+String.join("",params.subList(caps,params.size()).stream().map(v->v.type().descriptor()).toList())+")"+body.function().returnType.descriptor();
            if(!desc.equals(syntax.samDescriptor))continue;
            boolean valid=true;
            for(int i=0;i<caps;i++)if(!params.get(i).type().equals(lambda.captureValues().get(i).type()))valid=false;
            int id=lambda.result().id();
            if(!valid||!fn.dominatorTree.isReachable(candidate.site().block().id))continue;
            var pending=new ArrayDeque<Integer>();pending.add(id);
            Set<Integer> seen=new HashSet<>();List<Site> sites=new ArrayList<>();List<Mir.Instr> copies=new ArrayList<>();
            Map<Mir.Instr,HigherOrderScalarCalls.Plan> plans=new IdentityHashMap<>();
            Map<Mir.Instr,HigherOrderCfgCalls.Plan> cfgPlans=new IdentityHashMap<>();
            while(!pending.isEmpty()&&valid) {
                int alias=pending.removeFirst();
                if(!seen.add(alias)||blocked.contains(alias)||seen.size()>65){valid=false;break;}
                for(var site:uses.getOrDefault(alias,List.of())) {
                    if(!fn.dominatorTree.isReachable(site.block().id)||!fn.dominatorTree.dominates(candidate.site().block().id,site.block().id)
                        ||site.block()==candidate.site().block()&&site.order()<=candidate.site().order()){valid=false;break;}
                    if(site.instruction() instanceof Mir.CopyInstr copy&&copy.source().id()==alias&&copy.result().type().equals(lambda.result().type())) {
                        copies.add(copy);pending.add(copy.result().id());
                    } else if(higher!=null&&HigherOrderScalarCalls.alias(site.instruction(),alias,iface)) {
                        copies.add(site.instruction());pending.add(site.instruction().result().id());
                    } else if(site.instruction() instanceof Mir.CallInstr call) {
                        if(matches(call,alias,iface,syntax.samMethod,desc,params,caps,body.function().returnType))sites.add(site);
                        else {
                            var plan=higher==null?null:higher.resolve(call,alias,iface,fn);
                            if(plan!=null)plans.put(call,plan);
                            else {
                                var cfgPlan=cfg==null||fn.blocks.size()>128?null:cfg.resolve(call,alias,iface,fn,definitions);
                                if(cfgPlan==null){valid=false;break;}
                                cfgPlans.put(call,cfgPlan);
                            }
                            sites.add(site);
                        }
                        if(sites.size()>CALL_LIMIT){valid=false;break;}
                    } else {valid=false;break;}
                }
            }
            if(!valid||sites.isEmpty())continue;
            int calls=0,cost=0,addedBlocks=0,priority=Integer.MIN_VALUE;
            for(var site:sites) {
                var plan=plans.get(site.instruction());var cfgPlan=cfgPlans.get(site.instruction());
                int n=cfgPlan!=null?cfgPlan.calls():plan==null?1:plan.calls();
                int siteSize=n*(body.instructions().size()+1)+(cfgPlan!=null?cfgPlan.cost():plan==null?0:plan.cost());
                calls+=n;cost+=siteSize;
                if(cfgPlan!=null)addedBlocks+=cfgPlan.blocks().size()+1;
                if(siteCost) {
                    var call=(Mir.CallInstr)site.instruction();
                    int depth=fn.loopTree.loopDepthOf(site.block().id);
                    if(cfgPlan!=null)depth+=cfgPlan.blocks().stream().mapToInt(b->cfgPlan.function().loopTree.loopDepthOf(b.id)).max().orElse(0);
                    int known=(int)call.arguments().stream().filter(v->constants.contains(v.id())).count();
                    priority=Math.max(priority,ScalarCfgInlining.priority(depth,known,siteSize));
                }
            }
            if(cost>FUNCTION_BUDGET||calls>CALL_LIMIT||addedBlocks>24)continue;
            accepted.add(new Accepted(lambda,body,sites,copies,plans,cfgPlans,cost,addedBlocks,priority));
        }
        if(siteCost)accepted.sort(java.util.Comparator.comparingInt(Accepted::priority).reversed());
        for(var item:accepted) {
            int cost=item.cost(),addedBlocks=item.addedBlocks();
            if(cost>budget||addedBlocks>blockBudget)continue;
            var lambda=item.lambda();var body=item.body();var params=body.function().parameters;int caps=lambda.captureValues().size();
            for(var site:item.sites()) {
                var call=(Mir.CallInstr)site.instruction();List<Mir.Instr> expanded=new ArrayList<>();
                HigherOrderScalarCalls.SamExpansion expand=(arguments,result,out)->{
                    Map<Integer,Mir.Value> values=new HashMap<>();
                    for(int i=0;i<caps;i++)values.put(params.get(i).id(),lambda.captureValues().get(i));
                    for(int i=caps;i<params.size();i++)values.put(params.get(i).id(),arguments.get(i-caps));
                    for(var ins:body.instructions()) {
                        var dst=new Mir.Value(fn.nextValueId++,ins.result().type(),"$closure_scalar");
                        out.add(ScalarInstructionCloner.remap(ins,dst,values,call.line()));values.put(ins.result().id(),dst);
                    }
                    out.add(new Mir.CopyInstr(call.line(),result,values.get(body.returned().id())));
                };
                var plan=item.plans().get(call);
                var cfgPlan=item.cfgPlans().get(call);
                if(cfgPlan!=null)cfgExpansions.put(call,new HigherOrderCfgCalls.Expansion(cfgPlan,expand));
                else {
                    if(plan==null)expand.expand(call.arguments(),call.result(),expanded);
                    else HigherOrderScalarCalls.expand(plan,call,null,fn,call.line(),call.result(),expanded,expand);
                    replacements.put(call,expanded);
                }
            }
            for(var copy:item.copies())replacements.put(copy,List.of());
            replacements.put(lambda,List.of());budget-=cost;blockBudget-=addedBlocks;
        }
        if(replacements.isEmpty())return fn;
        for(var block:fn.blocks) {
            List<Mir.Instr> next=new ArrayList<>();
            for(var ins:block.instructions) {var replacement=replacements.get(ins);if(replacement==null)next.add(ins);else next.addAll(replacement);}
            block.instructions.clear();block.instructions.addAll(next);
        }
        return HigherOrderCfgCalls.expand(fn,cfgExpansions,definitions);
    }

    private static boolean matches(Mir.CallInstr call,int id,String iface,String method,String desc,List<Mir.Value> params,int caps,IrType result) {
        var java=call.javaMethod();
        if(call.receiver()==null||call.receiver().id()!=id||call.result()==null||!call.result().type().equals(result)
            ||call.invocationPlan()!=null||call.irkutTarget()!=null||!call.isVirtual()||java==null||java.isStatic()||!java.isInterface()||java.expandedVarargs()
            ||!iface.equals(java.owner())||!method.equals(java.name())||!method.equals(call.targetName())||!desc.equals(java.descriptor())
            ||call.arguments().size()!=params.size()-caps)return false;
        for(int i=0;i<call.arguments().size();i++)if(!call.arguments().get(i).type().equals(params.get(caps+i).type()))return false;
        return true;
    }
}
