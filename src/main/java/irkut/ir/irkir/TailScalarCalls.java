package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer.FunctionSymbol;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TailScalarCalls {
    private static final int MAX_FUNCTIONS=512, MAX_DEPTH=8, MAX_BODY_COST=256;
    private TailScalarCalls() {}

    static Set<FunctionSymbol> analyze(Mir.Module module,boolean transitive,boolean references,boolean arrayWrites) {
        var accepted=TailDefaultArguments.scalarLeaves(module);
        if((!transitive&&!references)||module.functions().size()>MAX_FUNCTIONS)return accepted;
        var candidates=new IdentityHashMap<FunctionSymbol,Mir.Function>();
        for(var f:module.functions())if(eligible(f,references)&&bridgeMatches(f))candidates.put(f.hirSource.symbol(),f);
        var dependencies=new IdentityHashMap<FunctionSymbol,List<FunctionSymbol>>();
        for(var f:candidates.values()) {
            var calls=dependencies(f,candidates,references,arrayWrites);
            if(calls!=null)dependencies.put(f.hirSource.symbol(),calls);
        }
        for(int depth=0;depth<=(transitive?MAX_DEPTH:0);depth++) {
            var next=Collections.newSetFromMap(new IdentityHashMap<FunctionSymbol,Boolean>());
            for(var e:dependencies.entrySet())if(!accepted.contains(e.getKey())&&(depth>0||e.getValue().isEmpty())&&accepted.containsAll(e.getValue()))next.add(e.getKey());
            if(next.isEmpty()&&depth>0)break;
            accepted.addAll(next);
        }
        return accepted;
    }

    private static boolean eligible(Mir.Function f,boolean references) {
        return f.ownerClass==null&&f.isStatic&&ControlFlowRewrite.ordinary(f)&&type(f.returnType,references)&&f.exceptionEdges.isEmpty()
            &&f.parameters.stream().allMatch(p->type(p.type(),references));
    }

    private static boolean type(IrType type,boolean references) {
        return type.isPrimitive()||references&&type.isReference()&&!type.equals(IrType.NULL);
    }

    private static boolean referenceOperation(Mir.Instr i) {
        if(i instanceof Mir.CopyInstr c)return c.result().type().isReference()&&c.result().type().equals(c.source().type());
        if(i instanceof Mir.ConstInstr c)return c.result().type().isReference()&&(c.literal()==null||c.literal() instanceof String&&c.result().type().equals(IrType.STRING));
        if(i instanceof Mir.BinaryInstr b)return b.result().type().equals(IrType.BOOL)&&TailDefaultArguments.referenceComparison(b.left().type(),b.right().type(),b.operator());
        if(i instanceof Mir.ConvertInstr c) {
            var from=c.source().type();var to=c.targetType();
            if(c.numericCast()||!to.equals(c.result().type()))return false;
            if(from.equals(to))return true;
            if(from.isReference()&&to.isReference())return from.equals(IrType.NULL)||from.asNullable().equals(to)||to.equals(IrType.OBJECT)&&!from.nullable();
            return from.isPrimitive()&&from.asNullable().equals(to)||to.isPrimitive()&&to.asNullable().equals(from);
        }
        if(i instanceof Mir.CheckNotNullInstr c)return c.source().type().isReference()&&c.result().type().asNullable().equals(c.source().type());
        if(i instanceof Mir.ArrayLoadInstr a)return a.genericSignature()==null&&a.array().type().kind()==IrType.Kind.ARRAY&&a.result().type().isPrimitive()&&a.array().type().descriptor().equals("["+a.result().type().descriptor())&&a.index().type().equals(IrType.INT);
        return false;
    }

    private static boolean primitiveArrayWrite(Mir.Instr i) {
        return i instanceof Mir.ArrayStoreInstr a && a.genericSignature()==null
            && a.array().type().kind()==IrType.Kind.ARRAY && a.value().type().isPrimitive()
            && a.array().type().descriptor().equals("["+a.value().type().descriptor())
            && a.index().type().equals(IrType.INT);
    }

    static boolean bridgeMatches(Mir.Function f) {
        var symbol=f.hirSource.symbol();
        if(symbol.ownerClass!=null||symbol.parameters.size()!=f.parameters.size()||symbol.syntax.parameters.size()!=f.parameters.size()
            ||!IrType.fromSemantic(symbol.returnType,symbol.returnClass).equals(f.returnType))return false;
        for(int i=0;i<f.parameters.size();i++) {
            var formal=symbol.syntax.parameters.get(i).symbol;
            if(formal==null||!IrType.fromSemantic(formal.type,formal.className).equals(f.parameters.get(i).type()))return false;
        }
        return true;
    }

    private static List<FunctionSymbol> dependencies(Mir.Function f,Map<FunctionSymbol,Mir.Function> candidates,boolean references,boolean arrayWrites) {
        var calls=new ArrayList<FunctionSymbol>();int cost=0;
        for(var b:f.blocks) {
            if(!b.exceptionalSuccessors.isEmpty()||b.phis.stream().anyMatch(p->!type(p.result().type(),references))||
                !(b.terminator instanceof Mir.JumpTerm||b.terminator instanceof Mir.BranchTerm||b.terminator instanceof Mir.SwitchTerm||b.terminator instanceof Mir.ReturnTerm))return null;
            cost+=1+b.phis.size();
            for(var i:b.instructions) {
                if(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr)continue;
                if(++cost>MAX_BODY_COST)return null;
                if(ScalarInstructionCloner.scalarInstruction(i)||references&&referenceOperation(i)||references&&arrayWrites&&primitiveArrayWrite(i))continue;
                if(!(i instanceof Mir.CallInstr c))return null;
                var target=candidates.get(c.irkutTarget());
                if(target==null||c.receiver()!=null||c.isVirtual()||c.javaMethod()!=null||c.rawCall()==null||c.rawMethodCall()!=null||
                    c.invocationPlan()==null||c.invocationPlan().hasOmissions()||c.invocationPlan().target()!=target.hirSource.symbol()||
                    !target.name.equals(c.targetName())||c.result()==null||!target.returnType.equals(c.result().type())||target.parameters.size()!=c.arguments().size())return null;
                var used=new java.util.HashSet<Integer>();
                for(int p=0;p<target.parameters.size();p++) {
                    int a=c.invocationPlan().argumentForParameter(p);
                    if(a<0||a>=c.arguments().size()||!used.add(a)||TailRecursion.exactArgument(f,c.arguments().get(a),target.parameters.get(p).type())==null)return null;
                }
                calls.add(target.hirSource.symbol());
            }
        }
        return cost<=MAX_BODY_COST?List.copyOf(calls):null;
    }
}
