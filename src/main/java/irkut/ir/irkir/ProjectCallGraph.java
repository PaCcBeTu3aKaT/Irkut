package irkut.ir.irkir;

import irkut.interop.JavaInterop;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Attributes;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ProjectCallGraph {
    private ProjectCallGraph() {}
    private static final int TYPE_BUDGET=256, BODY_BUDGET=128, MAX_DEPTH=8, MAX_CODE=2048;
    private record Key(String owner,String name,String descriptor) {
        @Override public String toString(){return owner+"::"+name+descriptor;}
    }
    private record Closure(boolean closed,Set<String> concrete) {}
    private record Pending(Key key,int depth) {}
    private static String module(Mir.Function fn,Hir.Module hir,Map<String,Hir.ClassDecl> classes) {
        if(fn.ownerClass!=null && classes.containsKey(fn.ownerClass)) {
            var name=classes.get(fn.ownerClass).symbol().syntax.module;
            if(!name.isEmpty())return name;
        }
        if(fn.hirSource!=null&&fn.hirSource.symbol()!=null) {
            var name=fn.hirSource.symbol().syntax.module;
            if(!name.isEmpty())return name;
        }
        return hir.moduleName();
    }
    private static String canonical(IrType type,Map<String,Hir.ClassDecl> classes) {
        String desc=type.descriptor();int at=desc.indexOf('L');
        if(at>=0&&desc.endsWith(";")) {
            var cls=classes.get(desc.substring(at+1,desc.length()-1));
            if(cls!=null)return desc.substring(0,at+1)+cls.internalName()+";";
        }
        return desc;
    }
    private static String descriptor(Mir.Function fn,Map<String,Hir.ClassDecl> classes) {
        var out=new StringBuilder("(");
        for(int i=fn.isStatic?0:1;i<fn.parameters.size();i++)out.append(canonical(fn.parameters.get(i).type(),classes));
        return out.append(')').append(canonical(fn.returnType,classes)).toString();
    }
    private static String owner(Mir.Function fn,Mir.Module module,Map<String,Hir.ClassDecl> classes) {
        var cls=classes.get(fn.ownerClass);
        return cls==null?module.entryInternalName():cls.internalName();
    }
    private static final class BinaryIndex {
        final JavaInterop interop;
        final Map<String,ClassModel> models=new HashMap<>();
        final Set<String> missing=new HashSet<>();
        final Set<String> virtualOwners=new TreeSet<>();
        BinaryIndex(JavaInterop interop){this.interop=interop;}
        ClassModel model(String type) {
            if(type==null || type.startsWith("[") || missing.contains(type))return null;
            if(models.containsKey(type))return models.get(type);
            if(models.size()+missing.size()>=TYPE_BUDGET)return null;
            ClassModel m;
            try{m=interop.classModel(type).orElse(null);}catch(RuntimeException e){m=null;}
            if(m==null||!type.equals(m.thisClass().asInternalName())){missing.add(type);return null;}
            models.put(type,m);return m;
        }
        final Map<String,Closure> closures=new HashMap<>();
        private record TypeDepth(String type,int depth) {}
        Closure closure(String root) {
            var cached=closures.get(root);if(cached!=null)return cached;
            var concrete=new TreeSet<String>();var visited=new HashSet<String>();var pending=new ArrayDeque<TypeDepth>();
            pending.add(new TypeDepth(root,0));boolean closed=true;
            while(!pending.isEmpty()) {
                var item=pending.removeFirst();String type=item.type;
                if(!visited.add(type))continue;
                if(item.depth>MAX_DEPTH){closed=false;continue;}
                var m=model(type);if(m==null){closed=false;continue;}
                int flags=m.flags().flagsMask();
                if((flags&0x0600)==0)concrete.add(type);
                if((flags&0x0010)!=0)continue;
                var permitted=m.findAttribute(Attributes.permittedSubclasses()).orElse(null);
                if(permitted==null||permitted.permittedSubclasses().isEmpty()){closed=false;continue;}
                for(var entry:permitted.permittedSubclasses()) {
                    var child=entry.asInternalName();var cm=model(child);
                    if(cm==null || !(cm.superclass().map(c->c.asInternalName().equals(type)).orElse(false)
                            ||cm.interfaces().stream().anyMatch(c->c.asInternalName().equals(type)))){closed=false;continue;}
                    pending.add(new TypeDepth(child,item.depth+1));
                }
            }
            var result=new Closure(closed,concrete);closures.put(root,result);return result;
        }
        MethodModel method(Key key) {
            var m=model(key.owner);if(m==null)return null;
            var matches=m.methods().stream().filter(x->x.methodName().stringValue().equals(key.name)
                    &&x.methodType().stringValue().equals(key.descriptor)).toList();
            return matches.size()==1?matches.getFirst():null;
        }
        Key classTarget(String receiver,Key declared) {
            var visited=new HashSet<String>();
            for(String type=receiver;type!=null&&visited.add(type)&&visited.size()<=MAX_DEPTH;) {
                var m=model(type);if(m==null)return null;
                var key=new Key(type,declared.name,declared.descriptor);var method=method(key);
                if(method!=null) {
                    int flags=method.flags().flagsMask();
                    if((flags&0x0408)!=0 || (flags&0x0001)==0)return null;
                    return key;
                }
                type=m.superclass().map(c->c.asInternalName()).orElse(null);
            }
            return null;
        }
    }
    private static boolean platform(String owner){return owner.startsWith("java/")||owner.startsWith("jdk/")||owner.startsWith("javax/")||owner.startsWith("sun/");}
    private static void binaryEdge(StringBuilder out,String caller,Key key,boolean virtual,BinaryIndex index,
                                   Set<String> allocated,ArrayDeque<Pending> pending,int depth) {
        if(!virtual) {
            out.append("  binary-edge ").append(caller).append(" -> ").append(key).append(" direct-symbolic fallback=linkage\n");
            pending.add(new Pending(key,depth));return;
        }
        index.virtualOwners.add(key.owner);
        var declared=index.method(key);
        boolean finalMethod=declared!=null&&(declared.flags().flagsMask()&0x0019)==0x0011;
        var closure=index.closure(key.owner);
        var candidates=new TreeSet<String>();
        boolean resolved=true;
        if(finalMethod){candidates.add(key.toString());pending.add(new Pending(key,depth));}
        else for(var receiver:closure.concrete) {
            var target=index.classTarget(receiver,key);
            if(target==null){resolved=false;continue;}
            candidates.add(target.toString());pending.add(new Pending(target,depth));
        }
        var observed=closure.concrete.stream().filter(allocated::contains).sorted().toList();
        out.append("  binary-edge ").append(caller).append(" -> ").append(key)
            .append(" hierarchy=").append(closure.closed?"closed":"open")
            .append(" concrete=").append(closure.concrete)
            .append(" allocated=").append(observed)
            .append(" candidates=").append(candidates)
            .append(" fallback=").append(finalMethod||closure.closed&&resolved&&!candidates.isEmpty()?"linkage":"unknown")
            .append('\n');
    }
    public static String dump(Mir.Module module,Hir.Module hir,CallGraph.Result graph,JavaInterop interop) {
        var out=new StringBuilder("=== Project CallGraph (source modules + bounded binary inventory; open-world safe) ===\n");
        var classes=new HashMap<String,Hir.ClassDecl>();for(var cls:hir.classes())classes.put(cls.name(),cls);
        var labels=new IdentityHashMap<Mir.Function,String>();
        var allocated=new TreeSet<String>();
        var modules=new TreeSet<String>();
        for(var fn:module.functions()) {
            var mod=module(fn,hir,classes);modules.add(mod);
            labels.put(fn,mod+"|"+owner(fn,module,classes)+"::"+fn.name+descriptor(fn,classes));
            for(var b:fn.blocks)for(var ins:b.instructions)if(ins instanceof Mir.NewObjectInstr n&&n.rawNewObj()!=null) {
                var raw=n.rawNewObj();
                if(raw.javaConstructor!=null)allocated.add(raw.javaConstructor.owner());
                else {var cls=classes.get(raw.target==null?irkut.semantic.GenericTypes.raw(n.className()):raw.target.ownerClass);if(cls!=null)allocated.add(cls.internalName());}
            }
        }
        out.append("  source-modules ").append(modules).append('\n');
        out.append("  source-allocations ").append(allocated).append('\n');
        var facts=ProjectReceiverTypes.analyze(module,classes);
        for(var node:graph.nodes()) {
            var label=labels.get(node.function());
            out.append("  source-node ").append(label).append(" effects=").append(node.bodyEffects()).append('\n');
            var result=facts.returns().get(node.function());if(result!=null) {
                if(result.size()==1)out.append("    exact-return ").append(result.iterator().next().internalName()).append('\n');
                else out.append("    receiver-return-set ").append(result.stream().map(Hir.ClassDecl::internalName).sorted().toList()).append('\n');
            }
            for(var site:node.sites()) {
                boolean open=site.dispatch()==CallGraph.Dispatch.OPEN_VIRTUAL || site.dispatch()==CallGraph.Dispatch.DYNAMIC;
                out.append("    source-edge ").append(site.dispatch()).append(" -> ")
                    .append(site.declaration()==null?site.target():labels.get(site.declaration()))
                    .append(" fallback=").append(open||site.declaration()==null).append('\n');
            }
        }
        var index=new BinaryIndex(interop);var pending=new ArrayDeque<Pending>();
        for(var fn:module.functions())for(var b:fn.blocks)for(var ins:b.instructions) {
            if(ins instanceof Mir.CallInstr call&&call.javaMethod()!=null) {
                var j=call.javaMethod();binaryEdge(out,labels.get(fn),new Key(j.owner(),j.name(),j.descriptor()),!j.isStatic()&&call.isVirtual(),index,allocated,pending,0);
            } else if(ins instanceof Mir.NewObjectInstr n&&n.rawNewObj()!=null&&n.rawNewObj().javaConstructor!=null) {
                var ctor=n.rawNewObj().javaConstructor;binaryEdge(out,labels.get(fn),new Key(ctor.owner(),"<init>",ctor.descriptor()),false,index,allocated,pending,0);
            }
        }
        var visited=new HashSet<Key>();var binaryAllocated=new TreeSet<String>();int bodies=0;
        while(!pending.isEmpty()) {
            var item=pending.removeFirst();var key=item.key;
            if(!visited.add(key))continue;
            if(platform(key.owner)||item.depth>MAX_DEPTH||bodies>=BODY_BUDGET) {
                out.append("  binary-node ").append(key).append(" opaque=platform-or-budget\n");continue;
            }
            var method=index.method(key);var code=method==null?null:method.code().orElse(null);
            if(code==null){out.append("  binary-node ").append(key).append(" opaque=missing-or-no-body\n");continue;}
            var elements=code.elementList();
            if(elements.size()>MAX_CODE){out.append("  binary-node ").append(key).append(" opaque=code-budget\n");continue;}
            bodies++;out.append("  binary-node ").append(key).append(" effects=unknown\n");
            for(var el:elements) {
                if(el instanceof NewObjectInstruction n)binaryAllocated.add(n.className().asInternalName());
                else if(el instanceof InvokeInstruction i)binaryEdge(out,key.toString(),new Key(i.owner().asInternalName(),i.name().stringValue(),i.type().stringValue()),
                    i.opcode()==Opcode.INVOKEVIRTUAL||i.opcode()==Opcode.INVOKEINTERFACE,index,allocated,pending,item.depth+1);
                else if(el instanceof InvokeDynamicInstruction)out.append("  binary-edge ").append(key).append(" -> invokedynamic fallback=unknown\n");
            }
        }
        out.append("  binary-allocations ").append(binaryAllocated).append('\n');
        var allAllocated=new TreeSet<>(allocated);allAllocated.addAll(binaryAllocated);
        for(var type:index.virtualOwners) {
            var closure=index.closure(type);
            out.append("  hierarchy ").append(type).append(" closed=").append(closure.closed)
                .append(" concrete=").append(closure.concrete).append(" observed-allocated=")
                .append(closure.concrete.stream().filter(allAllocated::contains).sorted().toList())
                .append(" allocation-pruning=false\n");
        }
        out.append("  binary-budget bodies=").append(bodies).append('/').append(BODY_BUDGET).append(" types=").append(index.models.size()+index.missing.size()).append('/').append(TYPE_BUDGET).append('\n');
        out.append("  allocation-inventory is observational; external inputs and loading may introduce other receivers\n");
        return out.toString();
    }
}
