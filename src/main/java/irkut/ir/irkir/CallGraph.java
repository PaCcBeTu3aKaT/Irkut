package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CallGraph {
    private CallGraph() {}
    public enum Dispatch { STATIC, SPECIAL, FINAL, EXACT_RECEIVER, PROJECT_MONOTARGET, OPEN_VIRTUAL, EXTERNAL, DYNAMIC, CONSTRUCTOR, NATIVE }
    public record Site(int block, int line, Dispatch dispatch, Mir.Function declaration, String target, boolean propagate) {}
    public record Node(Mir.Function function, String name, List<Site> sites, Mir.EffectMask bodyEffects) {}
    public record Result(List<Node> nodes, Map<Mir.Function,List<Integer>> noEscape, List<TypeHierarchy.Entry> hierarchy) {
        public String dump() {
            var out = new StringBuilder("=== CallGraph (compilation unit, modeled effects) ===\n");
            for (var node : nodes) {
                out.append("  node ").append(node.name).append(" effects=").append(node.bodyEffects).append('\n');
                for (var site : node.sites) out.append("    bb").append(site.block).append(":L").append(site.line)
                    .append(' ').append(site.dispatch).append(" -> ").append(site.target)
                    .append(" propagate=").append(site.propagate).append('\n');
            }
            out.append("=== Heap parameter escape (conservative, compilation unit) ===\n");
            for(var node:nodes) if(node.function.parameters.stream().anyMatch(v->v.type().isReference()))
                out.append("  ").append(node.name).append(" NoEscape=").append(noEscape.get(node.function)).append('\n');
            out.append("=== Type hierarchy (local inventory, open world) ===\n");
            for(var type:hierarchy)out.append("  ").append(type.type()).append(" closed=").append(type.closed())
                .append(" concrete=").append(type.concrete()).append(" allocated=").append(type.allocated()).append('\n');
            return out.toString();
        }
    }
    private static final Set<Mir.Effect> GUARANTEES = EnumSet.of(Mir.Effect.PURE, Mir.Effect.GPU_ELIGIBLE, Mir.Effect.LLVM_ELIGIBLE);
    static final class Index {
        final Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> primary = new IdentityHashMap<>();
        final Map<SemanticAnalyzer.FunctionSymbol,Mir.Function> defaults = new IdentityHashMap<>();
        final Map<String,Hir.ClassDecl> classes = new HashMap<>();
        final Map<String,Mir.Function> synthetic = new HashMap<>();
        final Map<String,Mir.Function> emptyConstructors = new HashMap<>();
        final Map<Mir.Function,String> names = new IdentityHashMap<>();
        final Map<Mir.Function,Map<Integer,Hir.ClassDecl>> exact = new IdentityHashMap<>();
        final boolean hierarchy;
        final ProjectReceiverTypes.Facts facts;
        Index(Mir.Module module, Hir.Module hir, boolean hierarchy, boolean project) {
            this.hierarchy=hierarchy;
            for(var cls:hir.classes())classes.put(cls.name(),cls);
            facts=project&&hierarchy?ProjectReceiverTypes.analyze(module,classes):null;
            for(var fn:module.functions()) {
                names.put(fn,name(fn));exact.put(fn,facts==null?ExactReceiverTypes.analyze(fn,classes,hierarchy):facts.exact().get(fn));
                var symbol = fn.hirSource == null ? null : fn.hirSource.symbol();
                if(symbol!=null) {
                    if(fn.name.equals(symbol.defaultName()))defaults.put(symbol,fn);
                    else if(fn.name.equals(symbol.syntax.name)||fn.isConstructor&&fn.name.equals("<init>"))primary.put(symbol,fn);
                } else if(fn.isStatic&&fn.name.startsWith("$irk$")&&(fn.ownerClass==null||fn.name.startsWith("$irk$tail$")&&classes.containsKey(fn.ownerClass))) {
                    String owner=fn.ownerClass==null?module.entryInternalName():classes.get(fn.ownerClass).internalName();
                    synthetic.put(owner+"::"+fn.name+descriptor(fn),fn);
                }
                if(fn.isConstructor && fn.name.equals("<init>") && fn.parameters.size()==1 && fn.ownerClass!=null) {
                    emptyConstructors.put(fn.ownerClass,fn);
                    var cls=classes.get(fn.ownerClass);
                    if(cls!=null)emptyConstructors.put(cls.internalName(),fn);
                }
            }
        }
        private String name(Mir.Function fn) {
            return (fn.ownerClass==null?"<module>":fn.ownerClass)+"::"+fn.name+descriptor(fn);
        }
        boolean simpleStaticOwner(Mir.Function fn) {
            if(fn.ownerClass==null)return true;
            var cls=classes.get(fn.ownerClass);
            return cls!=null && cls.superInternalName().equals("java/lang/Object") && cls.interfaceInternalNames().isEmpty()
                && !cls.isInterface() && cls.methods().stream().noneMatch(m->m.name().equals("<clinit>"));
        }
    }
    private static String descriptor(Mir.Function fn) {
        var out=new StringBuilder("(");
        for(int i=fn.isStatic?0:1;i<fn.parameters.size();i++)out.append(fn.parameters.get(i).type().descriptor());
        return out.append(')').append(fn.returnType.descriptor()).toString();
    }
    private static String descriptor(Mir.CallInstr call) {
        var out=new StringBuilder("(");
        for(var arg:call.arguments())out.append(arg.type().descriptor());
        return out.append(')').append(call.result()==null?"V":call.result().type().descriptor()).toString();
    }
    private static String targetLabel(Mir.Function target, String fallback, Index index) {
        return target==null?fallback:index.names.get(target);
    }
    private static boolean primitiveAbi(Mir.CallInstr call, Mir.Function target) {
        int offset=target.isStatic?0:1;
        if(target.parameters.size()!=call.arguments().size()+offset || target.isStatic!=(call.receiver()==null))return false;
        for(int p=offset;p<target.parameters.size();p++) {
            int formal=p-offset;
            int source=call.invocationPlan()==null?formal:call.invocationPlan().argumentForParameter(formal);
            if(source<0||source>=call.arguments().size())return false;
            var type=target.parameters.get(p).type();
            if(!type.isPrimitive()||!type.equals(call.arguments().get(source).type()))return false;
        }
        return (target.returnType.isPrimitive()||target.returnType.equals(IrType.VOID))
            && target.returnType.equals(call.result()==null?IrType.VOID:call.result().type());
    }
    private static Site callSite(Mir.Function fn, Mir.Block block, Mir.CallInstr call, Mir.Module module, Index index) {
        String fallback=String.valueOf(call.targetOwner())+"::"+call.targetName()+descriptor(call);
        if (MultiGenericClassStorage.factoryCall(call)) return new Site(block.id,call.line(),Dispatch.CONSTRUCTOR,null,
                call.targetOwner()+"::"+call.targetName()+"("+call.arguments().stream().map(a -> a.type().descriptor()).collect(java.util.stream.Collectors.joining())+")L"+call.targetOwner()+";",false);
        if (GenericClassStorage.factoryCall(call)) return new Site(block.id,call.line(),Dispatch.CONSTRUCTOR,null,
                call.targetOwner()+"::"+call.targetName()+"("+call.arguments().getFirst().type().descriptor()+")L"+call.targetOwner()+";",false);
        var symbol=call.irkutTarget();
        if(symbol!=null) {
            boolean omitted=call.invocationPlan()!=null&&call.invocationPlan().hasOmissions();
            var target=(omitted?index.defaults:index.primary).get(symbol);
            var cls=index.classes.get(symbol.ownerClass);
            boolean superCall=call.rawMethodCall()!=null&&call.rawMethodCall().object instanceof Ast.Name n&&n.name.equals("родитель");
            Dispatch dispatch;
            if(symbol.ownerClass==null||symbol.staticMember)dispatch=Dispatch.STATIC;
            else if(superCall||!symbol.publicAccess&&!symbol.protectedAccess&&!omitted)dispatch=Dispatch.SPECIAL;
            else if(symbol.syntax.finalMethod||cls!=null&&cls.isFinal())dispatch=Dispatch.FINAL;
            else if(call.receiver()!=null&&index.hierarchy) {
                var actual=index.exact.get(fn).get(call.receiver().id());
                var resolved=ExactVirtualTargets.resolve(call,actual,index.classes);
                if(resolved!=null) { target=index.primary.get(resolved); dispatch=Dispatch.EXACT_RECEIVER; }
                else {
                    var common=index.facts==null?null:ProjectReceiverTypes.commonTarget(call,index.facts.receivers().get(fn).get(call.receiver().id()),index.classes);
                    if(common!=null) {target=index.primary.get(common);dispatch=Dispatch.PROJECT_MONOTARGET;}
                    else dispatch=actual!=null&&actual==cls?Dispatch.EXACT_RECEIVER:Dispatch.OPEN_VIRTUAL;
                }
            }
            else if(call.receiver()!=null&&cls!=null&&index.exact.get(fn).get(call.receiver().id())==cls)dispatch=Dispatch.EXACT_RECEIVER;
            else dispatch=Dispatch.OPEN_VIRTUAL;
            boolean propagate=target!=null&&dispatch!=Dispatch.OPEN_VIRTUAL&&!omitted&&!target.isConstructor
                && primitiveAbi(call,target)&&(!target.isStatic||index.simpleStaticOwner(target));
            return new Site(block.id,call.line(),dispatch,target,targetLabel(target,fallback,index),propagate);
        }
        if(call.javaMethod()!=null)return new Site(block.id,call.line(),Dispatch.EXTERNAL,null,fallback,false);
        if(call.receiver()==null&&!call.isVirtual()&&call.targetName().startsWith("$irk$")) {
            var target=index.synthetic.get(call.targetOwner()+"::"+call.targetName()+descriptor(call));
            if(target!=null)return new Site(block.id,call.line(),Dispatch.STATIC,target,index.names.get(target),primitiveAbi(call,target));
        }
        return new Site(block.id,call.line(),call.receiver()!=null?Dispatch.DYNAMIC:Dispatch.EXTERNAL,null,fallback,false);
    }
    static Site site(Mir.Function fn, Mir.Block block, Mir.Instr ins, Mir.Module module, Index index) {
        if(ins instanceof Mir.CallInstr call)return callSite(fn,block,call,module,index);
        if(ins instanceof Mir.NewObjectInstr allocation) {
            var raw=allocation.rawNewObj();
            var target=raw==null||raw.target==null?null:((raw.invocation!=null&&raw.invocation.hasOmissions())?index.defaults:index.primary).get(raw.target);
            if(target==null&&raw!=null&&raw.target==null&&raw.javaConstructor==null&&allocation.arguments().isEmpty())
                target=index.emptyConstructors.get(irkut.semantic.GenericTypes.raw(allocation.className()));
            return new Site(block.id,ins.line(),Dispatch.CONSTRUCTOR,target,targetLabel(target,allocation.className()+"::<init>",index),false);
        }
        if(ins instanceof Mir.ConstructorInitInstr ci) {
            var target=(ci.plan()!=null&&ci.plan().hasOmissions()?index.defaults:index.primary).get(ci.target());
            if(target==null&&ci.target()==null&&ci.javaConstructor()==null&&ci.arguments().isEmpty())target=index.emptyConstructors.get(ci.owner());
            return new Site(block.id,ins.line(),Dispatch.CONSTRUCTOR,target,targetLabel(target,ci.owner()+"::<init>",index),false);
        }
        if(ins instanceof Mir.ForwardCtorInstr ci) {
            var target=(ci.useDefaults()?index.defaults:index.primary).get(ci.target());
            return new Site(block.id,ins.line(),Dispatch.CONSTRUCTOR,target,targetLabel(target,ci.owner()+"::<init>",index),false);
        }
        if(ins instanceof Mir.NativeCallInstr call)return new Site(block.id,ins.line(),Dispatch.NATIVE,null,call.spec().library()+"::"+call.spec().symbol(),false);
        return null;
    }
    private static void merge(EnumSet<Mir.Effect> result, Set<Mir.Effect> effects) {
        for(var guarantee:GUARANTEES)if(!effects.contains(guarantee))result.remove(guarantee);
        for(var effect:effects)if(!GUARANTEES.contains(effect))result.add(effect);
    }
    public static Result analyze(Mir.Module module, Hir.Module hir, String profile) { return analyze(module,hir,profile,false); }
    public static Result analyze(Mir.Module module, Hir.Module hir, String profile, boolean hierarchy) {
        return analyze(module,hir,profile,hierarchy,false);
    }
    public static Result analyze(Mir.Module module,Hir.Module hir,String profile,boolean hierarchy,boolean project) {
        var index=new Index(module,hir,hierarchy,project);
        var sites=new IdentityHashMap<Mir.Function,List<Site>>();
        var base=new IdentityHashMap<Mir.Function,EnumSet<Mir.Effect>>();
        var summaries=new IdentityHashMap<Mir.Function,EnumSet<Mir.Effect>>();
        var callers=new IdentityHashMap<Mir.Function,Set<Mir.Function>>();
        for(var fn:module.functions()) {
            var edges=new ArrayList<Site>();
            var local=EnumSet.copyOf(GUARANTEES);
            for(var block:fn.blocks) {
                if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(block.id))continue;
                for(var ins:block.instructions) {
                    var edge=site(fn,block,ins,module,index);
                    if(edge!=null)edges.add(edge);
                    if(edge!=null&&edge.propagate) {
                        callers.computeIfAbsent(edge.declaration,k->new LinkedHashSet<>()).add(fn);
                        merge(local,edge.dispatch==Dispatch.STATIC?EnumSet.of(Mir.Effect.PURE):EnumSet.of(Mir.Effect.MAY_THROW));
                    } else merge(local,ins.effects().asSet());
                }
                if(block.terminator instanceof Mir.ThrowTerm)merge(local,EnumSet.of(Mir.Effect.MAY_THROW));
            }
            if("jvm".equals(profile)){local.remove(Mir.Effect.GPU_ELIGIBLE);local.remove(Mir.Effect.LLVM_ELIGIBLE);}
            sites.put(fn,List.copyOf(edges));base.put(fn,local);summaries.put(fn,local.clone());
        }
        var work=new ArrayDeque<>(module.functions());
        var queued=java.util.Collections.newSetFromMap(new IdentityHashMap<Mir.Function,Boolean>());
        queued.addAll(module.functions());
        while(!work.isEmpty()) {
            var fn=work.removeFirst();queued.remove(fn);
            var effects=base.get(fn).clone();
            for(var edge:sites.get(fn))if(edge.propagate)merge(effects,summaries.get(edge.declaration));
            if(!effects.equals(summaries.get(fn))) {
                summaries.put(fn,effects);
                for(var caller:callers.getOrDefault(fn,Set.of()))if(queued.add(caller))work.addLast(caller);
            }
        }
        var nodes=new ArrayList<Node>();
        for(var fn:module.functions()) {
            var effects=new Mir.EffectMask(summaries.get(fn));
            fn.interproceduralEffects=effects;
            nodes.add(new Node(fn,index.names.get(fn),sites.get(fn),effects));
        }
        var escape=HeapEscapeAnalysis.analyze(module,(caller,call)-> {
            var edge=callSite(caller,caller.blocks.getFirst(),call,module,index);
            if(edge.declaration==null||edge.declaration.isConstructor||call.invocationPlan()!=null&&call.invocationPlan().hasOmissions())return null;
            return switch(edge.dispatch) {
                case STATIC,FINAL,EXACT_RECEIVER,PROJECT_MONOTARGET -> edge.declaration;
                default -> null;
            };
        },index.classes);
        return new Result(List.copyOf(nodes),escape,TypeHierarchy.analyze(hir,index.exact));
    }
}
