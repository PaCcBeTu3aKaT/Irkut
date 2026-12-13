package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.UnaryOperator;

final class ControlFlowRewrite {
    private ControlFlowRewrite() {}

    static Mir.Block copy(Mir.Block block, IntUnaryOperator ids) {
        var out = new Mir.Block(ids.applyAsInt(block.id), block.label);
        out.debugScopeAtEntry.addAll(block.debugScopeAtEntry);
        out.instructions.addAll(block.instructions);
        for (var phi : block.phis) {
            var incoming = new LinkedHashMap<Integer,Mir.Value>();
            phi.incomingByBlock().forEach((id,v) -> incoming.put(ids.applyAsInt(id),v));
            out.phis.add(new Mir.Phi(phi.result(),phi.variableName(),incoming));
        }
        out.terminator = terminator(block.terminator,ids,v -> v);
        for (int id : block.exceptionalSuccessors) out.exceptionalSuccessors.add(ids.applyAsInt(id));
        return out;
    }

    static Mir.Terminator terminator(Mir.Terminator term, IntUnaryOperator ids, UnaryOperator<Mir.Value> values) {
        return terminator(term,ids,values,term.line());
    }

    static Mir.Terminator terminator(Mir.Terminator term, IntUnaryOperator ids, UnaryOperator<Mir.Value> values,int line) {
        return switch (term) {
            case Mir.JumpTerm j -> new Mir.JumpTerm(line,ids.applyAsInt(j.targetBlockId()));
            case Mir.BranchTerm b -> new Mir.BranchTerm(line,values.apply(b.condition()),ids.applyAsInt(b.trueBlockId()),ids.applyAsInt(b.falseBlockId()));
            case Mir.SwitchTerm s -> new Mir.SwitchTerm(line,values.apply(s.selector()),ids.applyAsInt(s.defaultBlockId()),s.cases().stream().map(c -> new Mir.SwitchCase(c.key(),ids.applyAsInt(c.targetBlockId()))).toList(),s.tableSwitch());
            case Mir.ReturnTerm r -> new Mir.ReturnTerm(line,r.value()==null?null:values.apply(r.value()));
            case Mir.ThrowTerm t -> new Mir.ThrowTerm(line,values.apply(t.exception()));
            case Mir.UnreachableTerm u -> u;
        };
    }

    static Mir.Function rebuild(Mir.Function source, List<Mir.Value> params, List<Mir.Block> blocks, int entry, int next) {
        if (!source.exceptionEdges.isEmpty()) throw new IllegalArgumentException("Protected CFG rewrite");
        return rebuild(source,params,blocks,entry,next,List.of());
    }

    static Mir.Function rebuild(Mir.Function source, List<Mir.Value> params, List<Mir.Block> blocks, int entry, int next,List<Mir.ExceptionEdge> edges) {
        for (var b : blocks) b.predecessors.clear();
        for (var b : blocks) for (int to : b.allSuccessorIds()) blocks.get(to).predecessors.add(b.id);
        var succ = blocks.stream().map(Mir.Block::allSuccessorIds).toList();
        var pred = blocks.stream().map(b -> List.copyOf(b.predecessors)).toList();
        var fn = new Mir.Function(source.name,source.ownerClass,source.isStatic,source.isConstructor,params,source.returnType,blocks,entry,next,edges,source.hirSource);
        fn.dominatorTree = DominatorTree.compute(blocks.size(),entry,succ,pred);
        fn.loopTree = LoopTree.analyze(blocks.size(),fn.dominatorTree,succ,pred);
        fn.regionAnalysis = source.regionAnalysis;
        fn.summaryEffects = EffectSummary.summarize(fn,"auto");
        return fn;
    }

    static List<Mir.Value> arguments(Mir.CallInstr call,Mir.Function target,int offset) {
        return arguments(call,target,offset,false);
    }

    static List<Mir.Value> arguments(Mir.CallInstr call,Mir.Function target,int offset,boolean resolved) {
        if (call.invocationPlan()==null || (resolved?call.invocationPlan().target()!=call.irkutTarget():call.invocationPlan().target()!=target.hirSource.symbol()) || call.invocationPlan().hasOmissions() || call.arguments().size()+offset!=target.parameters.size()) return null;
        var result = new ArrayList<Mir.Value>();
        var seen = new java.util.HashSet<Integer>();
        for (int i=offset;i<target.parameters.size();i++) {
            int a=call.invocationPlan().argumentForParameter(i-offset);
            if(a<0||a>=call.arguments().size()||!seen.add(a))return null;
            var formal=target.parameters.get(i);var actual=call.arguments().get(a);
            if(!formal.type().isPrimitive()||!formal.type().equals(actual.type()))return null;
            result.add(actual);
        }
        return result;
    }

    static boolean ordinary(Mir.Function fn) {
        if(fn.hirSource==null||fn.hirSource.symbol()==null||fn.isConstructor)return false;
        var s=fn.hirSource.symbol();
        return fn.name.equals(s.syntax.name)&&!s.hasDefaults()&&s.syntax.nativeSpec==null&&s.syntax.annotations.isEmpty()&&s.syntax.typeParameters.isEmpty();
    }
}
