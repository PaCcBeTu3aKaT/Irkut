package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GenericClassStorage {
    private GenericClassStorage() {}
    public static final String FACTORY = "$irk$storage$new";
    public static final String READ = "$irk$storage$read";
    public static final String ERASED = "$irk$storage$erased";
    public static final String PAYLOAD = "$irk$storage$value";
    public static final String TAG = "$irk$storage$primitive";
    public static final String MARKER = "$irk$storage$marker";
    public static final String CACHE = "$irk$storage$cache";
    public static final String UPDATER = "$irk$storage$updater";
    public record Plan(Hir.ClassDecl declaration, SemanticAnalyzer.FieldSymbol field, IrType type, boolean compact, boolean finalBacking) {}
    private record Candidate(Mir.Block block, int index, Mir.NewObjectInstr allocation, Mir.ConvertInstr box, IrType type) {}

    public static Map<String, Plan> run(Mir.Module module, Hir.Module hir, String profile, boolean compact, boolean finalBacking, boolean costModel) {
        return run(module, hir, profile, compact, finalBacking, costModel, false);
    }

    public static Map<String, Plan> run(Mir.Module module, Hir.Module hir, String profile, boolean compact, boolean finalBacking, boolean costModel, boolean mutableInitial) {
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null)
            functions.put(fn.hirSource.symbol(), fn);
        var models = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, GenericClassScalarization.Model>();
        var setters = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FunctionSymbol>();
        for (var cls : hir.classes()) {
            var model = GenericClassScalarization.inspect(cls, functions, mutableInitial);
            if (model == null || cls.typeParameters().size() != 1 || model.fields().size() != 1) continue;
            var field = model.fields().getFirst();
            var ctor = cls.symbol().constructors.getFirst();
            if (!field.property || !field.publicAccess || field.type != SemanticAnalyzer.Type.OBJECT || (field.className != null && !field.className.equals("java.lang.Object"))
                    || !field.syntax.declaredType.equals(cls.typeParameters().getFirst())
                    || ctor.parameters.size() != 1 || !ctor.syntax.parameters.getFirst().typeName.equals(field.syntax.declaredType)
                    || !ctor.syntax.parameters.getFirst().annotations.isEmpty() || !cls.symbol().bridges.isEmpty()
                    || !cls.symbol().lambdas.isEmpty()) continue;
            var directSetters = new ArrayList<SemanticAnalyzer.FunctionSymbol>();
            boolean valid = true;
            for (var m : cls.methods()) {
                var symbol = m.symbol();
                if (symbol == null) {
                    if (m.name().equals("$property$get$" + field.name) || field.mutable && m.name().equals("$property$set$" + field.name)) continue;
                } else {
                    if (model.projections().containsKey(symbol) && symbol.returnType == SemanticAnalyzer.Type.OBJECT
                            && field.syntax.declaredType.equals(symbol.syntax.declaredReturnType)) continue;
                    if (field.mutable && GenericClassScalarization.simpleSetter(model, symbol, functions.get(symbol)) == field
                            && field.syntax.declaredType.equals(symbol.syntax.parameters.getFirst().typeName)) {
                        directSetters.add(symbol); continue;
                    }
                }
                valid = false; break;
            }
            if (!valid) continue;
            if (cls.symbol().methods.keySet().stream().anyMatch(n -> n.startsWith("$irk$storage$"))) continue;
            models.put(ctor, model);
            for (var setter : directSetters) setters.put(setter, ctor);
        }
        var sites = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, List<Candidate>>();
        var allSites = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Integer>();
        var memberOwners = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, SemanticAnalyzer.FunctionSymbol>();
        var fieldOwners = new IdentityHashMap<SemanticAnalyzer.FieldSymbol, SemanticAnalyzer.FunctionSymbol>();
        var reads = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Map<IrType, Integer>>();
        for (var entry : models.entrySet()) {
            var ctor = entry.getKey(); var model = entry.getValue();
            fieldOwners.put(model.fields().getFirst(), ctor);
            for (var member : model.projections().keySet()) memberOwners.put(member, ctor);
        }
        var written = new java.util.HashSet<SemanticAnalyzer.FunctionSymbol>();
        if (costModel) for (var fn : module.functions()) for (var block : fn.blocks) for (var ins : block.instructions) {
            SemanticAnalyzer.FunctionSymbol mutation = null;
            if (ins instanceof Mir.FieldStoreInstr store && !store.isStatic() && store.javaField() == null)
                mutation = fieldOwners.get(store.fieldSymbol());
            else if (ins instanceof Mir.CallInstr call && call.receiver() != null && call.javaMethod() == null)
                mutation = setters.get(call.irkutTarget());
            if (mutation != null && !models.get(mutation).declaration().name().equals(fn.ownerClass)) written.add(mutation);
            SemanticAnalyzer.FunctionSymbol ctor = null;
            if (ins instanceof Mir.FieldLoadInstr load && !load.isStatic() && load.javaField() == null && load.receiver() != null)
                ctor = fieldOwners.get(load.fieldSymbol());
            else if (ins instanceof Mir.CallInstr call && call.receiver() != null && call.arguments().isEmpty() && call.javaMethod() == null)
                ctor = memberOwners.get(call.irkutTarget());
            if (ctor == null || ins.result() == null || models.get(ctor).declaration().name().equals(fn.ownerClass)) continue;
            reads.computeIfAbsent(ctor, k -> new HashMap<>()).merge(ins.result().type(), 1, Integer::sum);
        }
        for (var fn : module.functions()) {
            var definitions = new HashMap<Integer, Mir.Instr>();
            var uses = useCounts(fn);
            for (var block : fn.blocks) for (var instr : block.instructions)
                if (instr.result() != null) definitions.put(instr.result().id(), instr);
            for (var block : fn.blocks) for (int i = 0; i < block.instructions.size(); i++) {
                if (!(block.instructions.get(i) instanceof Mir.NewObjectInstr n) || n.rawNewObj() == null) continue;
                var raw = n.rawNewObj();
                if (models.containsKey(raw.target)) allSites.merge(raw.target, 1, Integer::sum);
                if (!models.containsKey(raw.target) || raw.invocation == null || raw.invocation.hasOmissions()
                        || raw.genericType == null || n.arguments().size() != 1 || raw.invocation.argumentForParameter(0) != 0) continue;
                var ref = GenericTypes.parse(raw.genericType);
                if (ref == null || ref.nullable() || ref.args().size() != 1) continue;
                var type = GenericClassScalarization.primitive(ref.args().getFirst());
                if (type == null) continue;
                var arg = n.arguments().getFirst();
                if (!(definitions.get(arg.id()) instanceof Mir.ConvertInstr box) || box.numericCast()
                        || !box.targetType().equals(IrType.OBJECT) || !box.source().type().equals(type)) continue;
                if (uses.getOrDefault(arg.id(), 0) != 1) continue;
                if (costModel && guaranteedCached(type, definitions.get(box.source().id()))) continue;
                sites.computeIfAbsent(raw.target, k -> new ArrayList<>()).add(new Candidate(block, i, n, box, type));
            }
        }
        var removed = java.util.Collections.newSetFromMap(new IdentityHashMap<Mir.Instr, Boolean>());
        var plans = new LinkedHashMap<String, Plan>();
        var fields = new IdentityHashMap<SemanticAnalyzer.FieldSymbol, Plan>();
        var projections = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Plan>();
        for (var cls : hir.classes()) {
            if (cls.symbol().constructors.size() != 1) continue;
            var ctor = cls.symbol().constructors.getFirst();
            var candidates = sites.get(ctor);
            if (candidates == null || candidates.isEmpty()) continue;
            var model = models.get(ctor);
            var counts = new LinkedHashMap<IrType, Integer>();
            for (var c : candidates) counts.merge(c.type(), 1, Integer::sum);
            var type = counts.entrySet().stream().sorted(java.util.Comparator.<Map.Entry<IrType, Integer>>comparingInt(Map.Entry::getValue).reversed().thenComparing(e -> e.getKey().descriptor())).findFirst().orElseThrow().getKey();
            if (costModel) {
                var access = reads.getOrDefault(ctor, Map.of());
                int typed = access.getOrDefault(type, 0);
                int other = access.values().stream().mapToInt(Integer::intValue).sum() - typed;
                if (typed == 0 || other != 0 || counts.get(type) != allSites.getOrDefault(ctor, 0).intValue()
                        || model.fields().getFirst().mutable && written.contains(ctor)) continue;
            }
            var field = model.fields().getFirst();
            var plan = new Plan(cls, field, type, field.mutable || compact && !finalBacking, !field.mutable && finalBacking);
            plans.put(cls.name(), plan);
            fields.put(plan.field(), plan);
            for (var method : model.projections().keySet()) projections.put(method, plan);
            for (var c : candidates) if (c.type().equals(type)) {
                c.block().instructions.set(c.index(), new Mir.CallInstr(c.allocation().line(), c.allocation().result(), cls.internalName(), FACTORY,
                        null, List.of(c.box().source()), false, null, null, null, null));
                removed.add(c.box());
            }
        }
        for (var fn : module.functions()) for (var block : fn.blocks) for (int i = 0; i < block.instructions.size(); i++) {
            var ins = block.instructions.get(i);
            Plan plan = null;
            Mir.Value receiver = null;
            if (ins instanceof Mir.FieldLoadInstr load && !load.isStatic() && load.javaField() == null && load.receiver() != null) {
                plan = fields.get(load.fieldSymbol()); receiver = load.receiver();
                if (plan == null && load.fieldSymbol() == null && fn.ownerClass != null) {
                    var own = plans.get(fn.ownerClass);
                    if (own != null && fn.name.equals("$property$get$" + own.field().name)
                            && load.fieldName().equals("$irk$prop$" + own.field().name)) plan = own;
                }
            } else if (ins instanceof Mir.CallInstr call && call.receiver() != null && call.arguments().isEmpty()
                    && call.javaMethod() == null && (call.invocationPlan() == null || !call.invocationPlan().hasOmissions())) {
                plan = projections.get(call.irkutTarget()); receiver = call.receiver();
            }
            if (plan == null || ins.result() == null) continue;
            String target = ins.result().type().equals(plan.type()) ? READ : null;
            if (target == null && ins instanceof Mir.FieldLoadInstr && plan.declaration().name().equals(fn.ownerClass)
                    && ins.result().type().equals(IrType.OBJECT)) target = ERASED;
            if (target != null) block.instructions.set(i, new Mir.CallInstr(ins.line(), ins.result(), plan.declaration().internalName(),
                    target, receiver, List.of(), true, null, null, null, null));
        }
        if (!plans.isEmpty()) for (var fn : module.functions()) {
            for (var block : fn.blocks) block.instructions.removeIf(removed::contains);
            fn.summaryEffects = EffectSummary.summarize(fn, profile);
        }
        return Map.copyOf(plans);
    }

    static boolean factoryCall(Mir.CallInstr call) {
        return call.receiver() == null && !call.isVirtual() && call.irkutTarget() == null && call.javaMethod() == null
                && call.rawCall() == null && call.rawMethodCall() == null && FACTORY.equals(call.targetName())
                && call.arguments().size() == 1 && call.arguments().getFirst().type().isPrimitive()
                && call.result() != null && call.result().type().isReference();
    }

    public static String dump(Map<String, Plan> plans) {
        if (plans.isEmpty()) return "";
        var out = new StringBuilder("=== Generic class storage (experimental JVM layout) ===\n");
        plans.values().stream().sorted(java.util.Comparator.comparing(p -> p.declaration().internalName()))
                .forEach(p -> out.append("  ").append(p.declaration().internalName()).append(" field=").append(p.field().name)
                        .append(" payload=").append(p.type().descriptor()).append(p.field().mutable ? " mutable=initial-only" : "").append(p.finalBacking() ? " erased=final-marker-CAS\n" : p.compact() ? " erased=marker-CAS\n" : " erased=lazy-CAS\n"));
        return out.toString();
    }

    static boolean guaranteedCached(IrType type, Mir.Instr definition) {
        if (type.equals(IrType.BOOL) || type.equals(IrType.BYTE)) return true;
        if (!(definition instanceof Mir.ConstInstr constant)) return false;
        Object literal = constant.literal();
        if (type.equals(IrType.CHAR)) {
            if (literal instanceof Character c) return c <= 127;
            if (literal instanceof Number n) return n.longValue() >= 0 && n.longValue() <= 127;
        }
        if (type.equals(IrType.SHORT) || type.equals(IrType.INT) || type.equals(IrType.LONG))
            return literal instanceof Number n && n.longValue() >= -128 && n.longValue() <= 127;
        return false;
    }

    static Map<Integer, Integer> useCounts(Mir.Function fn) {
        var counts = new HashMap<Integer, Integer>();
        for (var b : fn.blocks) {
            for (var p : b.phis) for (var v : p.incomingByBlock().values()) counts.merge(v.id(), 1, Integer::sum);
            for (var i : b.instructions) for (var v : IrVerifier.operandsOf(i)) counts.merge(v.id(), 1, Integer::sum);
            var v = switch (b.terminator) {
                case Mir.ReturnTerm r -> r.value(); case Mir.ThrowTerm t -> t.exception();
                case Mir.BranchTerm t -> t.condition(); case Mir.SwitchTerm t -> t.selector(); default -> null;
            };
            if (v != null) counts.merge(v.id(), 1, Integer::sum);
        }
        return counts;
    }
}
