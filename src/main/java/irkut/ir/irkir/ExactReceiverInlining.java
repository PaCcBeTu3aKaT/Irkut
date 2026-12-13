package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;

public final class ExactReceiverInlining {
    private ExactReceiverInlining() {}
    public static void run(Mir.Module module,Hir.Module hir) { run(module,hir,false); }
    public static void run(Mir.Module module,Hir.Module hir,boolean hierarchy) {
        run(module,hir,hierarchy,false);
    }
    public static void run(Mir.Module module,Hir.Module hir,boolean hierarchy,boolean project) {
        var classes=new HashMap<String,Hir.ClassDecl>();for(var cls:hir.classes())classes.put(cls.name(),cls);
        var targets=new IdentityHashMap<SemanticAnalyzer.FunctionSymbol,Mir.Function>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.name.equals(fn.hirSource.symbol().syntax.name))targets.put(fn.hirSource.symbol(),fn);
        var facts=project&&hierarchy?ProjectReceiverTypes.analyze(module,classes):null;
        for(var fn:module.functions()) {
            if(!fn.exceptionEdges.isEmpty())continue;
            var exact=facts==null?ExactReceiverTypes.analyze(fn,classes,hierarchy):facts.exact().get(fn);if(exact.isEmpty()&&(facts==null||facts.receivers().get(fn).isEmpty()))continue;
            int budget=256;
            for(var block:fn.blocks) {
                var output=new ArrayList<Mir.Instr>();
                for(var ins:block.instructions) {
                    if(!(ins instanceof Mir.CallInstr call)||call.receiver()==null||call.irkutTarget()==null||call.javaMethod()!=null||call.rawMethodCall()==null||call.rawMethodCall().safe
                        ||call.invocationPlan()==null||call.invocationPlan().hasOmissions()||call.result()==null||!call.result().type().isPrimitive()) {output.add(ins);continue;}
                    var symbol=call.irkutTarget();var cls=exact.get(call.receiver().id());var resolved=hierarchy?ExactVirtualTargets.resolve(call,cls,classes):null;
                    if(resolved==null&&facts!=null)resolved=ProjectReceiverTypes.commonTarget(call,facts.receivers().get(fn).get(call.receiver().id()),classes);
                    var target=targets.get(resolved==null?symbol:resolved);
                    if((resolved==null&&(cls==null||cls!=classes.get(symbol.ownerClass)))||target==null||target==fn||target.isStatic||target.isConstructor
                        ||symbol.hasDefaults()||symbol.syntax.nativeSpec!=null||!symbol.syntax.typeParameters.isEmpty()||!symbol.syntax.annotations.isEmpty()
                        ||target.blocks.size()!=1||!target.exceptionEdges.isEmpty()||!target.blocks.getFirst().phis.isEmpty()
                        ||target.parameters.size()!=call.arguments().size()+1||!target.returnType.equals(call.result().type())) {output.add(ins);continue;}
                    var body=target.blocks.getFirst().instructions.stream().filter(i->!(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr)).toList();
                    if(body.size()>32||body.size()+1>budget||!(target.blocks.getFirst().terminator instanceof Mir.ReturnTerm ret)||ret.value()==null) {output.add(ins);continue;}
                    var mapped=new HashMap<Integer,Mir.Value>();var seen=new HashSet<Integer>();boolean valid=true;
                    for(int i=1;i<target.parameters.size();i++) {
                        int at=call.invocationPlan().argumentForParameter(i-1);var parameter=target.parameters.get(i);
                        if(at<0||at>=call.arguments().size()||!seen.add(at)||!parameter.type().isPrimitive()||!parameter.type().equals(call.arguments().get(at).type())) {valid=false;break;}
                        mapped.put(parameter.id(),call.arguments().get(at));
                    }
                    if(!valid){output.add(ins);continue;}
                    var available=new HashSet<>(mapped.keySet());
                    for(var item:body) {
                        if(!ScalarInstructionCloner.scalarInstruction(item)||IrVerifier.operandsOf(item).stream().anyMatch(v->!available.contains(v.id()))) {valid=false;break;}
                        available.add(item.result().id());
                    }
                    if(!valid||!available.contains(ret.value().id())||!ret.value().type().equals(call.result().type())){output.add(ins);continue;}
                    for(var item:body) {
                        var result=new Mir.Value(fn.nextValueId++,item.result().type(),"$exact_inline");
                        output.add(ScalarInstructionCloner.remap(item,result,mapped,call.line()));mapped.put(item.result().id(),result);
                    }
                    output.add(new Mir.CopyInstr(call.line(),call.result(),mapped.get(ret.value().id())));budget-=body.size()+1;
                }
                block.instructions.clear();block.instructions.addAll(output);
            }
        }
    }
}
