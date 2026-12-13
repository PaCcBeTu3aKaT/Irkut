package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;

public final class GenericSpecialization {
    private GenericSpecialization() {}
    private static final int MAX_PER_FUNCTION=16, MAX_PER_MODULE=128, MAX_DEPTH=8;
    private record Key(Mir.Function function,List<IrType> parameters,IrType result) {}

    private record Nested(Key key, Map<String,IrType> bindings) {}
    private record Rewrite(Mir.Block block, int index, Mir.CallInstr call) {}

    public static Mir.Module run(Mir.Module module, boolean composition) {
        var targets=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function>();
        var indices=new IdentityHashMap<Mir.Function,Integer>();
        for(var fn:module.functions()) {
            indices.put(fn,indices.size());
            if(fn.ownerClass==null && fn.isStatic && !fn.isConstructor && fn.hirSource!=null && fn.hirSource.symbol()!=null
                && !fn.hirSource.symbol().syntax.typeParameters.isEmpty()) targets.put(fn.hirSource.symbol(),fn);
        }
        if(targets.isEmpty())return module;
        var variants=new LinkedHashMap<Key,Mir.Function>();
        var counts=new IdentityHashMap<Mir.Function,Integer>();
        var rejected=new HashSet<Key>();
        var rewrites=new ArrayList<Rewrite>();
        var resolver=new Resolver(module, targets, indices, variants, counts, composition);
        for(var fn:module.functions()) {
            if(fn.ownerClass!=null&&!fn.ownerClass.equals(module.entryInternalName()))continue;
            var definitions=new HashMap<Integer,Mir.Instr>();
            for(var block:fn.blocks)for(var instr:block.instructions)if(instr.result()!=null)definitions.put(instr.result().id(),instr);
            for(var block:fn.blocks)for(int i=0;i<block.instructions.size();i++) {
                if(!(block.instructions.get(i) instanceof Mir.CallInstr call)||call.receiver()!=null||call.rawCall()==null
                    ||call.irkutTarget()==null||call.invocationPlan()==null||call.invocationPlan().hasOmissions()||call.result()==null)continue;
                var target=targets.get(call.irkutTarget());
                if(target==null)continue;
                var syntax=call.irkutTarget().syntax;
                if(!syntax.typeBounds.isEmpty()||syntax.nativeSpec!=null||call.irkutTarget().hasDefaults()||!target.exceptionEdges.isEmpty()
                    ||target.parameters.size()!=call.arguments().size()||target.parameters.size()!=syntax.parameters.size())continue;
                var bindings=call.rawCall().typeBindings;
                if(!syntax.typeParameters.stream().allMatch(t->primitive(bindings.get(t))!=null))continue;
                var args=new ArrayList<Mir.Value>();
                boolean valid=true;
                for(int p=0;p<target.parameters.size();p++) {
                    var original=target.parameters.get(p).type();
                    var formal=syntax.parameters.get(p).typeName;
                    var expected=syntax.typeParameters.contains(formal)?primitive(bindings.get(formal)):original;
                    int at=call.invocationPlan().argumentForParameter(p);
                    if(expected==null||!expected.isPrimitive()||at<0||at>=call.arguments().size()){valid=false;break;}
                    var arg=call.arguments().get(at);
                    if(original.isReference()) {
                        if(!syntax.typeParameters.contains(formal)||!(definitions.get(arg.id()) instanceof Mir.ConvertInstr box)
                            ||box.numericCast()||!box.targetType().equals(IrType.OBJECT)||!box.source().type().equals(expected)){valid=false;break;}
                        arg=box.source();
                    }
                    if(!arg.type().equals(expected)){valid=false;break;}
                    args.add(arg);
                }
                var ret=syntax.typeParameters.contains(syntax.declaredReturnType)?primitive(bindings.get(syntax.declaredReturnType)):target.returnType;
                if(!valid||ret==null||!ret.isPrimitive()||!ret.equals(call.result().type()))continue;
                var key=new Key(target,args.stream().map(Mir.Value::type).toList(),ret);
                var variant=variants.get(key);
                if(variant==null) {
                    if(rejected.contains(key))continue;
                    Map<String,IrType> concrete=new LinkedHashMap<>();
                    for(var t:syntax.typeParameters)concrete.put(t,primitive(bindings.get(t)));
                    variant=resolver.root(key,concrete);
                    if(variant==null){rejected.add(key);continue;}
                }
                rewrites.add(new Rewrite(block,i,new Mir.CallInstr(call.line(),call.result(),module.entryInternalName(),variant.name,null,List.copyOf(args),false,null,null,null,null)));
            }
        }
        if(variants.isEmpty())return module;
        for(var rewrite:rewrites)rewrite.block().instructions.set(rewrite.index(),rewrite.call());
        var all=new ArrayList<>(module.functions()); all.addAll(variants.values());
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(all));
    }

    private record NominalKey(Mir.Function function, String nominal, int component, Key primitive) {}
    private record NominalRewrite(Mir.Block block, Mir.CallInstr call, Mir.FieldLoadInstr projection, Mir.CallInstr replacement, List<Mir.Instr> removed) {}

    public static Mir.Module runNominal(Mir.Module module, Hir.Module hir, String profile) {
        var symbols = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        var targets = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        var indices = new IdentityHashMap<Mir.Function,Integer>();
        for (var fn : module.functions()) {
            indices.put(fn, indices.size());
            if (fn.hirSource == null || fn.hirSource.symbol() == null) continue;
            var symbol = fn.hirSource.symbol(); symbols.put(symbol, fn);
            if (fn.ownerClass == null && fn.isStatic && !fn.isConstructor && symbol.syntax.typeParameters.size() == 1
                && symbol.syntax.typeBounds.isEmpty() && symbol.syntax.nativeSpec == null && symbol.syntax.annotations.isEmpty()
                && !symbol.hasDefaults() && fn.exceptionEdges.isEmpty() && fn.returnType.equals(IrType.OBJECT)
                && symbol.syntax.typeParameters.getFirst().equals(symbol.syntax.declaredReturnType)) targets.put(symbol, fn);
        }
        var models = new HashMap<String, GenericClassScalarization.Model>();
        for (var cls : hir.classes()) {
            var model = GenericClassScalarization.inspect(cls, symbols, false, true);
            if (model != null && NominalGenericStorage.eligibleNominal(model)) models.put(cls.name(), model);
        }
        if (targets.isEmpty() || models.isEmpty()) return module;
        var variants = new LinkedHashMap<NominalKey, Mir.Function>();
        var rejected = new HashSet<NominalKey>();
        var counts = new IdentityHashMap<Mir.Function,Integer>();
        var rewrites = new ArrayList<NominalRewrite>();
        var resolver = new Resolver(module, targets, indices, new LinkedHashMap<>(), new IdentityHashMap<>(), false);
        for (var fn : module.functions()) {
            if (!fn.exceptionEdges.isEmpty()) continue;
            var uses = GenericClassStorage.useCounts(fn);
            for (var block : fn.blocks) {
                var defs = new HashMap<Integer, Mir.Instr>();
                for (int i=0; i<block.instructions.size(); i++) {
                    var ins = block.instructions.get(i);
                    if (ins instanceof Mir.CallInstr call && i+1<block.instructions.size() && call.receiver()==null && !call.isVirtual()
                        && call.rawCall()!=null && call.javaMethod()==null && call.result()!=null && call.irkutTarget()!=null
                        && "<module>".equals(call.targetOwner()) && targets.containsKey(call.irkutTarget()) && call.invocationPlan()!=null
                        && call.invocationPlan().target()==call.irkutTarget() && !call.invocationPlan().hasOmissions()
                        && uses.getOrDefault(call.result().id(),0)==1
                        && block.instructions.get(i+1) instanceof Mir.FieldLoadInstr projection && !projection.isStatic() && projection.javaField()==null
                        && call.result().equals(projection.receiver()) && projection.result().type().isPrimitive()) {
                        var target=targets.get(call.irkutTarget()); var syntax=call.irkutTarget().syntax; String t=syntax.typeParameters.getFirst();
                        var model=models.get(call.rawCall().typeBindings.get(t));
                        if (model!=null && call.result().type().equals(IrType.ofObject(model.declaration().name(),false))
                            && call.arguments().size()==target.parameters.size() && target.parameters.size()==syntax.parameters.size()) {
                            int component=model.fields().indexOf(projection.fieldSymbol());
                            if (component>=0 && projection.result().type().equals(IrType.fromSemantic(model.fields().get(component).type,model.fields().get(component).className))) {
                                var primitive=projection.result().type(); var args=new ArrayList<Mir.Value>(); var drop=new ArrayList<Mir.Instr>(); var order=new ArrayList<Integer>(); boolean valid=true; int nominalArgs=0;
                                for(int p=0;p<target.parameters.size();p++)order.add(call.invocationPlan().argumentForParameter(p));
                                if(!NominalGenericStorage.bijection(order,target.parameters.size()))valid=false;
                                for(int p=0;valid && p<target.parameters.size();p++) {
                                    var actual=call.arguments().get(order.get(p));var formal=target.parameters.get(p).type();
                                    if(t.equals(syntax.parameters.get(p).typeName)) {
                                        if(!formal.equals(IrType.OBJECT) || uses.getOrDefault(actual.id(),0)!=1
                                            || !(defs.get(actual.id()) instanceof Mir.ConvertInstr cast) || cast.numericCast() || !cast.targetType().equals(IrType.OBJECT)
                                            || uses.getOrDefault(cast.source().id(),0)!=1 || !(defs.get(cast.source().id()) instanceof Mir.NewObjectInstr obj)
                                            || obj.rawNewObj()==null || obj.rawNewObj().target!=model.declaration().symbol().constructors.getFirst()
                                            || !obj.result().type().equals(call.result().type()) || !NominalGenericStorage.validInvocation(obj,model.fields().size())) { valid=false;break; }
                                        for(int j=0;j<obj.arguments().size();j++) {
                                            var a=obj.arguments().get(obj.rawNewObj().invocation.argumentForParameter(j));
                                            if(!a.type().isPrimitive() || !a.type().equals(IrType.fromSemantic(obj.rawNewObj().target.parameters.get(j),null))) {valid=false;break;}
                                        }
                                        actual=obj.arguments().get(obj.rawNewObj().invocation.argumentForParameter(model.parameterForField().get(component)));
                                        if(!actual.type().equals(primitive)){valid=false;break;}
                                        drop.add(obj);drop.add(cast);nominalArgs++;
                                    } else if(!formal.isPrimitive() || !formal.equals(actual.type())) {valid=false;break;}
                                    args.add(actual);
                                }
                                if(valid && nominalArgs>0) {
                                    var key=new Key(target,args.stream().map(Mir.Value::type).toList(),primitive);
                                    var nk=new NominalKey(target,model.declaration().internalName(),component,key);
                                    var variant=variants.get(nk);
                                    if(variant==null && !rejected.contains(nk) && variants.size()<64 && counts.getOrDefault(target,0)<8) {
                                        String name="$irk$generic$nominal$"+indices.get(target)+"$"+variants.size();
                                        variant=clonePrimitive(target,key,name,resolver,Map.of(t,primitive));
                                        if(variant==null)rejected.add(nk);else {variant.summaryEffects=EffectSummary.summarize(variant,profile);variants.put(nk,variant);counts.merge(target,1,Integer::sum);}
                                    }
                                    if(variant!=null) rewrites.add(new NominalRewrite(block,call,projection,new Mir.CallInstr(call.line(),projection.result(),module.entryInternalName(),variant.name,null,List.copyOf(args),false,null,null,null,null),List.copyOf(drop)));
                                }
                            }
                        }
                    }
                    if(ins.result()!=null)defs.put(ins.result().id(),ins);
                }
            }
        }
        if(variants.isEmpty())return module;
        for(var rewrite:rewrites) {
            var instructions=rewrite.block().instructions;int at=instructions.indexOf(rewrite.call());
            if(at<0)throw new IllegalStateException("Overlapping nominal specialization");
            instructions.set(at,rewrite.replacement());instructions.remove(rewrite.projection());instructions.removeAll(rewrite.removed());
        }
        var all=new ArrayList<>(module.functions()); all.addAll(variants.values());
        for(var fn:module.functions())fn.summaryEffects=EffectSummary.summarize(fn,profile);
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(all));
    }

    private static final class Resolver {
        final Mir.Module module;
        final IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function> targets;
        final IdentityHashMap<Mir.Function,Integer> indices;
        final Map<Key,Mir.Function> variants;
        final IdentityHashMap<Mir.Function,Integer> counts;
        final boolean composition;
        final Map<Key,Mir.Function> pending=new LinkedHashMap<>();
        final Set<Mir.Function> active=Collections.newSetFromMap(new IdentityHashMap<>());
        final Map<Key,Integer> depths=new HashMap<>(), pendingDepths=new HashMap<>();
        final ArrayDeque<Integer> depthStack=new ArrayDeque<>();
        Resolver(Mir.Module module, IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function> targets,
                 IdentityHashMap<Mir.Function,Integer> indices, Map<Key,Mir.Function> variants,
                 IdentityHashMap<Mir.Function,Integer> counts, boolean composition) {
            this.module=module;this.targets=targets;this.indices=indices;this.variants=variants;this.counts=counts;this.composition=composition;
        }
        Mir.Function root(Key key,Map<String,IrType> bindings) {
            pending.clear();pendingDepths.clear();active.clear();depthStack.clear();
            var result=resolve(key,bindings);
            if(result!=null)for(var e:pending.entrySet()) {
                variants.put(e.getKey(),e.getValue());depths.put(e.getKey(),pendingDepths.get(e.getKey()));counts.merge(e.getKey().function(),1,Integer::sum);
            }
            pending.clear();pendingDepths.clear();active.clear();depthStack.clear();return result;
        }
        boolean represented(Mir.Function fn) {
            var syntax=fn.hirSource.symbol().syntax;
            return syntax.typeParameters.stream().allMatch(t->t.equals(syntax.declaredReturnType)
                ||syntax.parameters.stream().anyMatch(p->t.equals(p.typeName)));
        }
        private void recordChild(int depth) {
            if(!depthStack.isEmpty())depthStack.push(Math.max(depthStack.pop(),depth+1));
        }
        Mir.Function resolve(Key key,Map<String,IrType> bindings) {
            var target=key.function();
            if(active.contains(target))return null;
            var existing=variants.get(key);var depth=depths.get(key);
            if(existing==null){existing=pending.get(key);depth=pendingDepths.get(key);}
            if(existing!=null) {
                if(active.size()+depth>MAX_DEPTH)return null;
                recordChild(depth);return existing;
            }
            if(active.size()>=MAX_DEPTH||variants.size()+pending.size()+active.size()>=MAX_PER_MODULE
                ||counts.getOrDefault(target,0)+pending.keySet().stream().filter(k->k.function()==target).count()>=MAX_PER_FUNCTION)return null;
            String name="$irk$generic$"+indices.get(target)+"$"+key.parameters().stream().map(IrType::descriptor).reduce("",String::concat)+"$"+key.result().descriptor();
            active.add(target);depthStack.push(1);
            Mir.Function variant;int variantDepth;
            try {
                variant=clonePrimitive(target,key,name,this,bindings);
                variantDepth=depthStack.peek();
                if(variant!=null){pending.put(key,variant);pendingDepths.put(key,variantDepth);}
            } finally {active.remove(target);depthStack.pop();}
            if(variant!=null)recordChild(variantDepth);
            return variant;
        }
        Nested nested(Mir.CallInstr call, Map<String,IrType> parent) {
            if(!composition||call.receiver()!=null||call.isVirtual()||call.javaMethod()!=null||call.rawCall()==null
                ||call.irkutTarget()==null||!"<module>".equals(call.targetOwner())||call.result()==null
                ||call.invocationPlan()==null||call.invocationPlan().hasOmissions()||call.invocationPlan().target()!=call.irkutTarget())return null;
            var target=targets.get(call.irkutTarget());if(target==null||!represented(target))return null;
            var syntax=call.irkutTarget().syntax;
            if(!syntax.typeBounds.isEmpty()||syntax.nativeSpec!=null||call.irkutTarget().hasDefaults()||!target.exceptionEdges.isEmpty()
                ||target.parameters.size()!=call.arguments().size()||target.parameters.size()!=syntax.parameters.size())return null;
            Map<String,IrType> bindings=new LinkedHashMap<>();
            for(var t:syntax.typeParameters) {
                String bound=call.rawCall().typeBindings.get(t);
                if(bound==null)return null;
                IrType resolved=parent.get(bound);if(resolved==null)resolved=primitive(bound);
                if(resolved==null)return null;bindings.put(t,resolved);
            }
            var args=new ArrayList<IrType>();var seen=new HashSet<Integer>();
            for(int i=0;i<target.parameters.size();i++) {
                var original=target.parameters.get(i).type();var formal=syntax.parameters.get(i).typeName;
                var expected=bindings.getOrDefault(formal,original);
                int at=call.invocationPlan().argumentForParameter(i);
                if(!expected.isPrimitive()||at<0||at>=call.arguments().size()||!seen.add(at))return null;
                var actual=call.arguments().get(at).type();
                if(!actual.equals(expected)&&!(actual.equals(IrType.OBJECT)&&bindings.containsKey(formal)))return null;
                args.add(expected);
            }
            var ret=bindings.getOrDefault(syntax.declaredReturnType,target.returnType);
            if(!ret.isPrimitive()||(!call.result().type().equals(ret)&&!(call.result().type().equals(IrType.OBJECT)&&bindings.containsKey(syntax.declaredReturnType))))return null;
            return new Nested(new Key(target,List.copyOf(args),ret),Map.copyOf(bindings));
        }
    }

    private static boolean primitiveBox(Mir.Instr instr) {
        return instr instanceof Mir.ConvertInstr box&&!box.numericCast()&&box.targetType().equals(IrType.OBJECT)
            &&box.result().type().equals(IrType.OBJECT)&&box.source().type().isPrimitive();
    }

    private static Mir.Function clonePrimitive(Mir.Function fn,Key key,String name,Resolver resolver,Map<String,IrType> bindings) {
        if(fn.blocks.size()>24||fn.blocks.stream().mapToInt(b->b.instructions.size()).sum()>160)return null;
        Map<Integer,Mir.Value> values=new HashMap<>();
        var params=new ArrayList<Mir.Value>();
        Map<Integer,Nested> nested=new HashMap<>();
        for(int i=0;i<fn.parameters.size();i++) {
            var old=fn.parameters.get(i); var v=new Mir.Value(old.id(),key.parameters().get(i),old.debugName());
            values.put(v.id(),v);params.add(v);
        }
        for(var block:fn.blocks)for(var instr:block.instructions) {
            if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(block.id))continue;
            if(instr instanceof Mir.DebugBindInstr||instr instanceof Mir.DebugScopeInstr)continue;
            if(instr instanceof Mir.CopyInstr cp) {
                if(!cp.result().type().equals(cp.source().type()))return null;
                continue;
            }
            if(resolver.composition&&resolver.represented(fn)&&primitiveBox(instr)) {
                var box=(Mir.ConvertInstr)instr;
                values.put(box.result().id(),new Mir.Value(box.result().id(),box.source().type(),box.result().debugName()));
                continue;
            }
            if(instr instanceof Mir.CallInstr call) {
                if(!resolver.composition||!resolver.represented(fn))return null;
                var callee=resolver.nested(call,bindings);if(callee==null)return null;
                nested.put(call.result().id(),callee);
                values.put(call.result().id(),new Mir.Value(call.result().id(),callee.key().result(),call.result().debugName()));
                continue;
            }
            if(!(instr instanceof Mir.ConstInstr||instr instanceof Mir.UnaryInstr||instr instanceof Mir.BinaryInstr||instr instanceof Mir.ConvertInstr)
                ||instr.result()==null||!instr.result().type().isPrimitive()||IrVerifier.operandsOf(instr).stream().anyMatch(v->!v.type().isPrimitive()))return null;
            values.put(instr.result().id(),instr.result());
        }
        boolean changed;
        do {
            changed=false;
            for(var block:fn.blocks) {
                if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(block.id))continue;
                for(var phi:block.phis)if(!values.containsKey(phi.result().id())) {
                    var incoming=phi.incomingByBlock().values().stream().map(v->values.get(v.id())).toList();
                    var known=incoming.stream().filter(java.util.Objects::nonNull).toList();
                    if(known.isEmpty())continue;
                    var t=known.getFirst().type();
                    if(known.stream().anyMatch(v->!v.type().equals(t)))return null;
                    values.put(phi.result().id(),new Mir.Value(phi.result().id(),t,phi.result().debugName()));changed=true;
                }
                for(var instr:block.instructions)if(instr instanceof Mir.CopyInstr cp&&!values.containsKey(cp.result().id())) {
                    var source=values.get(cp.source().id());if(source==null)continue;
                    values.put(cp.result().id(),new Mir.Value(cp.result().id(),source.type(),cp.result().debugName()));changed=true;
                }
            }
        }while(changed);
        var blocks=new ArrayList<Mir.Block>();
        for(var old:fn.blocks) {
            var block=new Mir.Block(old.id,old.label);
            block.predecessors.addAll(old.predecessors);
            if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(old.id)) {
                if(!old.allSuccessorIds().isEmpty())return null;
                block.terminator=new Mir.UnreachableTerm(0);blocks.add(block);continue;
            }
            for(var phi:old.phis) {
                var result=values.get(phi.result().id());if(result==null)return null;
                Map<Integer,Mir.Value> incoming=new LinkedHashMap<>();
                for(var entry:phi.incomingByBlock().entrySet()) {
                    var v=values.get(entry.getValue().id());if(v==null||!v.type().equals(result.type()))return null;
                    incoming.put(entry.getKey(),v);
                }
                block.phis.add(new Mir.Phi(result,phi.variableName(),incoming));
            }
            for(var instr:old.instructions) {
                if(instr instanceof Mir.DebugBindInstr||instr instanceof Mir.DebugScopeInstr)continue;
                if(instr instanceof Mir.CopyInstr cp) {
                    var r=values.get(cp.result().id());var source=values.get(cp.source().id());if(r==null||source==null)return null;
                    block.instructions.add(new Mir.CopyInstr(cp.line(),r,source));
                }else if(resolver.composition&&primitiveBox(instr)) {
                    var box=(Mir.ConvertInstr)instr;
                    var r=values.get(box.result().id());var source=values.get(box.source().id());
                    if(r==null||source==null||!r.type().equals(source.type()))return null;
                    block.instructions.add(new Mir.CopyInstr(box.line(),r,source));
                }else if(instr instanceof Mir.CallInstr call) {
                    var callee=nested.get(call.result().id());if(callee==null)return null;
                    var args=new ArrayList<Mir.Value>();
                    for(int i=0;i<callee.key().parameters().size();i++) {
                        var actual=values.get(call.arguments().get(call.invocationPlan().argumentForParameter(i)).id());
                        if(actual==null||!actual.type().equals(callee.key().parameters().get(i)))return null;
                        args.add(actual);
                    }
                    var variant=resolver.resolve(callee.key(),callee.bindings());if(variant==null)return null;
                    block.instructions.add(new Mir.CallInstr(call.line(),values.get(call.result().id()),resolver.module.entryInternalName(),variant.name,null,List.copyOf(args),false,null,null,null,null));
                }else {
                    if(IrVerifier.operandsOf(instr).stream().anyMatch(v->!v.equals(values.get(v.id()))))return null;
                    block.instructions.add(instr);
                }
            }
            if(old.terminator instanceof Mir.ReturnTerm ret) {
                var value=ret.value()==null?null:values.get(ret.value().id());if(value==null||!value.type().equals(key.result()))return null;
                block.terminator=new Mir.ReturnTerm(ret.line(),value);
            }else if(old.terminator instanceof Mir.BranchTerm branch) {
                var cond=values.get(branch.condition().id());if(!IrType.BOOL.equals(cond==null?null:cond.type()))return null;
                block.terminator=new Mir.BranchTerm(branch.line(),cond,branch.trueBlockId(),branch.falseBlockId());
            }else if(resolver.composition&&old.terminator instanceof Mir.SwitchTerm sw) {
                var selector=values.get(sw.selector().id());if(selector==null||!selector.equals(sw.selector()))return null;
                block.terminator=new Mir.SwitchTerm(sw.line(),selector,sw.defaultBlockId(),sw.cases(),sw.tableSwitch());
            }else if(old.terminator instanceof Mir.JumpTerm||old.terminator instanceof Mir.UnreachableTerm)block.terminator=old.terminator;
            else return null;
            blocks.add(block);
        }
        var variant=new Mir.Function(name,null,true,false,params,key.result(),blocks,fn.entryBlockId,fn.nextValueId,List.of(),null);
        variant.dominatorTree=fn.dominatorTree;variant.loopTree=fn.loopTree;
        return IrVerifier.verifyFunction(variant).isEmpty()?variant:null;
    }

    private static IrType primitive(String name) {
        if(name==null)return null;
        return switch(name) {
            case "логическое"->IrType.BOOL;case "байт"->IrType.BYTE;case "целое16"->IrType.SHORT;case "символ"->IrType.CHAR;
            case "целое32"->IrType.INT;case "целое64"->IrType.LONG;case "дробное32"->IrType.FLOAT;case "дробное64"->IrType.DOUBLE;
            default->null;
        };
    }
}
