package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;

final class ExactVirtualTargets {
    private ExactVirtualTargets() {}

    static boolean subtype(Hir.ClassDecl actual, Hir.ClassDecl expected) {
        if (actual == null || expected == null) return false;
        var pending = new ArrayDeque<SemanticAnalyzer.ClassSymbol>();
        var seen = new HashSet<SemanticAnalyzer.ClassSymbol>();
        pending.add(actual.symbol());
        while (!pending.isEmpty()) {
            var type = pending.removeFirst();
            if (!seen.add(type)) continue;
            if (type == expected.symbol()) return true;
            if (type.parent != null) pending.add(type.parent);
            pending.addAll(type.interfaces);
        }
        return false;
    }

    static boolean identityConversion(Hir.ClassDecl actual, IrType target, Map<String,Hir.ClassDecl> classes) {
        if (actual == null || !target.isReference()) return false;
        if (target.descriptor().equals("Ljava/lang/Object;")) return true;
        return target.className()!=null && subtype(actual, classes.get(GenericTypes.raw(target.className())));
    }

    private static boolean primitiveMethod(SemanticAnalyzer.FunctionSymbol method) {
        return method != null && method.publicAccess && !method.staticMember && !method.syntax.constructor
            && !method.hasDefaults() && method.syntax.nativeSpec == null && method.syntax.annotations.isEmpty()
            && method.syntax.typeParameters.isEmpty() && IrType.fromSemantic(method.returnType, null).isPrimitive()
            && method.parameters.stream().allMatch(p -> IrType.fromSemantic(p, null).isPrimitive());
    }

    static SemanticAnalyzer.FunctionSymbol resolve(Mir.CallInstr call, Hir.ClassDecl actual, Map<String,Hir.ClassDecl> classes) {
        var declared = call.irkutTarget();
        if (actual == null || !primitiveMethod(declared) || call.receiver() == null || !call.isVirtual()
                || call.javaMethod() != null || call.rawMethodCall() == null || call.rawMethodCall().safe
                || call.rawMethodCall().object instanceof Ast.Name n && n.name.equals("родитель")
                || call.invocationPlan() == null || call.invocationPlan().hasOmissions()
                || call.invocationPlan().target() != declared) return null;
        var owner = classes.get(declared.ownerClass);
        if (!subtype(actual, owner) || !owner.typeParameters().isEmpty()) return null;
        var seen = new HashSet<SemanticAnalyzer.ClassSymbol>();
        for (var cls = actual.symbol(); cls != null; cls = cls.parent) {
            if (!seen.add(cls)) return null;
            var local = classes.get(cls.syntax.name);
            if (local == null || local.symbol() != cls || !local.typeParameters().isEmpty()
                    || cls.externalParent != null
                    || !cls.externalInterfaces.isEmpty()) return null;
            if (cls.bridges.stream().anyMatch(b -> b.erased().syntax.name.equals(declared.syntax.name)
                    && !(primitiveMethod(b.erased()) && primitiveMethod(b.implementation())
                        && b.erased().parameters.equals(b.implementation().parameters)
                        && b.erased().returnType == b.implementation().returnType))) return null;
            var matching = cls.methods.getOrDefault(declared.syntax.name, java.util.List.of()).stream()
                .filter(m -> m.parameters.equals(declared.parameters)).toList();
            if (matching.isEmpty()) continue;
            if (matching.size() != 1) return null;
            var found = matching.getFirst();
            if (!primitiveMethod(found) || found.syntax.abstractMethod || found.returnType != declared.returnType
                    || !cls.syntax.name.equals(found.ownerClass)) return null;
            return found;
        }
        return null;
    }
}
