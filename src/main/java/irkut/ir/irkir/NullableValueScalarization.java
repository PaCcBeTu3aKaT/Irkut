package irkut.ir.irkir;

import java.util.*;
import irkut.semantic.SemanticAnalyzer;

final class NullableValueScalarization {
    private NullableValueScalarization() {}
    private record Shape(String owner, IrType primitive) {}
    private record Pair(Mir.Value value, Mir.Value present) {}
    private record Def(Mir.Instr instruction, Mir.Phi phi) {}

    private record Variant(String name, String owner, List<Mir.Value> parameters, Map<Integer,Shape> components) {}

    static Mir.Module specialize(Mir.Module module){
        Map<String,Shape> shapes=new HashMap<>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.hirSource.symbol().syntax.valueConstructor)
            for(var block:fn.blocks)for(var i:block.instructions)if(i instanceof Mir.FieldStoreInstr f&&f.fieldSymbol()!=null&&f.fieldSymbol().syntax.valueComponent){
                var field=f.fieldSymbol();var primitive=IrType.fromSemantic(field.type,field.className);
                if(primitive.isPrimitive())shapes.put(IrType.ofObject(field.ownerClass,true).descriptor(),new Shape(field.ownerClass,primitive));
            }
        if(shapes.isEmpty())return module;
        Map<SemanticAnalyzer.FunctionSymbol,Variant> variants=new IdentityHashMap<>();
        List<Mir.Function> all=new ArrayList<>(module.functions());int index=0;
        for(var fn:module.functions()){
            if(!fn.isStatic||fn.ownerClass!=null||fn.hirSource==null||fn.hirSource.symbol()==null||fn.hirSource.symbol().hasDefaults()
                ||!fn.hirSource.symbol().syntax.typeParameters.isEmpty()||!fn.exceptionEdges.isEmpty()
                ||!(fn.returnType.isPrimitive()||fn.returnType.equals(IrType.VOID)))continue;
            Map<Integer,Shape> components=new LinkedHashMap<>(),seeds=new LinkedHashMap<>();
            Map<Integer,Pair> inputs=new LinkedHashMap<>();List<Mir.Value> parameters=new ArrayList<>();int next=fn.nextValueId;
            for(int i=0;i<fn.parameters.size();i++){
                var param=fn.parameters.get(i);var shape=param.type().nullable()?shapes.get(param.type().descriptor()):null;
                if(shape==null){parameters.add(param);continue;}
                components.put(i,shape);seeds.put(param.id(),shape);
                var pair=new Pair(new Mir.Value(next++,shape.primitive(),"$value"),new Mir.Value(next++,IrType.BOOL,"$present"));
                inputs.put(param.id(),pair);parameters.add(pair.value());parameters.add(pair.present());
            }
            if(seeds.isEmpty()||parameters.stream().mapToInt(v->v.type().slots()).sum()>255)continue;
            List<Mir.Block> blocks=new ArrayList<>();
            for(var block:fn.blocks){
                var copy=new Mir.Block(block.id,block.label);copy.phis.addAll(block.phis);copy.instructions.addAll(block.instructions);
                copy.debugScopeAtEntry.addAll(block.debugScopeAtEntry);copy.terminator=block.terminator;
                copy.predecessors.addAll(block.predecessors);copy.exceptionalSuccessors.addAll(block.exceptionalSuccessors);blocks.add(copy);
            }
            String name="$irk$scalar$nullable$"+index++;
            var candidate=new Mir.Function(name,null,true,false,fn.parameters,fn.returnType,blocks,fn.entryBlockId,next,fn.exceptionEdges,null);
            candidate.dominatorTree=fn.dominatorTree;candidate.loopTree=fn.loopTree;
            if(!run(candidate,shapes,seeds,inputs,Map.of()).containsAll(seeds.keySet()))continue;
            var variant=new Mir.Function(name,null,true,false,parameters,fn.returnType,blocks,fn.entryBlockId,candidate.nextValueId,fn.exceptionEdges,null);
            variant.dominatorTree=fn.dominatorTree;variant.loopTree=fn.loopTree;
            if(!IrVerifier.verifyFunction(variant).isEmpty())continue;
            variants.put(fn.hirSource.symbol(),new Variant(name,module.entryInternalName(),fn.parameters,components));all.add(variant);
        }
        if(variants.isEmpty())return module;
        for(var fn:module.functions())run(fn,shapes,Map.of(),Map.of(),variants);
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(all));
    }

    static void run(Mir.Function fn) {run(fn,Map.of(),Map.of(),Map.of(),Map.of());}

    private static Set<Integer> run(Mir.Function fn,Map<String,Shape> available,Map<Integer,Shape> seeds,Map<Integer,Pair> inputs,Map<SemanticAnalyzer.FunctionSymbol,Variant> variants) {
        if(fn.dominatorTree==null || !fn.exceptionEdges.isEmpty())return Set.of();
        Map<String,Shape> shapes=new HashMap<>(available);
        Map<Integer,Def> defs=new LinkedHashMap<>();
        Set<Integer> nulls=new HashSet<>();
        for(var block:fn.blocks){
            for(var phi:block.phis)defs.put(phi.result().id(),new Def(null,phi));
            for(var i:block.instructions){
                if(i.result()!=null)defs.put(i.result().id(),new Def(i,null));
                if(i instanceof Mir.ConstInstr c&&c.literal()==null)nulls.add(c.result().id());
                if(i instanceof Mir.NewObjectInstr n&&allocation(n))
                    shapes.put(n.result().type().descriptor(),new Shape(n.rawNewObj().target.ownerClass,n.arguments().getFirst().type()));
            }
        }
        if(shapes.isEmpty())return Set.of();
        Map<Integer,Shape> candidates=new LinkedHashMap<>(seeds);
        for(var entry:defs.entrySet()){
            var d=entry.getValue();var v=d.phi()!=null?d.phi().result():d.instruction().result();
            var shape=shapes.get(v.type().descriptor());
            if(shape!=null&&(d.phi()!=null||d.instruction() instanceof Mir.NewObjectInstr n&&allocation(n)
                ||d.instruction() instanceof Mir.ConstInstr c&&c.literal()==null||alias(d.instruction())))candidates.put(entry.getKey(),shape);
        }
        if(!variants.isEmpty()){
            boolean expanded;
            do{
                expanded=false;
                for(var entry:defs.entrySet()){
                    var d=entry.getValue();var i=d.instruction();
                    if(i==null||!alias(i)||!i.result().type().descriptor().equals("Ljava/lang/Object;"))continue;
                    var source=IrVerifier.operandsOf(i).getFirst();var shape=candidates.get(source.id());
                    if(shape!=null&&!candidates.containsKey(entry.getKey())){candidates.put(entry.getKey(),shape);expanded=true;}
                }
            }while(expanded);
        }
        if(candidates.isEmpty())return Set.of();
        Set<Integer> nonNull=new HashSet<>();
        boolean changed;
        do{
            changed=false;
            for(var entry:candidates.entrySet()){
                var d=defs.get(entry.getKey());
                if(d==null)continue;
                if(d.instruction() instanceof Mir.NewObjectInstr n&&allocation(n))changed|=nonNull.add(entry.getKey());
                else if(alias(d.instruction())&&nonNull.contains(IrVerifier.operandsOf(d.instruction()).getFirst().id()))changed|=nonNull.add(entry.getKey());
                else if(d.phi()!=null&&!d.phi().incomingByBlock().isEmpty()&&d.phi().incomingByBlock().values().stream().allMatch(v->v!=null&&nonNull.contains(v.id())))changed|=nonNull.add(entry.getKey());
            }
        }while(changed);
        Map<Integer,Set<Integer>> guards=new HashMap<>();
        for(var block:fn.blocks)if(block.terminator instanceof Mir.BranchTerm branch&&branch.trueBlockId()!=branch.falseBlockId()){
            var d=defs.get(branch.condition().id());
            if(d==null||!(d.instruction() instanceof Mir.BinaryInstr b))continue;
            int id=checked(b,candidates,nulls);if(id<0)continue;
            int target=notEqual(b)?branch.trueBlockId():branch.falseBlockId();
            if(fn.blocks.get(target).predecessors.size()!=1)continue;
            var set=guards.computeIfAbsent(id,k->new HashSet<>());
            for(var candidate:fn.blocks)if(fn.dominatorTree.dominates(target,candidate.id))set.add(candidate.id);
        }
        do{
            Set<Integer> reject=new HashSet<>();
            for(var entry:candidates.entrySet()){
                int id=entry.getKey();var shape=entry.getValue();var d=defs.get(id);
                if(d==null)continue;
                if(d.phi()!=null){
                    if(d.phi().incomingByBlock().isEmpty()||d.phi().incomingByBlock().values().stream().anyMatch(v->v==null||!shape.equals(candidates.get(v.id()))))reject.add(id);
                }else if(d.instruction() instanceof Mir.NewObjectInstr n){
                    if(!allocation(n)||!shape.primitive().equals(n.arguments().getFirst().type())||!shape.owner().equals(n.rawNewObj().target.ownerClass))reject.add(id);
                }else if(alias(d.instruction())){
                    var source=IrVerifier.operandsOf(d.instruction()).getFirst();
                    if(!nulls.contains(source.id())&&!shape.equals(candidates.get(source.id())))reject.add(id);
                }
            }
            for(var block:fn.blocks){
                for(var phi:block.phis)for(var v:phi.incomingByBlock().values())if(v!=null&&candidates.containsKey(v.id())&&!candidates.get(v.id()).equals(candidates.get(phi.result().id())))reject.add(v.id());
                for(var i:block.instructions)for(var v:IrVerifier.operandsOf(i)){
                    if(v==null)continue;var shape=candidates.get(v.id());if(shape==null)continue;
                    if(i instanceof Mir.DebugBindInstr)continue;
                    if(i instanceof Mir.CallInstr c&&variant(c,variants,candidates,nulls)!=null)continue;
                    if(alias(i)&&shape.equals(candidates.get(i.result().id())))continue;
                    if(i instanceof Mir.BinaryInstr b&&(checked(b,candidates,nulls)==v.id()||structural(b,candidates)))continue;
                    if(i instanceof Mir.FieldLoadInstr f&&f.receiver()!=null&&f.receiver().id()==v.id()&&f.fieldSymbol()!=null&&f.fieldSymbol().syntax.valueComponent
                        &&shape.owner().equals(f.fieldSymbol().ownerClass)&&shape.primitive().equals(f.result().type())
                        &&(nonNull.contains(v.id())||guards.getOrDefault(v.id(),Set.of()).contains(block.id)))continue;
                    reject.add(v.id());
                }
                Mir.Value term=switch(block.terminator){case Mir.ReturnTerm r->r.value();case Mir.ThrowTerm r->r.exception();case Mir.BranchTerm r->r.condition();case Mir.SwitchTerm r->r.selector();default->null;};
                if(term!=null&&candidates.containsKey(term.id()))reject.add(term.id());
            }
            changed=false;for(int id:reject)changed|=candidates.remove(id)!=null;
        }while(changed);
        if(candidates.isEmpty())return Set.of();
        if(!candidates.keySet().containsAll(seeds.keySet()))return Set.of();
        Map<Integer,Pair> pairs=new HashMap<>(inputs);
        for(var entry:candidates.entrySet()){
            int id=entry.getKey();var shape=entry.getValue();
            if(!pairs.containsKey(id))pairs.put(id,new Pair(new Mir.Value(fn.nextValueId++,shape.primitive(),"$value"),new Mir.Value(fn.nextValueId++,IrType.BOOL,"$present")));
        }
        for(var block:fn.blocks){
            List<Mir.Phi> phis=new ArrayList<>();
            for(var phi:block.phis){
                var pair=pairs.get(phi.result().id());
                if(pair==null){phis.add(phi);continue;}
                Map<Integer,Mir.Value> vals=new LinkedHashMap<>(),present=new LinkedHashMap<>();
                phi.incomingByBlock().forEach((pred,v)->{vals.put(pred,pairs.get(v.id()).value());present.put(pred,pairs.get(v.id()).present());});
                phis.add(new Mir.Phi(pair.value(),phi.variableName()+"$value",vals));
                phis.add(new Mir.Phi(pair.present(),phi.variableName()+"$present",present));
            }
            block.phis.clear();block.phis.addAll(phis);
            List<Mir.Instr> instructions=new ArrayList<>();
            for(var i:block.instructions){
                var pair=i.result()==null?null:pairs.get(i.result().id());
                if(pair!=null){
                    if(i instanceof Mir.NewObjectInstr n){
                        instructions.add(new Mir.CopyInstr(i.line(),pair.value(),n.arguments().getFirst()));
                        instructions.add(new Mir.ConstInstr(i.line(),pair.present(),true));
                    }else if(i instanceof Mir.ConstInstr||nulls.contains(IrVerifier.operandsOf(i).getFirst().id())){
                        instructions.add(new Mir.ConstInstr(i.line(),pair.value(),zero(pair.value().type())));
                        instructions.add(new Mir.ConstInstr(i.line(),pair.present(),false));
                    }else{
                        var source=pairs.get(IrVerifier.operandsOf(i).getFirst().id());
                        instructions.add(new Mir.CopyInstr(i.line(),pair.value(),source.value()));
                        instructions.add(new Mir.CopyInstr(i.line(),pair.present(),source.present()));
                    }
                }else if(i instanceof Mir.CallInstr c&&variant(c,variants,candidates,nulls)!=null){
                    var variant=variant(c,variants,candidates,nulls);var args=new ArrayList<Mir.Value>();
                    for(int j=0;j<variant.parameters().size();j++){
                        int source=c.invocationPlan()==null?j:c.invocationPlan().argumentForParameter(j);
                        var arg=c.arguments().get(source);var shape=variant.components().get(j);
                        if(shape==null){args.add(arg);continue;}
                        var p=pairs.get(arg.id());
                        if(p==null){
                            p=new Pair(new Mir.Value(fn.nextValueId++,shape.primitive(),"$value"),new Mir.Value(fn.nextValueId++,IrType.BOOL,"$present"));
                            instructions.add(new Mir.ConstInstr(i.line(),p.value(),zero(shape.primitive())));
                            instructions.add(new Mir.ConstInstr(i.line(),p.present(),false));
                        }
                        args.add(p.value());args.add(p.present());
                    }
                    instructions.add(new Mir.CallInstr(c.line(),c.result(),variant.owner(),variant.name(),null,args,false,null,null,null,null));
                }else if(i instanceof Mir.BinaryInstr b&&structural(b,candidates)){
                    var a=pairs.get(b.left().id());var z=pairs.get(b.right().id());
                    var samePresence=new Mir.Value(fn.nextValueId++,IrType.BOOL,"$samePresence");
                    var sameValue=new Mir.Value(fn.nextValueId++,IrType.BOOL,"$sameValue");
                    var absent=new Mir.Value(fn.nextValueId++,IrType.BOOL,"$absent");
                    var equalOrAbsent=new Mir.Value(fn.nextValueId++,IrType.BOOL,"$equalOrAbsent");
                    var equal=b.operator().equals("==")?b.result():new Mir.Value(fn.nextValueId++,IrType.BOOL,"$equal");
                    instructions.add(new Mir.BinaryInstr(i.line(),samePresence,"==",a.present(),z.present()));
                    instructions.add(new Mir.BinaryInstr(i.line(),sameValue,a.value().type().isFloatingPoint()?"value-fp-eq":"==",a.value(),z.value()));
                    instructions.add(new Mir.UnaryInstr(i.line(),absent,"!",a.present()));
                    instructions.add(new Mir.BinaryInstr(i.line(),equalOrAbsent,"|",absent,sameValue));
                    instructions.add(new Mir.BinaryInstr(i.line(),equal,"&",samePresence,equalOrAbsent));
                    if(equal!=b.result())instructions.add(new Mir.UnaryInstr(i.line(),b.result(),"!",equal));
                }else if(i instanceof Mir.BinaryInstr b&&checked(b,candidates,nulls)>=0){
                    var p=pairs.get(checked(b,candidates,nulls)).present();
                    instructions.add(notEqual(b)?new Mir.CopyInstr(i.line(),b.result(),p):new Mir.UnaryInstr(i.line(),b.result(),"!",p));
                }else if(i instanceof Mir.FieldLoadInstr f&&f.receiver()!=null&&pairs.containsKey(f.receiver().id()))
                    instructions.add(new Mir.CopyInstr(i.line(),f.result(),pairs.get(f.receiver().id()).value()));
                else if(i instanceof Mir.DebugBindInstr d&&d.value()!=null&&pairs.containsKey(d.value().id()))
                    instructions.add(new Mir.DebugBindInstr(i.line(),d.local(),null));
                else instructions.add(i);
            }
            block.instructions.clear();block.instructions.addAll(instructions);
        }
        return Set.copyOf(candidates.keySet());
    }

    private static Variant variant(Mir.CallInstr call,Map<SemanticAnalyzer.FunctionSymbol,Variant> variants,Map<Integer,Shape> candidates,Set<Integer> nulls){
        if(call.irkutTarget()==null||call.receiver()!=null||call.invocationPlan()!=null&&call.invocationPlan().hasOmissions())return null;
        var variant=variants.get(call.irkutTarget());
        if(variant==null||variant.parameters().size()!=call.arguments().size())return null;
        for(int i=0;i<variant.parameters().size();i++){
            int source=call.invocationPlan()==null?i:call.invocationPlan().argumentForParameter(i);
            if(source<0||source>=call.arguments().size())return null;
            var arg=call.arguments().get(source);var shape=variant.components().get(i);var candidate=candidates.get(arg.id());
            if(shape!=null){if(candidate!=null?!shape.equals(candidate):!nulls.contains(arg.id()))return null;}
            else if(candidate!=null||!arg.type().equals(variant.parameters().get(i).type()))return null;
        }
        return variant;
    }

    private static boolean allocation(Mir.NewObjectInstr n){return n.rawNewObj()!=null&&n.rawNewObj().target!=null&&n.rawNewObj().target.syntax.valueConstructor&&n.arguments().size()==1&&n.arguments().getFirst().type().isPrimitive();}
    private static boolean alias(Mir.Instr i){
        if(i instanceof Mir.CopyInstr c)return c.source().type().isReference()&&c.result().type().isReference()&&(c.source().type().descriptor().equals(c.result().type().descriptor())||c.source().type().kind()==IrType.Kind.NULL||c.result().type().descriptor().equals("Ljava/lang/Object;"));
        return i instanceof Mir.ConvertInstr c&&!c.numericCast()&&c.source().type().isReference()&&c.result().type().isReference()&&(c.source().type().descriptor().equals(c.result().type().descriptor())||c.source().type().kind()==IrType.Kind.NULL||c.result().type().descriptor().equals("Ljava/lang/Object;"));
    }
    private static boolean structural(Mir.BinaryInstr b,Map<Integer,Shape> candidates){
        return (b.operator().equals("==")||b.operator().equals("!="))&&b.result().type().equals(IrType.BOOL)
            &&candidates.containsKey(b.left().id())&&candidates.get(b.left().id()).equals(candidates.get(b.right().id()));
    }
    private static boolean notEqual(Mir.BinaryInstr b){return b.operator().equals("!=")||b.operator().equals("!==");}
    private static int checked(Mir.BinaryInstr b,Map<Integer,Shape> candidates,Set<Integer> nulls){
        if(!Set.of("==","!=","===","!==").contains(b.operator()))return -1;
        if(candidates.containsKey(b.left().id())&&nulls.contains(b.right().id())&&!candidates.containsKey(b.right().id()))return b.left().id();
        if(candidates.containsKey(b.right().id())&&nulls.contains(b.left().id())&&!candidates.containsKey(b.left().id()))return b.right().id();
        return -1;
    }
    private static Object zero(IrType type){return switch(type.kind()){case BOOL->false;case LONG->0L;case FLOAT->0.0f;case DOUBLE->0.0d;default->0;};}
}
