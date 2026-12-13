package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Единый оптимизирующий проход над MIR:
 * - SSA-свёртка констант и распространение копий;
 * - скалярная замена гарантированно ненулевых nullable-примитивов;
 * - двухслотовая скаляризация nullable-примитивов (значение + флаг присутствия);
 * - вычисление сводки эффектов с учётом профиля исполнения и флагов возможностей;
 * - удаление мёртвых чистых SSA-инструкций.
 */
public final class MirOptimizer {
    private MirOptimizer() {}

    public static Mir.Module optimize(Mir.Module module, List<Ast.Stmt> topLevelStatements) {
        return optimize(module, "auto", List.of());
    }

    public static Mir.Module optimize(Mir.Module module, String executionProfile, List<String> features) {
        String profile = executionProfile == null ? "auto" : executionProfile;
        Set<String> featureSet = features == null ? Set.of() : Set.copyOf(features);
        if(!featureSet.contains("no-mir-generic-specialization")) module=GenericSpecialization.run(module,featureSet.contains("mir-generic-composition"));
        if(!featureSet.contains("no-mir-primitive-lists")) PrimitiveListSpecialization.run(module);
        if(!featureSet.contains("no-mir-primitive-hashes")) PrimitiveHashSpecialization.run(module);
        inlineValueMethods(module);
        inlineValueFunctions(module);
        module=specializeValueParameters(module);
        if(!featureSet.contains("no-mir-scalar-nullable")) module=NullableValueScalarization.specialize(module);
        var optimized = new ArrayList<Mir.Function>();
        for (Mir.Function fn : module.functions()) {
            optimizeFunction(fn, profile, featureSet);
            if (!featureSet.contains("no-mir-array-scalarization") && !featureSet.contains("no-mir-post-dse-sra")) {
                var scalarized = PostDseArrayScalarization.run(fn, !featureSet.contains("no-mir-array-index-domains"), !featureSet.contains("no-mir-counted-loops"));
                if (scalarized != fn) {
                    fn = scalarized;
                    if (!featureSet.contains("no-mir-value-numbering")) {
                        ScalarValueNumbering.run(fn);
                        ScalarValueNumbering.eliminateDead(fn);
                    }
                    fn.summaryEffects = EffectSummary.summarize(fn,profile);
                }
            }
            if (!featureSet.contains("no-mir-cfg-cleanup")) {
                int rounds = featureSet.contains("no-mir-dead-control") ? 1 : 4;
                for (int pass=0; pass<rounds; pass++) {
                    var cleaned = ControlFlowCleanup.run(fn,!featureSet.contains("no-mir-dead-control"));
                    if (cleaned==fn) break;
                    if (!featureSet.contains("no-mir-value-numbering")) {
                        ScalarValueNumbering.run(cleaned);
                        ScalarValueNumbering.eliminateDead(cleaned);
                    }
                    fn=cleaned;
                }
                fn.summaryEffects = EffectSummary.summarize(fn,profile);
            }
            optimized.add(fn);
        }
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(optimized));
    }

    public static void optimizeFunction(Mir.Function fn) {
        optimizeFunction(fn, "auto", Set.of());
    }

    public static void optimizeFunction(Mir.Function fn, String executionProfile, Set<String> features) {
        int[] nextValId = new int[]{fn.nextValueId};

        if (!features.contains("no-mir-scalar-nullable")) {
            scalarizeNonNullPrimitives(fn);
            scalarizeNullablePairs(fn, nextValId);
            fn.nextValueId = nextValId[0];
        }

        scalarizeValueComponents(fn,Map.of());
        if (!features.contains("no-mir-scalar-nullable")) NullableValueScalarization.run(fn);
        Map<Integer, Object> constants = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            for (int i = 0; i < b.instructions.size(); i++) {
                Mir.Instr instr = b.instructions.get(i);
                if (instr instanceof Mir.ConstInstr ci && ci.literal() != null) {
                    constants.put(ci.result().id(), normalizeConstant(ci.literal(), ci.result().type()));
                } else if (instr instanceof Mir.CopyInstr cp && constants.containsKey(cp.source().id())) {
                    Object c = constants.get(cp.source().id());
                    constants.put(cp.result().id(), c);
                    b.instructions.set(i, new Mir.ConstInstr(cp.line(), cp.result(), c));
                } else if (instr instanceof Mir.UnaryInstr ui && constants.containsKey(ui.operand().id())) {
                    Object folded = evalNumericUnary(ui.operator(), constants.get(ui.operand().id()), ui.result().type());
                    if (folded != null) {
                        constants.put(ui.result().id(), folded);
                        b.instructions.set(i, new Mir.ConstInstr(ui.line(), ui.result(), folded));
                    }
                } else if (instr instanceof Mir.BinaryInstr bi
                        && constants.containsKey(bi.left().id())
                        && constants.containsKey(bi.right().id())) {
                    Object folded = evalBinary(bi.operator(), constants.get(bi.left().id()), constants.get(bi.right().id()), bi.result().type());
                    if (folded != null) {
                        folded = normalizeConstant(folded, bi.result().type());
                        constants.put(bi.result().id(), folded);
                        b.instructions.set(i, new Mir.ConstInstr(bi.line(), bi.result(), folded));
                    }
                }
            }
        }

        Set<Integer> used = new HashSet<>();
        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                for (Mir.Value v : phi.incomingByBlock().values()) {
                    if (v != null) used.add(v.id());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                for (Mir.Value op : IrVerifier.operandsOf(instr)) {
                    if (op != null) used.add(op.id());
                }
            }
            if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null) used.add(bt.condition().id());
            if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null) used.add(st.selector().id());
            if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null) used.add(rt.value().id());
            if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null) used.add(tt.exception().id());
        }
        for (Mir.Block b : fn.blocks) {
            b.instructions.removeIf(instr ->
                instr.result() != null
                    && !used.contains(instr.result().id())
                    && instr.removableWhenUnused()
            );
        }
        if (!features.contains("no-mir-value-numbering")) ScalarValueNumbering.run(fn);
        if (!features.contains("no-mir-strength-reduction")) IntegerStrengthReduction.run(fn);
        if (!features.contains("no-mir-licm")) LoopInvariantMotion.run(fn);
        if (!features.contains("no-mir-strength-reduction")) AffineInduction.run(fn);
        if (!features.contains("no-mir-integer-ranges")) IntegerRanges.run(fn,!features.contains("no-mir-bce"),!features.contains("no-mir-cfg-cleanup"),!features.contains("no-mir-counted-loops"));
        ReferenceCheckReuse.run(fn,!features.contains("no-mir-check-reuse"),!features.contains("no-mir-local-memory"));
        if (!features.contains("no-mir-array-aliases")) LocalArrayAliases.run(fn);
        if (!features.contains("no-mir-array-scalarization")) LocalArrayScalarization.run(fn);
        if (!features.contains("no-mir-array-memory-flow")) LocalArrayMemoryFlow.run(fn,!features.contains("no-mir-memory-joins"));
        if (!features.contains("no-mir-local-memory")) LocalArrayForwarding.run(fn);
        if (!features.contains("no-mir-licm") && !features.contains("no-mir-memory-licm")) LocalArrayReadMotion.run(fn,!features.contains("no-mir-array-index-domains"),!features.contains("no-mir-counted-loops"));
        if (!features.contains("no-mir-array-dse")) LocalArrayDeadStores.run(fn,!features.contains("no-mir-array-index-domains"),!features.contains("no-mir-counted-loops"));
        if (!features.contains("no-mir-slice-kind-reuse")) SliceKindReuse.run(fn);
        if (!features.contains("no-mir-value-numbering")) {
            ScalarValueNumbering.run(fn);
            ScalarValueNumbering.eliminateDead(fn);
        }
        fn.summaryEffects = EffectSummary.summarize(fn, executionProfile);
    }

    private record ScalarValue(String owner, IrType primitive) {}

    private static boolean valueAllocation(Mir.NewObjectInstr allocation) {
        var syntax=allocation.rawNewObj();
        return syntax!=null && syntax.target!=null && syntax.target.syntax.valueConstructor
            && allocation.arguments().size()==1 && allocation.arguments().getFirst().type().isPrimitive();
    }

    private record ValueMethod(Mir.Function function, List<Mir.Instr> body, Mir.Value returned) {}

    private static void inlineValueMethods(Mir.Module module) {
        Set<String> owners=new HashSet<>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.hirSource.symbol().syntax.valueConstructor)
            owners.add(fn.ownerClass);
        for(int pass=0;pass<4;pass++) {
            Map<SemanticAnalyzer.FunctionSymbol,ValueMethod> methods=new java.util.IdentityHashMap<>();
            for(var fn:module.functions()) {
                if(fn.isStatic||!owners.contains(fn.ownerClass)||fn.hirSource==null||fn.hirSource.symbol()==null
                    ||fn.hirSource.symbol().hasDefaults()||!fn.hirSource.symbol().syntax.typeParameters.isEmpty()
                    ||!fn.returnType.isPrimitive()||fn.parameters.isEmpty()||fn.blocks.size()!=1||!fn.exceptionEdges.isEmpty())continue;
                if(fn.parameters.stream().skip(1).anyMatch(v->!v.type().isPrimitive()))continue;
                var b=fn.blocks.getFirst();
                if(!b.phis.isEmpty()||!(b.terminator instanceof Mir.ReturnTerm ret)||ret.value()==null)continue;
                var body=b.instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr)&&!(i instanceof Mir.DebugScopeInstr)).toList();
                if(body.isEmpty()||body.size()>12)continue;
                var receiver=fn.parameters.getFirst();
                if(!(body.getFirst() instanceof Mir.FieldLoadInstr first)||first.fieldSymbol()==null||!first.fieldSymbol().syntax.valueComponent||first.receiver()==null||first.receiver().id()!=receiver.id())continue;
                boolean valid=true;
                for(var ins:body) {
                    if(ins.result()==null||!ins.result().type().isPrimitive()){valid=false;break;}
                    if(ins instanceof Mir.FieldLoadInstr load) {
                        if(load.fieldSymbol()==null||!load.fieldSymbol().syntax.valueComponent||load.receiver()==null||load.receiver().id()!=receiver.id()){valid=false;break;}
                    }else if(!(ins instanceof Mir.ConstInstr||ins instanceof Mir.CopyInstr||ins instanceof Mir.BinaryInstr||ins instanceof Mir.UnaryInstr||ins instanceof Mir.ConvertInstr)
                        ||IrVerifier.operandsOf(ins).stream().anyMatch(v->!v.type().isPrimitive())){valid=false;break;}
                }
                if(valid)methods.put(fn.hirSource.symbol(),new ValueMethod(fn,body,ret.value()));
            }
            boolean changed=false;
            for(var fn:module.functions())for(var block:fn.blocks)for(int i=0;i<block.instructions.size();i++) {
                if(!(block.instructions.get(i) instanceof Mir.CallInstr call)||call.receiver()==null||call.result()==null||call.irkutTarget()==null)continue;
                var method=methods.get(call.irkutTarget());
                if(method==null||method.function()==fn||!call.result().type().equals(method.returned().type())||call.arguments().size()+1!=method.function().parameters.size()
                    ||(call.invocationPlan()!=null&&call.invocationPlan().hasOmissions()))continue;
                Map<Integer,Mir.Value> values=new HashMap<>();
                var params=method.function().parameters;
                if(!call.receiver().type().equals(params.getFirst().type()))continue;
                values.put(params.getFirst().id(),call.receiver());
                boolean valid=true;
                for(int p=1;p<params.size();p++) {
                    int a=call.invocationPlan()==null?p-1:call.invocationPlan().argumentForParameter(p-1);
                    if(a<0||a>=call.arguments().size()||!params.get(p).type().equals(call.arguments().get(a).type())){valid=false;break;}
                    values.put(params.get(p).id(),call.arguments().get(a));
                }
                if(!valid)continue;
                List<Mir.Instr> replacement=new ArrayList<>();
                for(var ins:method.body()) {
                    var out=new Mir.Value(fn.nextValueId++,ins.result().type(),"$value_method");
                    Mir.Instr cloned=switch(ins) {
                        case Mir.FieldLoadInstr x -> new Mir.FieldLoadInstr(call.line(),out,values.get(x.receiver().id()),x.owner(),x.fieldName(),false,x.fieldSymbol(),null);
                        case Mir.ConstInstr x -> new Mir.ConstInstr(call.line(),out,x.literal());
                        case Mir.CopyInstr x -> new Mir.CopyInstr(call.line(),out,values.get(x.source().id()));
                        case Mir.BinaryInstr x -> new Mir.BinaryInstr(call.line(),out,x.operator(),values.get(x.left().id()),values.get(x.right().id()));
                        case Mir.UnaryInstr x -> new Mir.UnaryInstr(call.line(),out,x.operator(),values.get(x.operand().id()));
                        case Mir.ConvertInstr x -> new Mir.ConvertInstr(call.line(),out,values.get(x.source().id()),x.targetType(),x.numericCast());
                        default -> throw new IllegalStateException();
                    };
                    replacement.add(cloned);values.put(ins.result().id(),out);
                }
                replacement.add(new Mir.CopyInstr(call.line(),call.result(),values.get(method.returned().id())));
                block.instructions.remove(i);block.instructions.addAll(i,replacement);i+=replacement.size()-1;changed=true;
            }
            if(!changed)break;
        }
    }

    private static void inlineValueFunctions(Mir.Module module) {
        Map<SemanticAnalyzer.FunctionSymbol,Mir.Instr> simple=new java.util.IdentityHashMap<>();
        for(var fn:module.functions()) {
            if(fn.ownerClass!=null || !fn.isStatic || fn.hirSource==null || fn.hirSource.symbol()==null
                || fn.parameters.size()!=1 || fn.blocks.size()!=1 || !fn.exceptionEdges.isEmpty()) continue;
            var block=fn.blocks.getFirst();
            if(!block.phis.isEmpty() || !(block.terminator instanceof Mir.ReturnTerm ret) || ret.value()==null) continue;
            var body=block.instructions.stream().filter(ins->!(ins instanceof Mir.DebugBindInstr) && !(ins instanceof Mir.DebugScopeInstr)).toList();
            if(body.size()!=1 || body.getFirst().result()==null || body.getFirst().result().id()!=ret.value().id()) continue;
            var ins=body.getFirst();
            if(ins instanceof Mir.FieldLoadInstr load && load.fieldSymbol()!=null && load.fieldSymbol().syntax.valueComponent
                    && load.receiver()!=null && load.receiver().id()==fn.parameters.getFirst().id()) simple.put(fn.hirSource.symbol(),ins);
            else if(ins instanceof Mir.NewObjectInstr allocation && valueAllocation(allocation)
                    && allocation.arguments().getFirst().id()==fn.parameters.getFirst().id()) simple.put(fn.hirSource.symbol(),ins);
        }
        for(var fn:module.functions()) for(var block:fn.blocks) for(int i=0;i<block.instructions.size();i++) {
            if(!(block.instructions.get(i) instanceof Mir.CallInstr call) || call.irkutTarget()==null || call.receiver()!=null
                || call.result()==null || call.arguments().size()!=1 || (call.invocationPlan()!=null && call.invocationPlan().hasOmissions())) continue;
            var ins=simple.get(call.irkutTarget());
            if(ins==null || !call.result().type().equals(ins.result().type())) continue;
            var arg=call.arguments().getFirst();
            if(ins instanceof Mir.FieldLoadInstr load && arg.type().isReference())
                block.instructions.set(i,new Mir.FieldLoadInstr(call.line(),call.result(),arg,load.owner(),load.fieldName(),false,load.fieldSymbol(),null));
            else if(ins instanceof Mir.NewObjectInstr allocation && arg.type().equals(allocation.arguments().getFirst().type()))
                block.instructions.set(i,new Mir.NewObjectInstr(call.line(),call.result(),allocation.className(),List.of(arg),allocation.rawNewObj()));
        }
    }

    private record ScalarVariant(Mir.Function function,Map<Integer,SemanticAnalyzer.FieldSymbol> components,SemanticAnalyzer.FieldSymbol resultComponent) {}

    private static Mir.Module specializeValueParameters(Mir.Module module) {
        Map<String,SemanticAnalyzer.FieldSymbol> fields=new HashMap<>();
        for(var fn:module.functions()) {
            if(fn.hirSource==null || fn.hirSource.symbol()==null || !fn.hirSource.symbol().syntax.valueConstructor) continue;
            for(var block:fn.blocks) for(var instr:block.instructions)
                if(instr instanceof Mir.FieldStoreInstr store && store.fieldSymbol()!=null && store.fieldSymbol().syntax.valueComponent)
                    fields.put(store.fieldSymbol().ownerClass,store.fieldSymbol());
        }
        if(fields.isEmpty()) return module;
        Map<SemanticAnalyzer.FunctionSymbol,ScalarVariant> variants=new java.util.IdentityHashMap<>();
        List<Mir.Function> all=new ArrayList<>(module.functions());
        int index=0;
        for(var fn:module.functions()) {
            if(!fn.isStatic || fn.ownerClass!=null || fn.hirSource==null || fn.hirSource.symbol()==null
                || fn.hirSource.symbol().hasDefaults() || !fn.hirSource.symbol().syntax.typeParameters.isEmpty()
                ) continue;
            var returnField=fn.returnType.isReference()&&!fn.returnType.nullable()?fields.get(fn.returnType.className()):null;
            if(returnField==null&&!fn.returnType.isPrimitive()&&!fn.returnType.equals(IrType.VOID))continue;
            Map<Integer,ScalarValue> seeds=new LinkedHashMap<>();
            Map<Integer,SemanticAnalyzer.FieldSymbol> components=new LinkedHashMap<>();
            for(int i=0;i<fn.parameters.size();i++) {
                var param=fn.parameters.get(i);
                if(param.type().isPrimitive()) continue;
                var field=fields.get(param.type().className());
                if(field==null || param.type().nullable()) continue;
                var scalar=IrType.fromSemantic(field.type,field.className);
                seeds.put(param.id(),new ScalarValue(field.ownerClass,scalar));
                components.put(i,field);
            }
            if(seeds.isEmpty()&&returnField==null) continue;
            List<Mir.Block> blocks=new ArrayList<>();
            for(var block:fn.blocks) {
                var copy=new Mir.Block(block.id,block.label);
                copy.phis.addAll(block.phis);copy.instructions.addAll(block.instructions);
                copy.debugScopeAtEntry.addAll(block.debugScopeAtEntry);copy.terminator=block.terminator;
                if(returnField!=null && fn.dominatorTree!=null && !fn.dominatorTree.isReachable(block.id) && block.terminator instanceof Mir.ReturnTerm)
                    copy.terminator=new Mir.UnreachableTerm(block.terminator.line());
                copy.predecessors.addAll(block.predecessors);copy.exceptionalSuccessors.addAll(block.exceptionalSuccessors);
                blocks.add(copy);
            }
            String name="$irk$scalar$"+index++;
            var candidate=new Mir.Function(name,null,true,false,fn.parameters,fn.returnType,blocks,fn.entryBlockId,fn.nextValueId,fn.exceptionEdges,null);
            candidate.dominatorTree=fn.dominatorTree;candidate.loopTree=fn.loopTree;
            var resultPrimitive=returnField==null?null:IrType.fromSemantic(returnField.type,returnField.className);
            var accepted=scalarizeValueComponents(candidate,seeds,returnField==null?null:new ScalarValue(returnField.ownerClass,resultPrimitive));
            if(returnField!=null && (blocks.stream().noneMatch(b->b.terminator instanceof Mir.ReturnTerm) || blocks.stream().anyMatch(b->b.terminator instanceof Mir.ReturnTerm ret&&(ret.value()==null||!ret.value().type().equals(resultPrimitive)))))continue;
            if(!accepted.containsAll(seeds.keySet())) continue;
            List<Mir.Value> parameters=fn.parameters.stream().map(p->seeds.containsKey(p.id())
                ? new Mir.Value(p.id(),seeds.get(p.id()).primitive(),p.debugName()) : p).toList();
            var specialized=new Mir.Function(name,null,true,false,parameters,returnField==null?fn.returnType:resultPrimitive,blocks,fn.entryBlockId,fn.nextValueId,fn.exceptionEdges,null);
            specialized.dominatorTree=fn.dominatorTree;specialized.loopTree=fn.loopTree;
            if(!IrVerifier.verifyFunction(specialized).isEmpty()) continue;
            variants.put(fn.hirSource.symbol(),new ScalarVariant(specialized,components,returnField));
            all.add(specialized);
        }
        if(variants.isEmpty()) return module;
        boolean rewritten;
        do {
        rewritten=false;
        for(var fn:all) for(var block:fn.blocks) for(int i=0;i<block.instructions.size();i++) {
            if(!(block.instructions.get(i) instanceof Mir.CallInstr call) || call.irkutTarget()==null || call.receiver()!=null) continue;
            var variant=variants.get(call.irkutTarget());
            if(variant==null || call.arguments().size()!=variant.function().parameters.size()
                || (call.invocationPlan()!=null && call.invocationPlan().hasOmissions())) continue;
            Set<Integer> projections=variant.resultComponent()==null?Set.of():call.result()==null?null:projectionAliases(fn,call.result(),variant.resultComponent());
            if(projections==null)continue;
            List<Mir.Value> args=new ArrayList<>();
            List<Mir.Instr> extracts=new ArrayList<>();
            boolean valid=true;
            for(int p=0;p<variant.function().parameters.size();p++) {
                int source=call.invocationPlan()==null?p:call.invocationPlan().argumentForParameter(p);
                if(source<0 || source>=call.arguments().size()) {valid=false;break;}
                var arg=call.arguments().get(source);
                var type=variant.function().parameters.get(p).type();
                var field=variant.components().get(p);
                if(field!=null && arg.type().isReference()) {
                    var value=new Mir.Value(fn.nextValueId++,type,"$scalar_arg");
                    extracts.add(new Mir.FieldLoadInstr(call.line(),value,arg,field.ownerClass,field.name,false,field,null));
                    args.add(value);
                } else if(field==null && type.equals(arg.type())) args.add(arg);
                else {valid=false;break;}
            }
            if(!valid) continue;
            block.instructions.addAll(i,extracts);i+=extracts.size();
            Mir.Value result=call.result();
            if(variant.resultComponent()!=null){
                result=new Mir.Value(call.result().id(),variant.function().returnType,call.result().debugName());
                replaceProjections(fn,projections,result);
            }
            block.instructions.set(i,new Mir.CallInstr(call.line(),result,module.entryInternalName(),variant.function().name,null,args,false,null,null,null,null));
            rewritten=true;
        }
        } while(rewritten);
        for(var fn:all) scalarizeFactoryJoins(fn,module.entryInternalName(),variants);
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),List.copyOf(all));
    }

    private record FactoryJoin(Mir.CallInstr call,ScalarVariant variant,List<Mir.Value> arguments) {}

    private static void scalarizeFactoryJoins(Mir.Function fn,String owner,Map<SemanticAnalyzer.FunctionSymbol,ScalarVariant> variants) {
        Map<Integer,ScalarValue> seeds=new LinkedHashMap<>();
        Map<Integer,FactoryJoin> calls=new LinkedHashMap<>();
        for(var block:fn.blocks)for(var ins:block.instructions){
            if(!(ins instanceof Mir.CallInstr call)||call.result()==null||call.receiver()!=null||call.irkutTarget()==null)continue;
            var variant=variants.get(call.irkutTarget());
            if(variant==null||variant.resultComponent()==null||!variant.components().isEmpty()||call.arguments().size()!=variant.function().parameters.size()
                ||(call.invocationPlan()!=null&&call.invocationPlan().hasOmissions()))continue;
            var args=new ArrayList<Mir.Value>();
            boolean valid=true;
            for(int p=0;p<variant.function().parameters.size();p++){
                int index=call.invocationPlan()==null?p:call.invocationPlan().argumentForParameter(p);
                if(index<0||index>=call.arguments().size()||!call.arguments().get(index).type().equals(variant.function().parameters.get(p).type())){valid=false;break;}
                args.add(call.arguments().get(index));
            }
            if(!valid)continue;
            seeds.put(call.result().id(),new ScalarValue(variant.resultComponent().ownerClass,variant.function().returnType));
            calls.put(call.result().id(),new FactoryJoin(call,variant,List.copyOf(args)));
        }
        if(seeds.isEmpty())return;
        var accepted=scalarizeValueComponents(fn,seeds);
        for(var block:fn.blocks)for(int i=0;i<block.instructions.size();i++){
            var ins=block.instructions.get(i);
            if(ins.result()==null||!accepted.contains(ins.result().id()))continue;
            var join=calls.get(ins.result().id());
            if(join==null||ins!=join.call())continue;
            var result=new Mir.Value(ins.result().id(),join.variant().function().returnType,ins.result().debugName());
            block.instructions.set(i,new Mir.CallInstr(ins.line(),result,owner,join.variant().function().name,null,join.arguments(),false,null,null,null,null));
        }
    }

    private static boolean projectionAlias(Mir.Instr ins,Set<Integer> aliases){
        if(ins instanceof Mir.CopyInstr cp)return aliases.contains(cp.source().id())&&cp.result().type().equals(cp.source().type());
        if(ins instanceof Mir.ConvertInstr cv)return aliases.contains(cv.source().id())&&!cv.numericCast()&&cv.source().type().isReference()&& !cv.result().type().nullable()
            && (cv.result().type().equals(cv.source().type())||cv.result().type().equals(IrType.OBJECT));
        return false;
    }
    private static Set<Integer> projectionAliases(Mir.Function fn,Mir.Value value,SemanticAnalyzer.FieldSymbol field){
        var aliases=new HashSet<Integer>();aliases.add(value.id());
        boolean changed;do{
            changed=false;
            for(var block:fn.blocks)for(var ins:block.instructions)if(projectionAlias(ins,aliases))changed|=aliases.add(ins.result().id());
        }while(changed);
        for(var block:fn.blocks){
            for(var phi:block.phis)if(phi.incomingByBlock().values().stream().anyMatch(v->v!=null&&aliases.contains(v.id())))return null;
            if(block.terminator instanceof Mir.ReturnTerm r&&r.value()!=null&&aliases.contains(r.value().id()))return null;
            if(block.terminator instanceof Mir.ThrowTerm r&&aliases.contains(r.exception().id()))return null;
            if(block.terminator instanceof Mir.BranchTerm r&&aliases.contains(r.condition().id()))return null;
            if(block.terminator instanceof Mir.SwitchTerm r&&aliases.contains(r.selector().id()))return null;
            for(var ins:block.instructions){
                if(IrVerifier.operandsOf(ins).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                if(ins instanceof Mir.DebugBindInstr||projectionAlias(ins,aliases))continue;
                if(ins instanceof Mir.FieldLoadInstr f&&f.receiver()!=null&&aliases.contains(f.receiver().id())&&f.fieldSymbol()==field)continue;
                return null;
            }
        }
        return aliases;
    }
    private static void replaceProjections(Mir.Function fn,Set<Integer> aliases,Mir.Value scalar){
        for(var block:fn.blocks)for(int i=0;i<block.instructions.size();i++){
            var ins=block.instructions.get(i);
            if(projectionAlias(ins,aliases)){
                var old=ins.result();var source=IrVerifier.operandsOf(ins).getFirst();
                block.instructions.set(i,new Mir.CopyInstr(ins.line(),new Mir.Value(old.id(),scalar.type(),old.debugName()),new Mir.Value(source.id(),scalar.type(),source.debugName())));
            }else if(ins instanceof Mir.FieldLoadInstr f&&f.receiver()!=null&&aliases.contains(f.receiver().id()))
                block.instructions.set(i,new Mir.CopyInstr(f.line(),f.result(),new Mir.Value(f.receiver().id(),scalar.type(),f.receiver().debugName())));
            else if(ins instanceof Mir.DebugBindInstr d&&d.value()!=null&&aliases.contains(d.value().id()))
                block.instructions.set(i,new Mir.DebugBindInstr(d.line(),d.local(),null));
        }
    }
    private static boolean valueEquality(Mir.BinaryInstr eq) {
        return eq.result().type().equals(IrType.BOOL) && (eq.operator().equals("==") || eq.operator().equals("!="));
    }

    private static boolean scalarAlias(Mir.Instr ins) {
        if(ins instanceof Mir.CopyInstr cp) return cp.result().type().isReference();
        if(ins instanceof Mir.ConvertInstr cv) return !cv.numericCast() && cv.source().type().isReference()
            && cv.result().type().isReference()
            && (cv.source().type().descriptor().equals(cv.result().type().descriptor()) || cv.result().type().equals(IrType.OBJECT));
        if(ins instanceof Mir.CheckNotNullInstr check) return check.source().type().isReference()
            && check.result().type().isReference() && check.source().type().descriptor().equals(check.result().type().descriptor());
        return false;
    }

    private static Set<Integer> scalarizeValueComponents(Mir.Function fn,Map<Integer,ScalarValue> seeds) {
        return scalarizeValueComponents(fn,seeds,null);
    }
    private static Set<Integer> scalarizeValueComponents(Mir.Function fn,Map<Integer,ScalarValue> seeds,ScalarValue returned) {
        Map<Integer,ScalarValue> candidates=new LinkedHashMap<>(seeds);
        Set<Integer> nullIds=collectNullConstants(fn);
        Map<Integer,List<Mir.Value>> dependencies=new LinkedHashMap<>();
        for(var block:fn.blocks) {
            for(var phi:block.phis) if(phi.result().type().isReference())
                dependencies.put(phi.result().id(),new ArrayList<>(phi.incomingByBlock().values()));
            for(var ins:block.instructions) {
                if(ins instanceof Mir.NewObjectInstr allocation && valueAllocation(allocation)) {
                    var target=allocation.rawNewObj().target;
                    candidates.put(allocation.result().id(),new ScalarValue(target.ownerClass,allocation.arguments().getFirst().type()));
                } else if(scalarAlias(ins)) dependencies.put(ins.result().id(),IrVerifier.operandsOf(ins));
            }
        }
        boolean changed;
        do {
            changed=false;
            for(var entry:dependencies.entrySet()) {
                if(candidates.containsKey(entry.getKey())) continue;
                ScalarValue found=null;
                boolean conflict=false;
                for(var operand:entry.getValue()) {
                    if(operand==null) continue;
                    var scalar=candidates.get(operand.id());
                    if(scalar==null) continue;
                    if(found!=null && !found.equals(scalar)) {conflict=true;break;}
                    found=scalar;
                }
                if(found!=null && !conflict) {candidates.put(entry.getKey(),found);changed=true;}
            }
        } while(changed);
        do {
            Set<Integer> reject=new HashSet<>();
            for(var entry:dependencies.entrySet()) {
                ScalarValue scalar=candidates.get(entry.getKey());
                for(var operand:entry.getValue()) {
                    if(operand==null || !java.util.Objects.equals(scalar,candidates.get(operand.id()))) {
                        if(scalar!=null) reject.add(entry.getKey());
                        if(operand!=null && candidates.containsKey(operand.id())) reject.add(operand.id());
                    }
                }
            }
            for(var block:fn.blocks) {
                for(var ins:block.instructions) {
                    for(var operand:IrVerifier.operandsOf(ins)) {
                        if(operand==null) continue;
                        var scalar=candidates.get(operand.id());
                        if(scalar==null) continue;
                        if(ins instanceof Mir.DebugBindInstr) continue;
                        if(ins instanceof Mir.BinaryInstr eq && isNullComparisonWith(eq,operand.id(),nullIds)) continue;
                        if(ins instanceof Mir.BinaryInstr eq && valueEquality(eq)
                            && scalar.equals(candidates.get(eq.left().id())) && scalar.equals(candidates.get(eq.right().id()))) continue;
                        if(scalarAlias(ins) && scalar.equals(candidates.get(ins.result().id()))) continue;
                        if(ins instanceof Mir.FieldLoadInstr load && load.receiver()!=null && load.receiver().id()==operand.id()
                            && load.fieldSymbol()!=null && load.fieldSymbol().syntax.valueComponent
                            && scalar.owner().equals(load.fieldSymbol().ownerClass) && scalar.primitive().equals(load.result().type())) continue;
                        reject.add(operand.id());
                    }
                }
                Mir.Value term=null;
                if(block.terminator instanceof Mir.ReturnTerm r) term=r.value();
                else if(block.terminator instanceof Mir.ThrowTerm r) term=r.exception();
                else if(block.terminator instanceof Mir.BranchTerm r) term=r.condition();
                else if(block.terminator instanceof Mir.SwitchTerm r) term=r.selector();
                if(term!=null && candidates.containsKey(term.id()) && !(block.terminator instanceof Mir.ReturnTerm && returned!=null && returned.equals(candidates.get(term.id())))) reject.add(term.id());
            }
            changed=false;
            for(int id:reject) if(candidates.remove(id)!=null) changed=true;
        } while(changed);
        if(candidates.isEmpty()) return Set.of();
        if(returned!=null)for(var block:fn.blocks)if(block.terminator instanceof Mir.ReturnTerm ret && (ret.value()==null||!returned.equals(candidates.get(ret.value().id()))))return Set.of();
        java.util.function.Function<Mir.Value,Mir.Value> scalar=v-> {
            var c=candidates.get(v.id());
            return c==null?v:new Mir.Value(v.id(),c.primitive(),v.debugName());
        };
        for(var block:fn.blocks) {
            for(int i=0;i<block.phis.size();i++) {
                var phi=block.phis.get(i);
                if(!candidates.containsKey(phi.result().id())) continue;
                Map<Integer,Mir.Value> incoming=new LinkedHashMap<>();
                phi.incomingByBlock().forEach((pred,v)->incoming.put(pred,scalar.apply(v)));
                block.phis.set(i,new Mir.Phi(scalar.apply(phi.result()),phi.variableName(),incoming));
            }
            for(int i=0;i<block.instructions.size();i++) {
                var ins=block.instructions.get(i);
                if(ins instanceof Mir.NewObjectInstr allocation && candidates.containsKey(allocation.result().id()))
                    block.instructions.set(i,new Mir.CopyInstr(ins.line(),scalar.apply(ins.result()),allocation.arguments().getFirst()));
                else if(scalarAlias(ins) && candidates.containsKey(ins.result().id()))
                    block.instructions.set(i,new Mir.CopyInstr(ins.line(),scalar.apply(ins.result()),scalar.apply(IrVerifier.operandsOf(ins).getFirst())));
                else if(ins instanceof Mir.BinaryInstr eq && ((candidates.containsKey(eq.left().id())&&nullIds.contains(eq.right().id()))||(candidates.containsKey(eq.right().id())&&nullIds.contains(eq.left().id())))
                    && (eq.operator().equals("==")||eq.operator().equals("!=")||eq.operator().equals("===")||eq.operator().equals("!==")))
                    block.instructions.set(i,new Mir.ConstInstr(eq.line(),eq.result(),eq.operator().equals("!=")||eq.operator().equals("!==")));
                else if(ins instanceof Mir.BinaryInstr eq && valueEquality(eq)
                    && candidates.containsKey(eq.left().id()) && candidates.get(eq.left().id()).equals(candidates.get(eq.right().id()))) {
                    var left=scalar.apply(eq.left());var right=scalar.apply(eq.right());
                    String op=left.type().isFloatingPoint()?(eq.operator().equals("==")?"value-fp-eq":"value-fp-ne"):eq.operator();
                    block.instructions.set(i,new Mir.BinaryInstr(eq.line(),eq.result(),op,left,right));
                }
                else if(ins instanceof Mir.FieldLoadInstr load && load.receiver()!=null && candidates.containsKey(load.receiver().id()))
                    block.instructions.set(i,new Mir.CopyInstr(ins.line(),load.result(),scalar.apply(load.receiver())));
                else if(ins instanceof Mir.DebugBindInstr db && db.value()!=null && candidates.containsKey(db.value().id()))
                    block.instructions.set(i,new Mir.DebugBindInstr(db.line(),db.local(),null));
            }
        }
        if(returned!=null)for(var block:fn.blocks)if(block.terminator instanceof Mir.ReturnTerm ret)
            block.terminator=new Mir.ReturnTerm(ret.line(),scalar.apply(ret.value()));
        return Set.copyOf(candidates.keySet());
    }

    private static boolean isBoxedNullablePrimitive(IrType t) {
        if (t == null || !t.nullable() || t.semanticType() == null) return false;
        SemanticAnalyzer.Type st = t.semanticType();
        return st == SemanticAnalyzer.Type.NBYTE
            || st == SemanticAnalyzer.Type.NSHORT
            || st == SemanticAnalyzer.Type.NCHAR
            || st == SemanticAnalyzer.Type.NINT
            || st == SemanticAnalyzer.Type.NLONG
            || st == SemanticAnalyzer.Type.NFLOAT
            || st == SemanticAnalyzer.Type.NDOUBLE
            || st == SemanticAnalyzer.Type.NBOOL;
    }

    private static IrType unboxedPrimitiveType(IrType boxed) {
        SemanticAnalyzer.Type st = boxed.semanticType();
        if (st == null) return null;
        return switch (st) {
            case NBYTE -> IrType.BYTE;
            case NSHORT -> IrType.SHORT;
            case NCHAR -> IrType.CHAR;
            case NINT -> IrType.INT;
            case NLONG -> IrType.LONG;
            case NFLOAT -> IrType.FLOAT;
            case NDOUBLE -> IrType.DOUBLE;
            case NBOOL -> IrType.BOOL;
            default -> null;
        };
    }

    private static Object defaultZeroFor(IrType prim) {
        return switch (prim.kind()) {
            case BOOL -> Boolean.FALSE;
            case BYTE, SHORT, CHAR, INT -> 0;
            case LONG -> 0L;
            case FLOAT -> 0.0f;
            case DOUBLE -> 0.0d;
            default -> 0;
        };
    }

    private static Set<Integer> collectNullConstants(Mir.Function fn) {
        Set<Integer> nulls = new HashSet<>();
        for (Mir.Block b : fn.blocks) {
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.ConstInstr ci && ci.literal() == null && ci.result() != null) {
                    nulls.add(ci.result().id());
                }
            }
        }
        return nulls;
    }

    private static boolean isNullComparisonWith(Mir.BinaryInstr bi, int valId, Set<Integer> nullIds) {
        String op = bi.operator();
        if (!"==".equals(op) && !"!=".equals(op) && !"===".equals(op) && !"!==".equals(op)) {
            return false;
        }
        return (bi.left().id() == valId && nullIds.contains(bi.right().id()))
            || (bi.right().id() == valId && nullIds.contains(bi.left().id()));
    }

    /**
     * Скаляризация ненулевых nullable-примитивов в MIR SSA:
     * если nullable-примитив инициализируется и обновляется только ненулевыми примитивами
     * и нигде не утекает как ссылка, представление заменяется на непримитивный SSA-регистр.
     */
    private static void scalarizeNonNullPrimitives(Mir.Function fn) {
        Set<Integer> nullIds = collectNullConstants(fn);
        Map<Integer, Mir.Value> candidates = new LinkedHashMap<>();
        Map<Integer, Mir.Instr> defInstr = new HashMap<>();
        Map<Integer, Mir.Phi> defPhi = new HashMap<>();

        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                defPhi.put(phi.result().id(), phi);
                if (isBoxedNullablePrimitive(phi.result().type())) {
                    candidates.put(phi.result().id(), phi.result());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                if (instr.result() != null) {
                    defInstr.put(instr.result().id(), instr);
                    if (isBoxedNullablePrimitive(instr.result().type())) {
                        candidates.put(instr.result().id(), instr.result());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;

        boolean changed;
        do {
            changed = false;
            List<Integer> ids = new ArrayList<>(candidates.keySet());
            for (int id : ids) {
                Mir.Value v = candidates.get(id);
                if (v == null) continue;
                IrType base = unboxedPrimitiveType(v.type());
                if (base == null) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }
                boolean defOk = false;
                Mir.Instr di = defInstr.get(id);
                Mir.Phi dp = defPhi.get(id);
                if (di instanceof Mir.ConvertInstr cv && !cv.numericCast() && cv.source().type().equals(base)) {
                    defOk = true;
                } else if (di instanceof Mir.CopyInstr cp && candidates.containsKey(cp.source().id())
                        && candidates.get(cp.source().id()).type().equals(v.type())) {
                    defOk = true;
                } else if (dp != null && !dp.incomingByBlock().isEmpty()) {
                    defOk = true;
                    for (Mir.Value inVal : dp.incomingByBlock().values()) {
                        if (inVal == null || !candidates.containsKey(inVal.id())
                                || !candidates.get(inVal.id()).type().equals(v.type())) {
                            defOk = false;
                            break;
                        }
                    }
                }
                if (!defOk) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }

                boolean usesOk = true;
                for (Mir.Block b : fn.blocks) {
                    for (Mir.Phi phi : b.phis) {
                        for (Mir.Value inVal : phi.incomingByBlock().values()) {
                            if (inVal != null && inVal.id() == id && !candidates.containsKey(phi.result().id())) {
                                usesOk = false;
                                break;
                            }
                        }
                        if (!usesOk) break;
                    }
                    if (!usesOk) break;
                    for (Mir.Instr instr : b.instructions) {
                        if (instr instanceof Mir.DebugBindInstr) continue;
                        List<Mir.Value> ops = IrVerifier.operandsOf(instr);
                        boolean usesThis = false;
                        for (Mir.Value op : ops) {
                            if (op != null && op.id() == id) { usesThis = true; break; }
                        }
                        if (!usesThis) continue;
                        if (instr instanceof Mir.ConvertInstr cv && !cv.numericCast() && cv.targetType().equals(base)) {
                            continue;
                        }
                        if (instr instanceof Mir.CheckNotNullInstr cnn && cnn.result().type().equals(base)) {
                            continue;
                        }
                        if (instr instanceof Mir.CopyInstr cp && cp.result() != null && candidates.containsKey(cp.result().id())) {
                            continue;
                        }
                        if (instr instanceof Mir.BinaryInstr bi && isNullComparisonWith(bi, id, nullIds)) {
                            continue;
                        }
                        usesOk = false;
                        break;
                    }
                    if (!usesOk) break;
                    if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null && bt.condition().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null && st.selector().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null && rt.value().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null && tt.exception().id() == id) usesOk = false;
                    if (!usesOk) break;
                }
                if (!usesOk) {
                    candidates.remove(id);
                    changed = true;
                }
            }
        } while (changed);

        if (candidates.isEmpty()) return;

        Map<Integer, Mir.Value> unboxedValues = new HashMap<>();
        for (Map.Entry<Integer, Mir.Value> entry : candidates.entrySet()) {
            Mir.Value orig = entry.getValue();
            IrType base = unboxedPrimitiveType(orig.type());
            unboxedValues.put(entry.getKey(), new Mir.Value(orig.id(), base, orig.debugName()));
        }

        for (Mir.Block b : fn.blocks) {
            for (int i = 0; i < b.phis.size(); i++) {
                Mir.Phi phi = b.phis.get(i);
                Mir.Value newRes = unboxedValues.get(phi.result().id());
                if (newRes != null) {
                    Map<Integer, Mir.Value> newInc = new LinkedHashMap<>();
                    for (Map.Entry<Integer, Mir.Value> e : phi.incomingByBlock().entrySet()) {
                        Mir.Value iv = e.getValue();
                        newInc.put(e.getKey(), iv != null && unboxedValues.containsKey(iv.id()) ? unboxedValues.get(iv.id()) : iv);
                    }
                    b.phis.set(i, new Mir.Phi(newRes, phi.variableName(), newInc));
                }
            }
            for (int i = 0; i < b.instructions.size(); i++) {
                Mir.Instr instr = b.instructions.get(i);
                if (instr instanceof Mir.DebugBindInstr db && db.value()!=null && unboxedValues.containsKey(db.value().id())) {
                    b.instructions.set(i, new Mir.DebugBindInstr(db.line(), db.local(), null));
                } else if (instr instanceof Mir.ConvertInstr cv && cv.result() != null && unboxedValues.containsKey(cv.result().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cv.line(), unboxedValues.get(cv.result().id()), cv.source()));
                } else if (instr instanceof Mir.CopyInstr cp && cp.result() != null && unboxedValues.containsKey(cp.result().id())) {
                    Mir.Value src = unboxedValues.getOrDefault(cp.source().id(), cp.source());
                    b.instructions.set(i, new Mir.CopyInstr(cp.line(), unboxedValues.get(cp.result().id()), src));
                } else if (instr instanceof Mir.ConvertInstr cv && unboxedValues.containsKey(cv.source().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cv.line(), cv.result(), unboxedValues.get(cv.source().id())));
                } else if (instr instanceof Mir.CheckNotNullInstr cnn && unboxedValues.containsKey(cnn.source().id())) {
                    b.instructions.set(i, new Mir.CopyInstr(cnn.line(), cnn.result(), unboxedValues.get(cnn.source().id())));
                } else if (instr instanceof Mir.BinaryInstr bi) {
                    int lid = bi.left().id();
                    int rid = bi.right().id();
                    if ((unboxedValues.containsKey(lid) && nullIds.contains(rid))
                            || (unboxedValues.containsKey(rid) && nullIds.contains(lid))) {
                        boolean isNotEqual = "!=".equals(bi.operator()) || "!==".equals(bi.operator());
                        b.instructions.set(i, new Mir.ConstInstr(bi.line(), bi.result(), isNotEqual));
                    }
                }
            }
        }
    }

    /**
     * Двухслотовое представление nullable-примитивов в MIR SSA:
     * локальные nullable-примитивы, чередующие примитивные значения и `пусто` и читаемые
     * только через сравнения с `пусто` и оператор `??` с примитивным результатом,
     * расщепляются на пару SSA-значений (value: T, present: bool) без аллокации обёрток.
     */
    private static void scalarizeNullablePairs(Mir.Function fn, int[] nextValId) {
        if (fn.dominatorTree == null) return;
        Set<Integer> nullIds = collectNullConstants(fn);
        Map<Integer, Mir.Value> candidates = new LinkedHashMap<>();
        Map<Integer, Mir.Instr> defInstr = new HashMap<>();
        Map<Integer, Mir.Phi> defPhi = new HashMap<>();
        Map<Integer, Integer> defBlockId = new HashMap<>();

        for (Mir.Block b : fn.blocks) {
            for (Mir.Phi phi : b.phis) {
                defPhi.put(phi.result().id(), phi);
                defBlockId.put(phi.result().id(), b.id);
                if (isBoxedNullablePrimitive(phi.result().type())) {
                    candidates.put(phi.result().id(), phi.result());
                }
            }
            for (Mir.Instr instr : b.instructions) {
                if (instr.result() != null) {
                    defInstr.put(instr.result().id(), instr);
                    defBlockId.put(instr.result().id(), b.id);
                    if (isBoxedNullablePrimitive(instr.result().type())) {
                        candidates.put(instr.result().id(), instr.result());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;

        // Collect blocks dominated by a proven non-null check on each value ID:
        // valueId -> set of blockIds where valueId is guaranteed non-null
        Map<Integer, Set<Integer>> nonNullGuardedBlocks = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null) {
                Mir.Instr condDef = defInstr.get(bt.condition().id());
                if (condDef instanceof Mir.BinaryInstr bi) {
                    int checkedId = -1;
                    if (candidates.containsKey(bi.left().id()) && nullIds.contains(bi.right().id())) {
                        checkedId = bi.left().id();
                    } else if (candidates.containsKey(bi.right().id()) && nullIds.contains(bi.left().id())) {
                        checkedId = bi.right().id();
                    }
                    if (checkedId >= 0) {
                        int nonNullTarget = -1;
                        if ("!=".equals(bi.operator()) || "!==".equals(bi.operator())) {
                            nonNullTarget = bt.trueBlockId();
                        } else if ("==".equals(bi.operator()) || "===".equals(bi.operator())) {
                            nonNullTarget = bt.falseBlockId();
                        }
                        if (nonNullTarget >= 0 && fn.blocks.get(nonNullTarget).predecessors.size() == 1) {
                            Set<Integer> guarded = nonNullGuardedBlocks.computeIfAbsent(checkedId, k -> new HashSet<>());
                            for (Mir.Block targetBlk : fn.blocks) {
                                if (fn.dominatorTree.dominates(nonNullTarget, targetBlk.id)) {
                                    guarded.add(targetBlk.id);
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean changed;
        do {
            changed = false;
            List<Integer> ids = new ArrayList<>(candidates.keySet());
            for (int id : ids) {
                Mir.Value v = candidates.get(id);
                if (v == null) continue;
                IrType base = unboxedPrimitiveType(v.type());
                if (base == null) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }
                boolean defOk = false;
                Mir.Instr di = defInstr.get(id);
                Mir.Phi dp = defPhi.get(id);
                if (di instanceof Mir.ConstInstr ci && ci.literal() == null) {
                    defOk = true;
                } else if (di instanceof Mir.ConvertInstr cv && !cv.numericCast() && (cv.source().type().equals(base) || nullIds.contains(cv.source().id()))) {
                    defOk = true;
                } else if (di instanceof Mir.CopyInstr cp && candidates.containsKey(cp.source().id())
                        && candidates.get(cp.source().id()).type().equals(v.type())) {
                    defOk = true;
                } else if (dp != null && !dp.incomingByBlock().isEmpty()) {
                    defOk = true;
                    for (Mir.Value inVal : dp.incomingByBlock().values()) {
                        if (inVal == null || !candidates.containsKey(inVal.id())
                                || !candidates.get(inVal.id()).type().equals(v.type())) {
                            defOk = false;
                            break;
                        }
                    }
                }
                if (!defOk) {
                    candidates.remove(id);
                    changed = true;
                    continue;
                }

                Set<Integer> guardedBlocks = nonNullGuardedBlocks.getOrDefault(id, Set.of());
                boolean usesOk = true;
                for (Mir.Block b : fn.blocks) {
                    for (Mir.Phi phi : b.phis) {
                        for (Mir.Value inVal : phi.incomingByBlock().values()) {
                            if (inVal != null && inVal.id() == id && !candidates.containsKey(phi.result().id())) {
                                usesOk = false;
                                break;
                            }
                        }
                        if (!usesOk) break;
                    }
                    if (!usesOk) break;
                    for (Mir.Instr instr : b.instructions) {
                        if (instr instanceof Mir.DebugBindInstr) continue;
                        List<Mir.Value> ops = IrVerifier.operandsOf(instr);
                        boolean usesThis = false;
                        for (Mir.Value op : ops) {
                            if (op != null && op.id() == id) { usesThis = true; break; }
                        }
                        if (!usesThis) continue;
                        if (instr instanceof Mir.CopyInstr cp && cp.result() != null && candidates.containsKey(cp.result().id())) {
                            continue;
                        }
                        if (instr instanceof Mir.BinaryInstr bi && isNullComparisonWith(bi, id, nullIds)) {
                            continue;
                        }
                        if (instr instanceof Mir.ConvertInstr cv && !cv.numericCast()
                                && cv.targetType().equals(base) && guardedBlocks.contains(b.id)) {
                            continue;
                        }
                        usesOk = false;
                        break;
                    }
                    if (!usesOk) break;
                    if (b.terminator instanceof Mir.BranchTerm bt && bt.condition() != null && bt.condition().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.SwitchTerm st && st.selector() != null && st.selector().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ReturnTerm rt && rt.value() != null && rt.value().id() == id) usesOk = false;
                    if (b.terminator instanceof Mir.ThrowTerm tt && tt.exception() != null && tt.exception().id() == id) usesOk = false;
                    if (!usesOk) break;
                }
                if (!usesOk) {
                    candidates.remove(id);
                    changed = true;
                }
            }
        } while (changed);

        if (candidates.isEmpty()) return;

        Map<Integer, Mir.Value> valSlots = new HashMap<>();
        Map<Integer, Mir.Value> presentSlots = new HashMap<>();
        for (Map.Entry<Integer, Mir.Value> entry : candidates.entrySet()) {
            Mir.Value orig = entry.getValue();
            IrType base = unboxedPrimitiveType(orig.type());
            String baseName = orig.debugName() != null ? orig.debugName() : "$pair";
            valSlots.put(entry.getKey(), new Mir.Value(nextValId[0]++, base, baseName + "$val"));
            presentSlots.put(entry.getKey(), new Mir.Value(nextValId[0]++, IrType.BOOL, baseName + "$present"));
        }

        for (Mir.Block b : fn.blocks) {
            List<Mir.Phi> updatedPhis = new ArrayList<>();
            for (Mir.Phi phi : b.phis) {
                int pid = phi.result().id();
                if (candidates.containsKey(pid)) {
                    Map<Integer, Mir.Value> valIncoming = new LinkedHashMap<>();
                    Map<Integer, Mir.Value> presIncoming = new LinkedHashMap<>();
                    for (Map.Entry<Integer, Mir.Value> e : phi.incomingByBlock().entrySet()) {
                        int predId = e.getKey();
                        int inId = e.getValue().id();
                        valIncoming.put(predId, valSlots.get(inId));
                        presIncoming.put(predId, presentSlots.get(inId));
                    }
                    updatedPhis.add(new Mir.Phi(valSlots.get(pid), phi.variableName() + "$val", valIncoming));
                    updatedPhis.add(new Mir.Phi(presentSlots.get(pid), phi.variableName() + "$present", presIncoming));
                } else {
                    updatedPhis.add(phi);
                }
            }
            b.phis.clear();
            b.phis.addAll(updatedPhis);

            List<Mir.Instr> updatedInstrs = new ArrayList<>(b.instructions.size() + 4);
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.DebugBindInstr db && db.value()!=null && candidates.containsKey(db.value().id())) {
                    updatedInstrs.add(new Mir.DebugBindInstr(db.line(), db.local(), null));
                    continue;
                }
                int rid = instr.result() != null ? instr.result().id() : -1;
                if (rid >= 0 && candidates.containsKey(rid)) {
                    Mir.Value vSlot = valSlots.get(rid);
                    Mir.Value pSlot = presentSlots.get(rid);
                    if (instr instanceof Mir.ConstInstr ci && ci.literal() == null) {
                        updatedInstrs.add(new Mir.ConstInstr(ci.line(), vSlot, defaultZeroFor(vSlot.type())));
                        updatedInstrs.add(new Mir.ConstInstr(ci.line(), pSlot, Boolean.FALSE));
                    } else if (instr instanceof Mir.ConvertInstr cv) {
                        if (nullIds.contains(cv.source().id())) {
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), vSlot, defaultZeroFor(vSlot.type())));
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), pSlot, Boolean.FALSE));
                        } else {
                            updatedInstrs.add(new Mir.CopyInstr(cv.line(), vSlot, cv.source()));
                            updatedInstrs.add(new Mir.ConstInstr(cv.line(), pSlot, Boolean.TRUE));
                        }
                    } else if (instr instanceof Mir.CopyInstr cp) {
                        int sid = cp.source().id();
                        updatedInstrs.add(new Mir.CopyInstr(cp.line(), vSlot, valSlots.get(sid)));
                        updatedInstrs.add(new Mir.CopyInstr(cp.line(), pSlot, presentSlots.get(sid)));
                    }
                    continue;
                }
                if (instr instanceof Mir.ConvertInstr cv && candidates.containsKey(cv.source().id())) {
                    updatedInstrs.add(new Mir.CopyInstr(cv.line(), cv.result(), valSlots.get(cv.source().id())));
                    continue;
                }
                if (instr instanceof Mir.BinaryInstr bi) {
                    int checkedId = -1;
                    if (candidates.containsKey(bi.left().id()) && nullIds.contains(bi.right().id())) {
                        checkedId = bi.left().id();
                    } else if (candidates.containsKey(bi.right().id()) && nullIds.contains(bi.left().id())) {
                        checkedId = bi.right().id();
                    }
                    if (checkedId >= 0) {
                        Mir.Value pSlot = presentSlots.get(checkedId);
                        if ("!=".equals(bi.operator()) || "!==".equals(bi.operator())) {
                            updatedInstrs.add(new Mir.CopyInstr(bi.line(), bi.result(), pSlot));
                        } else {
                            updatedInstrs.add(new Mir.UnaryInstr(bi.line(), bi.result(), "!", pSlot));
                        }
                        continue;
                    }
                }
                updatedInstrs.add(instr);
            }
            b.instructions.clear();
            b.instructions.addAll(updatedInstrs);
        }
    }

    private static Object normalizeConstant(Object raw, IrType type) {
        if (raw instanceof BigInteger bi) {
            if (type.kind() == IrType.Kind.LONG) return Long.valueOf(bi.longValue());
            return Integer.valueOf(bi.intValue());
        }
        return raw;
    }

    private static Object evalNumericUnary(String op, Object raw, IrType type) {
        if (!(raw instanceof Number n) || !(op.equals("+") || op.equals("-"))) return null;
        boolean neg=op.equals("-");
        return switch(type.kind()) {
            case INT -> neg ? -n.intValue() : n.intValue();
            case LONG -> neg ? -n.longValue() : n.longValue();
            case FLOAT -> neg ? -n.floatValue() : n.floatValue();
            case DOUBLE -> neg ? -n.doubleValue() : n.doubleValue();
            default -> null;
        };
    }

    private static Object evalBinary(String op, Object a, Object b, IrType resultType) {
        if ("**".equals(op) && a instanceof Number x && b instanceof Number y)
            return StrictMath.pow(x.doubleValue(), y.doubleValue());
        if (a instanceof Number x && b instanceof Number y) {
            if(resultType.kind()==IrType.Kind.FLOAT) {
                float u=x.floatValue(),v=y.floatValue();
                return switch(op){case "+"->u+v;case "-"->u-v;case "*"->u*v;case "/"->u/v;default->null;};
            }
            if(resultType.kind()==IrType.Kind.DOUBLE) {
                double u=x.doubleValue(),v=y.doubleValue();
                return switch(op){case "+"->u+v;case "-"->u-v;case "*"->u*v;case "/"->u/v;default->null;};
            }
        }
        if (a instanceof Integer x && b instanceof Integer y) {
            return switch (op) {
                case "+" -> x + y;
                case "-" -> x - y;
                case "*" -> x * y;
                case "//" -> y == 0 ? null : Math.floorDiv(x, y);
                case "%" -> y == 0 ? null : Math.floorMod(x, y);
                case "==" -> x.equals(y);
                case "!=" -> !x.equals(y);
                case "<" -> x < y;
                case "<=" -> x <= y;
                case ">" -> x > y;
                case ">=" -> x >= y;
                default -> null;
            };
        }
        if (a instanceof Long x && b instanceof Long y) {
            return switch (op) {
                case "+" -> x + y;
                case "-" -> x - y;
                case "*" -> x * y;
                case "//" -> y == 0L ? null : Math.floorDiv(x, y);
                case "%" -> y == 0L ? null : Math.floorMod(x, y);
                case "==" -> x.equals(y);
                case "!=" -> !x.equals(y);
                case "<" -> x < y;
                case "<=" -> x <= y;
                case ">" -> x > y;
                case ">=" -> x >= y;
                default -> null;
            };
        }
        if (a instanceof Boolean x && b instanceof Boolean y) {
            return switch (op) {
                case "&&", "и" -> x && y;
                case "||", "или" -> x || y;
                case "==" -> x == y;
                case "!=" -> x != y;
                default -> null;
            };
        }
        return null;
    }
}
