package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

final class ModuleCallTargets {
    private final IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function> targets = new IdentityHashMap<>();

    ModuleCallTargets(Mir.Module module) {
        Set<SemanticAnalyzer.FunctionSymbol> ambiguous = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (var fn : module.functions()) {
            if (fn.hirSource == null || fn.hirSource.symbol() == null) continue;
            var symbol = fn.hirSource.symbol();
            if (targets.putIfAbsent(symbol, fn) != null) ambiguous.add(symbol);
        }
        ambiguous.forEach(targets::remove);
    }

    boolean unique(Mir.Function fn) {
        return fn.hirSource != null && targets.get(fn.hirSource.symbol()) == fn;
    }

    Mir.Function resolve(Mir.CallInstr call) {
        if (call.receiver() != null || call.isVirtual() || call.javaMethod() != null || call.result() == null
                || !"<module>".equals(call.targetOwner()) || call.irkutTarget() == null) return null;
        var fn = targets.get(call.irkutTarget());
        if (fn == null || !fn.name.equals(call.targetName()) || !fn.returnType.equals(call.result().type())
                || fn.parameters.size() != call.arguments().size()) return null;
        var plan = call.invocationPlan();
        if (plan != null && (plan.hasOmissions() || plan.target() != call.irkutTarget())) return null;
        var seen = new HashSet<Integer>();
        for (int i = 0; i < fn.parameters.size(); i++) {
            int source = plan == null ? i : plan.argumentForParameter(i);
            if (source < 0 || source >= call.arguments().size() || !seen.add(source)) return null;
        }
        return fn;
    }

    static Mir.Value argument(Mir.CallInstr call, int parameter) {
        var plan = call.invocationPlan();
        return call.arguments().get(plan == null ? parameter : plan.argumentForParameter(parameter));
    }
}
