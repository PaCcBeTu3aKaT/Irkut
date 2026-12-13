package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MultiGenericClassStorage {
    private MultiGenericClassStorage() {}
    public static final String FACTORY = "$irk$storage$new$multi";
    public record Plan(Hir.ClassDecl declaration, List<SemanticAnalyzer.FieldSymbol> fields, List<IrType> types, List<List<IrType>> shapes) {
        public boolean polymorphic() { return shapes.size() > 1; }
        public List<IrType> fieldTypes(int index) {
            return shapes.stream().map(s -> s.get(index)).filter(IrType::isPrimitive).distinct()
                .sorted(java.util.Comparator.comparing(IrType::descriptor)).toList();
        }
        public static String descriptor(List<IrType> shape) { return "(" + shape.stream().map(IrType::descriptor).collect(java.util.stream.Collectors.joining()) + ")"; }
        public String descriptor() { return "(" + types.stream().map(IrType::descriptor).collect(java.util.stream.Collectors.joining()) + ")"; }
    }
    private record Member(Plan plan, int index) {}
    private record Candidate(Mir.Function function, Mir.Block block, Mir.NewObjectInstr allocation, List<Mir.Value> arguments, List<Mir.ConvertInstr> boxes, List<IrType> types) {}
    public static String member(String name, int index) { return name + "$" + index; }
    static boolean factoryCall(Mir.CallInstr call) {
        return call.receiver() == null && !call.isVirtual() && call.irkutTarget() == null && call.javaMethod() == null
            && call.rawCall() == null && call.rawMethodCall() == null && FACTORY.equals(call.targetName())
            && call.arguments().size() >= 2 && call.arguments().stream().anyMatch(a -> a.type().isPrimitive())
            && call.result() != null && call.result().type().isReference();
    }
    public static Map<String, Plan> run(Mir.Module module, Hir.Module hir, String profile, boolean costModel, boolean polymorphic, boolean extended) {
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null) functions.put(fn.hirSource.symbol(), fn);
        var models = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, GenericClassScalarization.Model>();
        for (var cls : hir.classes()) {
            var model = GenericClassScalarization.inspect(cls, functions);
            if (model == null || model.fields().size() < 2 || model.fields().size() > (extended ? 8 : 4) || !cls.symbol().bridges.isEmpty() || !cls.symbol().lambdas.isEmpty()) continue;
            var ctor = cls.symbol().constructors.getFirst();
            if (ctor.parameters.size() != model.fields().size()) continue;
            boolean valid = true;
            var mappedParameters = new java.util.HashSet<Integer>();
            for (int i = 0; i < model.fields().size(); i++) {
                var f = model.fields().get(i); int parameter = model.parameterForField().get(i);
                if (parameter < 0 || parameter >= ctor.parameters.size() || !mappedParameters.add(parameter)) { valid = false; break; }
                var p = ctor.syntax.parameters.get(parameter);
                if ((!extended && parameter != i) || !f.property || !f.publicAccess || f.type != SemanticAnalyzer.Type.OBJECT
                    || (f.className != null && !f.className.equals("java.lang.Object")) || !cls.typeParameters().contains(f.syntax.declaredType)
                    || !p.typeName.equals(f.syntax.declaredType) || !p.annotations.isEmpty()) { valid = false; break; }
            }
            if (!valid || cls.symbol().methods.keySet().stream().anyMatch(n -> n.startsWith("$irk$storage$"))) continue;
            if (cls.methods().stream().anyMatch(m -> m.symbol() == null
                ? model.fields().stream().noneMatch(f -> m.name().equals("$property$get$" + f.name))
                : !model.projections().containsKey(m.symbol()) || m.symbol().returnType != SemanticAnalyzer.Type.OBJECT
                    || !m.symbol().syntax.declaredReturnType.equals(model.fields().get(model.projections().get(m.symbol())).syntax.declaredType))) continue;
            models.put(ctor, model);
        }
        var sites = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, List<Candidate>>();
        var allSites = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Integer>();
        for (var fn : module.functions()) {
            var definitions = new HashMap<Integer, Mir.Instr>(); var uses = GenericClassStorage.useCounts(fn);
            for (var block : fn.blocks) for (var ins : block.instructions) if (ins.result() != null) definitions.put(ins.result().id(), ins);
            for (var block : fn.blocks) for (int j = 0; j < block.instructions.size(); j++) {
                if (!(block.instructions.get(j) instanceof Mir.NewObjectInstr n) || n.rawNewObj() == null) continue;
                var raw = n.rawNewObj(); var model = models.get(raw.target);
                if (model == null) continue;
                allSites.merge(raw.target, 1, Integer::sum);
                if (raw.invocation == null || raw.invocation.hasOmissions() || raw.genericType == null || n.arguments().size() != model.fields().size()) continue;
                var ref = GenericTypes.parse(raw.genericType);
                var params = model.declaration().typeParameters();
                if (ref == null || ref.nullable() || ref.args().size() != params.size()) continue;
                var types = new ArrayList<IrType>(); var args = new ArrayList<Mir.Value>(); var boxes = new ArrayList<Mir.ConvertInstr>();
                boolean valid = true;
                var mappedArguments = new java.util.HashSet<Integer>();
                for (int i = 0; i < model.fields().size(); i++) {
                    int argument = raw.invocation.argumentForParameter(model.parameterForField().get(i));
                    if (argument < 0 || argument >= n.arguments().size() || !mappedArguments.add(argument)
                            || (!extended && argument != i)) { valid = false; break; }
                    var type = GenericClassScalarization.primitive(ref.args().get(params.indexOf(model.fields().get(i).syntax.declaredType)));
                    var arg = n.arguments().get(argument);
                    if (type == null) {
                        if (!arg.type().isReference()) { valid = false; break; }
                        types.add(IrType.OBJECT); args.add(arg);
                    } else {
                        if (!(definitions.get(arg.id()) instanceof Mir.ConvertInstr box) || box.numericCast() || !box.targetType().equals(IrType.OBJECT)
                            || !box.source().type().equals(type) || uses.getOrDefault(arg.id(), 0) != 1) { valid = false; break; }
                        if (costModel && GenericClassStorage.guaranteedCached(type, definitions.get(box.source().id()))) { valid = false; break; }
                        types.add(type); args.add(box.source()); boxes.add(box);
                    }
                }
                if (valid && !boxes.isEmpty()) sites.computeIfAbsent(raw.target, k -> new ArrayList<>()).add(new Candidate(fn, block, n, List.copyOf(args), List.copyOf(boxes), List.copyOf(types)));
            }
        }
        var removed = java.util.Collections.newSetFromMap(new IdentityHashMap<Mir.Instr, Boolean>());
        var plans = new LinkedHashMap<String, Plan>();
        var fields = new IdentityHashMap<SemanticAnalyzer.FieldSymbol, Member>();
        var projections = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Member>();
        for (var cls : hir.classes()) {
            if (cls.symbol().constructors.size() != 1) continue;
            var ctor = cls.symbol().constructors.getFirst(); var candidates = sites.get(ctor);
            if (candidates == null || candidates.isEmpty()) continue;
            var model = models.get(ctor); var counts = new LinkedHashMap<List<IrType>, Integer>();
            for (var c : candidates) counts.merge(c.types(), 1, Integer::sum);
            var shapes = counts.entrySet().stream().sorted(java.util.Comparator.<Map.Entry<List<IrType>, Integer>>comparingInt(Map.Entry::getValue).reversed().thenComparing(e -> Plan.descriptor(e.getKey()))).limit(polymorphic ? 8 : 1).map(Map.Entry::getKey).toList();
            var shape = shapes.getFirst();
            var plan = new Plan(cls, model.fields(), shape, shapes);
            if (costModel) {
                if (shapes.stream().mapToInt(counts::get).sum() != allSites.getOrDefault(ctor, 0).intValue()) continue;
                var reads = new ArrayList<java.util.Set<IrType>>();
                for (int i = 0; i < shape.size(); i++) reads.add(new java.util.HashSet<>());
                boolean reject = false;
                for (var fn : module.functions()) if (!cls.name().equals(fn.ownerClass)) for (var b : fn.blocks) for (var ins : b.instructions) {
                    int index = -1;
                    if (ins instanceof Mir.FieldLoadInstr l && l.receiver() != null && !l.isStatic() && l.javaField() == null) index = model.fields().indexOf(l.fieldSymbol());
                    else if (ins instanceof Mir.CallInstr c && c.receiver() != null && c.arguments().isEmpty() && c.javaMethod() == null && c.irkutTarget() != null) index = model.projections().getOrDefault(c.irkutTarget(), -1);
                    if (index >= 0 && !plan.fieldTypes(index).isEmpty() && ins.result() != null) {
                        if (plan.fieldTypes(index).contains(ins.result().type())) reads.get(index).add(ins.result().type()); else reject = true;
                    }
                }
                for (int i = 0; i < shape.size(); i++) if (!reads.get(i).containsAll(plan.fieldTypes(i))) reject = true;
                if (reject) continue;
            }
            plans.put(cls.name(), plan);
            for (int i = 0; i < shape.size(); i++) if (!plan.fieldTypes(i).isEmpty()) fields.put(plan.fields().get(i), new Member(plan, i));
            for (var entry : model.projections().entrySet()) if (!plan.fieldTypes(entry.getValue()).isEmpty()) projections.put(entry.getKey(), new Member(plan, entry.getValue()));
            for (var c : candidates) if (shapes.contains(c.types())) {
                var selected = c.types();
                var args = new ArrayList<Mir.Value>(); var prefix = new ArrayList<Mir.Instr>();
                for (int i = 0; i < selected.size(); i++) {
                    var value = c.arguments().get(i);
                    if (!value.type().equals(selected.get(i))) {
                        var widened = new Mir.Value(c.function().nextValueId++, selected.get(i), "$storage_arg");
                        prefix.add(new Mir.ConvertInstr(c.allocation().line(), widened, value, selected.get(i), false)); value = widened;
                    }
                    args.add(value);
                }
                int at = c.block().instructions.indexOf(c.allocation());
                c.block().instructions.set(at, new Mir.CallInstr(c.allocation().line(), c.allocation().result(), cls.internalName(), FACTORY, null, List.copyOf(args), false, null, null, null, null));
                c.block().instructions.addAll(at, prefix);
                removed.addAll(c.boxes());
            }
        }
        for (var fn : module.functions()) for (var block : fn.blocks) for (int i = 0; i < block.instructions.size(); i++) {
            var ins = block.instructions.get(i); Member m = null; Mir.Value receiver = null;
            if (ins instanceof Mir.FieldLoadInstr l && !l.isStatic() && l.javaField() == null && l.receiver() != null) {
                m = fields.get(l.fieldSymbol()); receiver = l.receiver();
                if (m == null && l.fieldSymbol() == null && fn.ownerClass != null) {
                    var plan = plans.get(fn.ownerClass);
                    if (plan != null) for (int f = 0; f < plan.fields().size(); f++) {
                        var name = plan.fields().get(f).name;
                        if (!plan.fieldTypes(f).isEmpty() && fn.name.equals("$property$get$" + name) && l.fieldName().equals("$irk$prop$" + name)) m = new Member(plan, f);
                    }
                }
            } else if (ins instanceof Mir.CallInstr c && c.receiver() != null && c.arguments().isEmpty() && c.javaMethod() == null && (c.invocationPlan() == null || !c.invocationPlan().hasOmissions())) {
                m = projections.get(c.irkutTarget()); receiver = c.receiver();
            }
            if (m == null || ins.result() == null) continue;
            String target = m.plan().fieldTypes(m.index()).contains(ins.result().type()) ? GenericClassStorage.READ : null;
            if (target == null && ins instanceof Mir.FieldLoadInstr && m.plan().declaration().name().equals(fn.ownerClass) && ins.result().type().equals(IrType.OBJECT)) target = GenericClassStorage.ERASED;
            if (target != null) block.instructions.set(i, new Mir.CallInstr(ins.line(), ins.result(), m.plan().declaration().internalName(), member(target, m.index()), receiver, List.of(), true, null, null, null, null));
        }
        if (!plans.isEmpty()) for (var fn : module.functions()) {
            for (var b : fn.blocks) b.instructions.removeIf(removed::contains);
            fn.summaryEffects = EffectSummary.summarize(fn, profile);
        }
        return Map.copyOf(plans);
    }
    public static String dump(Map<String, Plan> plans) {
        if (plans.isEmpty()) return "";
        var out = new StringBuilder("=== Multi-field generic storage (experimental JVM layout) ===\n");
        plans.values().stream().sorted(java.util.Comparator.comparing(p -> p.declaration().internalName())).forEach(p -> out.append("  ").append(p.declaration().internalName()).append(" shape=").append(p.descriptor()).append(p.polymorphic() ? " shapes=" + p.shapes().stream().map(Plan::descriptor).toList() : "").append('\n'));
        return out.toString();
    }
}
