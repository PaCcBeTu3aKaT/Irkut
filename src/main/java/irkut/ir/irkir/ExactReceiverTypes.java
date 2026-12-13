package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import java.util.HashMap;
import java.util.Map;

final class ExactReceiverTypes {
    private ExactReceiverTypes() {}
    static Map<Integer,Hir.ClassDecl> analyze(Mir.Function fn, Map<String,Hir.ClassDecl> classes) { return analyze(fn,classes,false); }
    static Map<Integer,Hir.ClassDecl> analyze(Mir.Function fn, Map<String,Hir.ClassDecl> classes, boolean hierarchy) {
        var types=new HashMap<Integer,Hir.ClassDecl>();
        for(var b:fn.blocks)for(var ins:b.instructions)if(ins instanceof Mir.NewObjectInstr n&&n.rawNewObj()!=null&&n.rawNewObj().javaConstructor==null) {
            String owner=n.rawNewObj().target==null?GenericTypes.raw(n.className()):n.rawNewObj().target.ownerClass;
            var cls=classes.get(owner);
            if(cls!=null&&!cls.isInterface()&&!cls.isAbstract()&&!cls.isEnum()&&!cls.symbol().syntax.anonymousType
                &&(n.result().type().descriptor().equals("L"+cls.internalName()+";")||cls.name().equals(n.result().type().className())))types.put(n.result().id(),cls);
        }
        var byInternal = new HashMap<String, Hir.ClassDecl>();
        for (var cls : classes.values()) byInternal.put(cls.internalName(), cls);
        for (var b : fn.blocks) for (var ins : b.instructions)
            if (ins instanceof Mir.CallInstr call && (GenericClassStorage.factoryCall(call) || MultiGenericClassStorage.factoryCall(call))) {
                var cls = byInternal.get(call.targetOwner());
                if (cls != null && cls.isFinal() && (call.result().type().descriptor().equals("L" + cls.internalName() + ";")
                        || cls.name().equals(call.result().type().className()))) types.put(call.result().id(), cls);
            }
        boolean changed;
        do {
            changed=false;
            for(var b:fn.blocks) {
                for(var phi:b.phis)if(!types.containsKey(phi.result().id())&&phi.result().type().isReference()&&!phi.incomingByBlock().isEmpty()) {
                    var incoming=phi.incomingByBlock().values().stream().map(v->types.get(v.id())).toList();
                    var first=incoming.getFirst();if(first!=null&&incoming.stream().allMatch(v->v==first)){types.put(phi.result().id(),first);changed=true;}
                }
                for(var ins:b.instructions) {
                    Mir.Value source=null;
                    if(ins instanceof Mir.CopyInstr c&&c.result().type().isReference()
                            &&(c.source().type().equals(c.result().type()) || hierarchy&&c.source().type().isReference()
                                && ExactVirtualTargets.identityConversion(types.get(c.source().id()),c.result().type(),classes)))source=c.source();
                    else if(ins instanceof Mir.ConvertInstr c&&!c.numericCast()&&c.source().type().isReference()
                            &&(c.targetType().equals(IrType.OBJECT) || hierarchy
                                && ExactVirtualTargets.identityConversion(types.get(c.source().id()),c.targetType(),classes)))source=c.source();
                    if(source!=null&&!types.containsKey(ins.result().id())&&types.containsKey(source.id())){types.put(ins.result().id(),types.get(source.id()));changed=true;}
                }
            }
        }while(changed);
        return Map.copyOf(types);
    }
}
