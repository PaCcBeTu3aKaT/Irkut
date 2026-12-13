package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class ProjectRta {
    private ProjectRta() {}
    private static final int MAX_FUNCTIONS = 256, MAX_TYPES = 128, MAX_SITES = 4096, MAX_ROUNDS = 64, MAX_DECLARATIONS = 512;
    private record Virtual(Mir.Function caller, Mir.Block block, Mir.CallInstr call, Hir.ClassDecl owner) {}
    private static final class Analysis {
        final Mir.Module module;
        final CallGraph.Index index;
        final Set<Mir.Function> reached = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Mir.Function> scanned = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Hir.ClassDecl> allocated = new LinkedHashSet<>();
        final List<Virtual> virtual = new ArrayList<>();
        final Set<String> reasons = new TreeSet<>();
        int sites, rounds;
        Analysis(Mir.Module module, Hir.Module hir) {
            this.module = module; index = new CallGraph.Index(module,hir,true,true);
        }
        String label(Mir.Function f) {return index.names.getOrDefault(f,f.name);}
        void reach(Mir.Function f) {
            if(f==null){reasons.add("unknown-target");return;}
            if(!reached.contains(f)&&reached.size()>=MAX_FUNCTIONS){reasons.add("function-budget");return;}
            reached.add(f);
        }
        boolean localHierarchy(Hir.ClassDecl c, Set<Hir.ClassDecl> seen) {
            if(c==null)return false;
            if(!seen.add(c))return true;
            if(c.isEnum()||!c.typeParameters().isEmpty()||c.symbol().syntax.anonymousType||c.symbol().externalParent!=null||!c.symbol().externalInterfaces.isEmpty()
                ||c.methods().stream().anyMatch(m->m.name().equals("<clinit>")))return false;
            if(c.symbol().parent!=null&&!localHierarchy(index.classes.get(c.symbol().parent.syntax.name),seen))return false;
            for(var i:c.symbol().interfaces)if(!localHierarchy(index.classes.get(i.syntax.name),seen))return false;
            return true;
        }
        void allocate(Mir.NewObjectInstr n) {
            var raw=n.rawNewObj();
            if(raw==null||raw.javaConstructor!=null){reasons.add("external-allocation");return;}
            var cls=index.classes.get(raw.target==null?GenericTypes.raw(n.className()):raw.target.ownerClass);
            if(cls==null||cls.isAbstract()||cls.isInterface()||!localHierarchy(cls,new LinkedHashSet<>())){reasons.add("opaque-allocation-or-initializer");return;}
            if(!allocated.contains(cls)&&allocated.size()>=MAX_TYPES){reasons.add("type-budget");return;}
            allocated.add(cls);
        }
        boolean objectInit(Mir.Instr ins) {
            return ins instanceof Mir.ConstructorInitInstr ci && ci.owner().equals("java/lang/Object") && ci.arguments().isEmpty() && !ci.enumSuper() && !ci.enumPrefix()
                || ins instanceof Mir.ForwardCtorInstr fc && fc.owner().equals("java/lang/Object") && fc.arguments().isEmpty() && !fc.useDefaults() && !fc.enumPrefix();
        }
        boolean safeData(Mir.Instr ins) {
            if(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.DebugScopeInstr||ins instanceof Mir.CopyInstr||ins instanceof Mir.CheckNotNullInstr)return true;
            if(ins instanceof Mir.InstanceOfInstr c)return index.classes.values().stream().anyMatch(t->t.internalName().equals(c.jvmInternal()));
            if(ins instanceof Mir.ConstInstr c)return c.literal()==null||c.result().type().isPrimitive();
            if(ins instanceof Mir.ConvertInstr c)return c.source().type().isReference()&&c.targetType().isReference()||ScalarInstructionCloner.scalarInstruction(c);
            return ScalarInstructionCloner.scalarInstruction(ins);
        }
        void scan(Mir.Function f) {
            if(!scanned.add(f))return;
            if(!f.exceptionEdges.isEmpty()){reasons.add("protected-cfg");return;}
            var h=f.hirSource;
            if(h==null||!h.typeParameters().isEmpty()||h.symbol()!=null&&(h.symbol().syntax.nativeSpec!=null||!h.symbol().syntax.annotations.isEmpty())){reasons.add("opaque-function");return;}
            if(f.ownerClass!=null&&!f.ownerClass.equals(module.entryInternalName())&&!localHierarchy(index.classes.get(f.ownerClass),new LinkedHashSet<>())){reasons.add("opaque-owner");return;}
            for(var b:f.blocks) {
                if(f.dominatorTree!=null&&!f.dominatorTree.isReachable(b.id))continue;
                for(var ins:b.instructions) {
                    if(++sites>MAX_SITES){reasons.add("site-budget");return;}
                    if(ins instanceof Mir.NewObjectInstr n)allocate(n);
                    if(objectInit(ins))continue;
                    var site=CallGraph.site(f,b,ins,module,index);
                    if(site==null){if(!safeData(ins))reasons.add("opaque-instruction:"+ins.getClass().getSimpleName());continue;}
                    if(ins instanceof Mir.CallInstr c&&site.dispatch()==CallGraph.Dispatch.OPEN_VIRTUAL) {
                        var owner=c.irkutTarget()==null?null:index.classes.get(c.irkutTarget().ownerClass);
                        if(owner==null||c.receiver()==null||!localHierarchy(owner,new LinkedHashSet<>()))reasons.add("opaque-virtual-owner");
                        else virtual.add(new Virtual(f,b,c,owner));
                        continue;
                    }
                    switch(site.dispatch()) {
                        case STATIC,SPECIAL,FINAL,EXACT_RECEIVER,PROJECT_MONOTARGET,CONSTRUCTOR -> reach(site.declaration());
                        default -> reasons.add("open-edge:"+site.dispatch());
                    }
                }
            }
        }
        Mir.Function target(Virtual v,Hir.ClassDecl type) {
            var symbol=ExactVirtualTargets.resolve(v.call,type,index.classes);
            return symbol==null?null:index.primary.get(symbol);
        }
        List<Hir.ClassDecl> candidates(Virtual v,boolean rta) {
            return (rta?allocated:index.classes.values()).stream().filter(c->!c.isAbstract()&&!c.isInterface()&&ExactVirtualTargets.subtype(c,v.owner)).sorted(java.util.Comparator.comparing(Hir.ClassDecl::internalName)).toList();
        }
        String targets(Virtual v,boolean rta) {
            var result=new TreeSet<String>();
            for(var type:candidates(v,rta)) {var f=target(v,type);result.add(f==null?"?"+type.internalName():label(f));}
            return result.toString();
        }
        void run(Mir.Function root) {
            reach(root);
            if(index.classes.size()>MAX_DECLARATIONS){reasons.add("declaration-budget");return;}
            for(int i=0;i<MAX_ROUNDS;i++) {
                rounds=i+1;
                var todo=module.functions().stream().filter(f->reached.contains(f)&&!scanned.contains(f)).toList();
                for(var f:todo)scan(f);
                for(var v:virtual)for(var type:candidates(v,true)) {
                    var target=target(v,type);
                    if(target==null)reasons.add("unresolved-virtual-target");else reach(target);
                }
                if(reached.size()==scanned.size())return;
            }
            reasons.add("round-budget");
        }
    }
    private static Mir.Function root(Mir.Module module,Hir.Module hir) {
        if(hir.library())return null;
        var roots=module.functions().stream().filter(f->f.name.equals("main")&&f.ownerClass!=null&&f.ownerClass.equals(module.entryInternalName())&&f.isStatic&&f.hirSource!=null&&f.hirSource.symbol()==null).toList();
        return roots.size()==1?roots.getFirst():null;
    }
    private record Guard(Hir.ClassDecl receiver,Mir.Function target,List<Mir.Instr> body,List<Mir.Value> args,Mir.Value returned) {}
    private static Guard guard(Analysis a,Virtual v) {
        var types=a.candidates(v,true);if(types.size()!=1)return null;
        var type=types.getFirst();if(!type.isFinal()||!type.symbol().syntax.publicAccess||type.symbol().syntax.enclosingName!=null)return null;
        var target=a.target(v,type);var call=v.call;
        if(target==null||target==v.caller||target.isStatic||!ControlFlowRewrite.ordinary(target)||!target.exceptionEdges.isEmpty()
            ||target.blocks.size()!=1||!target.blocks.getFirst().phis.isEmpty()||!target.returnType.isPrimitive()||call.result()==null||!call.result().type().equals(target.returnType))return null;
        var args=ControlFlowRewrite.arguments(call,target,1,true);if(args==null)return null;
        var block=target.blocks.getFirst();if(!(block.terminator instanceof Mir.ReturnTerm ret)||ret.value()==null||!ret.value().type().equals(call.result().type()))return null;
        var body=block.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr)).toList();
        if(body.size()>32)return null;
        var available=new HashSet<Integer>();for(int i=1;i<target.parameters.size();i++)available.add(target.parameters.get(i).id());
        for(var ins:body){if(!ScalarInstructionCloner.scalarInstruction(ins)||IrVerifier.operandsOf(ins).stream().anyMatch(vv->!available.contains(vv.id())))return null;available.add(ins.result().id());}
        return available.contains(ret.value().id())?new Guard(type,target,body,args,ret.value()):null;
    }
    public static Mir.Module inlineGuards(Mir.Module module,Hir.Module hir) {
        var root=root(module,hir);if(root==null)return module;
        var a=new Analysis(module,hir);a.run(root);if(!a.reasons.isEmpty())return module;
        var plans=new IdentityHashMap<Mir.Function,IdentityHashMap<Mir.CallInstr,Guard>>();
        for(var v:a.virtual){var g=guard(a,v);if(g!=null)plans.computeIfAbsent(v.caller,k->new IdentityHashMap<>()).put(v.call,g);}
        if(plans.isEmpty())return module;
        var functions=new ArrayList<Mir.Function>();
        for(var fn:module.functions())functions.add(rewrite(fn,plans.get(fn)));
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(functions));
    }
    private static Mir.Function rewrite(Mir.Function fn,Map<Mir.CallInstr,Guard> plans) {
        if(plans==null||plans.isEmpty()||fn.isConstructor||!fn.exceptionEdges.isEmpty()||fn.blocks.size()>128||fn.entryBlockId!=0)return fn;
        var blocks=new ArrayList<Mir.Block>();for(var b:fn.blocks)blocks.add(ControlFlowRewrite.copy(b,id->id));
        int next=fn.nextValueId,budget=8,cost=128;boolean changed=false;
        for(int bi=0;bi<blocks.size()&&budget>0;bi++) {
            var b=blocks.get(bi);
            for(int i=0;i<b.instructions.size();i++) {
                if(!(b.instructions.get(i) instanceof Mir.CallInstr call))continue;
                var g=plans.get(call);if(g==null||g.body.size()+1>cost)continue;
                int yes=blocks.size(),no=yes+1,join=yes+2;
                var fast=new Mir.Block(yes,"rta.guard.fast");var slow=new Mir.Block(no,"rta.guard.fallback");var cont=new Mir.Block(join,"rta.guard.join");
                var cond=new Mir.Value(next++,IrType.BOOL,"$rta_guard");
                var vals=new HashMap<Integer,Mir.Value>();for(int p=1;p<g.target.parameters.size();p++)vals.put(g.target.parameters.get(p).id(),g.args.get(p-1));
                for(var ins:g.body){var result=new Mir.Value(next++,ins.result().type(),"$rta_inline");fast.instructions.add(ScalarInstructionCloner.remap(ins,result,vals,call.line()));vals.put(ins.result().id(),result);}
                var fallback=new Mir.Value(next++,call.result().type(),"$rta_fallback");
                slow.instructions.add(new Mir.CallInstr(call.line(),fallback,call.targetOwner(),call.targetName(),call.receiver(),call.arguments(),call.isVirtual(),call.irkutTarget(),call.invocationPlan(),call.javaMethod(),call.rawCall(),call.rawMethodCall()));
                fast.terminator=new Mir.JumpTerm(call.line(),join);slow.terminator=new Mir.JumpTerm(call.line(),join);
                var incoming=new LinkedHashMap<Integer,Mir.Value>();incoming.put(yes,vals.get(g.returned.id()));incoming.put(no,fallback);
                cont.phis.add(new Mir.Phi(call.result(),"$rta_result",incoming));
                cont.instructions.addAll(b.instructions.subList(i+1,b.instructions.size()));cont.terminator=b.terminator;
                var scope=new LinkedHashSet<>(b.debugScopeAtEntry);
                for(int j=0;j<i;j++)if(b.instructions.get(j) instanceof Mir.DebugScopeInstr ds){if(ds.enter())scope.add(ds.local());else scope.remove(ds.local());}
                fast.debugScopeAtEntry.addAll(scope);slow.debugScopeAtEntry.addAll(scope);cont.debugScopeAtEntry.addAll(scope);
                for(int successor:cont.terminator.successorIds().stream().distinct().toList()) {
                    var dst=blocks.get(successor);
                    for(int j=0;j<dst.phis.size();j++) {
                        var phi=dst.phis.get(j);var map=new LinkedHashMap<>(phi.incomingByBlock());var value=map.remove(b.id);if(value!=null)map.put(join,value);
                        dst.phis.set(j,new Mir.Phi(phi.result(),phi.variableName(),map));
                    }
                }
                b.instructions.subList(i,b.instructions.size()).clear();b.instructions.add(new Mir.InstanceOfInstr(call.line(),cond,call.receiver(),g.receiver.name(),g.receiver.internalName()));
                b.terminator=new Mir.BranchTerm(call.line(),cond,yes,no);
                blocks.add(fast);blocks.add(slow);blocks.add(cont);budget--;cost-=g.body.size()+1;changed=true;break;
            }
        }
        return changed?ControlFlowRewrite.rebuild(fn,fn.parameters,blocks,fn.entryBlockId,next):fn;
    }
    public static String dump(Mir.Module module,Hir.Module hir) {
        var out=new StringBuilder("=== Project RTA (entry-rooted reachability; diagnostic only) ===\n");
        if(hir.library())return out.append("  closure=false reasons=[library-open-world]\n").toString();
        var root=root(module,hir);
        if(root==null)return out.append("  closure=false reasons=[missing-entry]\n").toString();
        var a=new Analysis(module,hir);a.run(root);boolean closed=a.reasons.isEmpty();
        out.append("  closure=").append(closed).append(" reasons=").append(a.reasons).append('\n');
        out.append("  root ").append(a.label(root)).append('\n');
        out.append("  reachable ").append(a.reached.stream().map(a::label).sorted().toList()).append('\n');
        out.append("  reachable-allocations ").append(a.allocated.stream().map(Hir.ClassDecl::internalName).sorted().toList()).append('\n');
        for(var v:a.virtual)out.append("  rta-edge ").append(a.label(v.caller)).append(" bb").append(v.block.id).append(":L").append(v.call.line()).append(" -> ").append(v.owner.internalName()).append("::").append(v.call.targetName())
            .append(" cha=").append(a.targets(v,false)).append(" rta=").append(closed?a.targets(v,true):"unknown").append(" allocation-pruning=").append(closed).append(" null-path=preserved\n");
        out.append("  rounds=").append(a.rounds).append(" functions=").append(a.reached.size()).append(" types=").append(a.allocated.size()).append(" instructions=").append(a.sites).append('\n');
        out.append("  scope=entry invocation only; no external callbacks, agents or concurrent entry; public ABI unchanged\n");
        return out.toString();
    }
}
