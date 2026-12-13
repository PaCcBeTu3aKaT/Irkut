package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

final class ProjectReceiverTypes {
    private ProjectReceiverTypes() {}
    private static final int MAX_TYPES=8, MAX_ROUNDS=8;
    record Facts(Map<Mir.Function,Set<Hir.ClassDecl>> returns,
                 Map<Mir.Function,Map<Integer,Set<Hir.ClassDecl>>> receivers,
                 Map<Mir.Function,Map<Integer,Hir.ClassDecl>> exact) {}

    private static boolean compatible(Set<Hir.ClassDecl> types,IrType target,Map<String,Hir.ClassDecl> classes) {
        return types!=null&&!types.isEmpty()&&types.stream().allMatch(c->ExactVirtualTargets.identityConversion(c,target,classes));
    }
    private static Map<Integer,Set<Hir.ClassDecl>> flow(Mir.Function fn,Map<String,Hir.ClassDecl> classes,
            ModuleCallTargets targets,Map<Mir.Function,Set<Hir.ClassDecl>> returns) {
        var values=new HashMap<Integer,Set<Hir.ClassDecl>>();
        ExactReceiverTypes.analyze(fn,classes,true).forEach((id,cls)->values.put(id,Set.of(cls)));
        for(var b:fn.blocks)for(var ins:b.instructions)if(ins instanceof Mir.CallInstr call) {
            var target=targets.resolve(call);var set=target==null?null:returns.get(target);
            if(set!=null&&compatible(set,call.result().type(),classes))values.put(call.result().id(),set);
        }
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks) {
                for(var phi:b.phis)if(!values.containsKey(phi.result().id())&&phi.result().type().isReference()&&!phi.incomingByBlock().isEmpty()) {
                    var union=new HashSet<Hir.ClassDecl>();boolean valid=true;
                    for(var incoming:phi.incomingByBlock().values()) {
                        var set=values.get(incoming.id());if(set==null){valid=false;break;}
                        union.addAll(set);if(union.size()>MAX_TYPES){valid=false;break;}
                    }
                    if(valid&&compatible(union,phi.result().type(),classes)){values.put(phi.result().id(),Set.copyOf(union));changed=true;}
                }
                for(var ins:b.instructions) {
                    Mir.Value source=null;
                    if(ins instanceof Mir.CopyInstr c&&c.source().type().isReference()&&c.result().type().isReference())source=c.source();
                    else if(ins instanceof Mir.ConvertInstr c&&!c.numericCast()&&c.source().type().isReference()&&c.targetType().isReference())source=c.source();
                    if(source==null||values.containsKey(ins.result().id()))continue;
                    var set=values.get(source.id());
                    if(compatible(set,ins.result().type(),classes)){values.put(ins.result().id(),set);changed=true;}
                }
            }
        }while(changed);
        return Map.copyOf(values);
    }
    static Facts analyze(Mir.Module module, Map<String,Hir.ClassDecl> classes) {
        var targets = new ModuleCallTargets(module);
        var returns = new IdentityHashMap<Mir.Function,Set<Hir.ClassDecl>>();
        for (int round=0; round<MAX_ROUNDS; round++) {
            var next = new IdentityHashMap<>(returns);
            for (var fn:module.functions()) {
                if (returns.containsKey(fn) || !targets.unique(fn) || !fn.isStatic || fn.ownerClass!=null
                        || fn.isConstructor || !fn.returnType.isReference() || fn.returnType.nullable()
                        || fn.hirSource==null || !fn.hirSource.typeParameters().isEmpty()
                        || fn.hirSource.symbol().hasDefaults() || fn.hirSource.symbol().syntax.nativeSpec!=null
                        || !fn.hirSource.symbol().syntax.annotations.isEmpty() || !fn.exceptionEdges.isEmpty()) continue;
                var values=flow(fn,classes,targets,returns);
                var result=new HashSet<Hir.ClassDecl>();boolean valid=true;
                for(var b:fn.blocks) if(b.terminator instanceof Mir.ReturnTerm ret) {
                    var found=ret.value()==null?null:values.get(ret.value().id());
                    if(!compatible(found,fn.returnType,classes)){valid=false;break;}
                    result.addAll(found);if(result.size()>MAX_TYPES){valid=false;break;}
                }
                if(valid&&!result.isEmpty())next.put(fn,Set.copyOf(result));
            }
            if(next.size()==returns.size())break;
            returns=next;
        }
        var receivers=new IdentityHashMap<Mir.Function,Map<Integer,Set<Hir.ClassDecl>>>();
        var exact=new IdentityHashMap<Mir.Function,Map<Integer,Hir.ClassDecl>>();
        for(var fn:module.functions()) {
            var set=flow(fn,classes,targets,returns);receivers.put(fn,set);
            var singles=new HashMap<Integer,Hir.ClassDecl>();
            set.forEach((id,types)->{if(types.size()==1)singles.put(id,types.iterator().next());});
            exact.put(fn,Map.copyOf(singles));
        }
        return new Facts(Map.copyOf(returns),Map.copyOf(receivers),Map.copyOf(exact));
    }
    static SemanticAnalyzer.FunctionSymbol commonTarget(Mir.CallInstr call,Set<Hir.ClassDecl> types,Map<String,Hir.ClassDecl> classes) {
        if(types==null||types.isEmpty())return null;
        SemanticAnalyzer.FunctionSymbol result=null;
        for(var type:types) {
            var target=ExactVirtualTargets.resolve(call,type,classes);
            if(target==null||result!=null&&result!=target)return null;
            result=target;
        }
        return result;
    }
}
