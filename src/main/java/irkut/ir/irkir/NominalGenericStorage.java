package irkut.ir.irkir;

import irkut.semantic.GenericTypes;
import irkut.semantic.SemanticAnalyzer;
import java.util.*;

public final class NominalGenericStorage {
    private NominalGenericStorage() {}
    public static final String FACTORY = "$irk$nominal$new", ERASED = "$irk$nominal$erased", READ = "$irk$nominal$read$", PAYLOAD = "$irk$nominal$value$", TAG = "$irk$nominal$tag", UPDATER = "$irk$nominal$updater";
    public record Plan(Hir.ClassDecl holder, SemanticAnalyzer.FieldSymbol field, Hir.ClassDecl nominal,
                       List<IrType> types, List<Integer> parameterForField, List<SemanticAnalyzer.FieldSymbol> components) {
        public String descriptor() { return "(" + types.stream().map(IrType::descriptor).reduce("", String::concat) + ")"; }
    }
    private record Site(Mir.Block block, Mir.NewObjectInstr holder, Mir.NewObjectInstr nominal, Mir.ConvertInstr cast, List<Mir.Value> arguments) {}
    private record Shape(GenericClassScalarization.Model holder, GenericClassScalarization.Model nominal, List<IrType> types) {}

    public static Map<String, Plan> run(Mir.Module module, Hir.Module hir, String profile, Set<String> occupied) {
        var functions = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, Mir.Function>();
        for (var fn : module.functions()) if (fn.hirSource != null && fn.hirSource.symbol() != null) functions.put(fn.hirSource.symbol(), fn);
        var holders = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, GenericClassScalarization.Model>();
        var nominals = new IdentityHashMap<SemanticAnalyzer.FunctionSymbol, GenericClassScalarization.Model>();
        for (var cls : hir.classes()) {
            var model = GenericClassScalarization.inspect(cls, functions, false, true);
            if (model == null || !cls.symbol().bridges.isEmpty() || !cls.symbol().lambdas.isEmpty()) continue;
            var ctor = cls.symbol().constructors.getFirst();
            if (cls.symbol().syntax.valueType || cls.symbol().syntax.denseType) {
                if (!eligibleNominal(model)) continue;
                nominals.put(ctor, model);
                continue;
            }
            if (occupied.contains(cls.name()) || cls.typeParameters().size() != 1 || model.fields().size() != 1 || ctor.parameters.size() != 1
                || cls.symbol().methods.keySet().stream().anyMatch(n -> n.startsWith("$irk$nominal$"))) continue;
            var field = model.fields().getFirst();
            if (!field.publicAccess || !field.property || field.mutable || field.type != SemanticAnalyzer.Type.OBJECT
                || !field.syntax.declaredType.equals(cls.typeParameters().getFirst()) || !ctor.syntax.parameters.getFirst().typeName.equals(field.syntax.declaredType)
                || model.parameterForField().getFirst() != 0 || !ctor.syntax.parameters.getFirst().annotations.isEmpty()) continue;
            boolean valid = true;
            for (var m : cls.methods()) {
                if (m.symbol() == ctor) continue;
                if (m.symbol() == null && m.name().equals("$property$get$" + field.name)) continue;
                if (m.symbol() != null && model.projections().containsKey(m.symbol()) && m.symbol().returnType == SemanticAnalyzer.Type.OBJECT
                    && field.syntax.declaredType.equals(m.symbol().syntax.declaredReturnType)) continue;
                valid = false; break;
            }
            if (valid) holders.put(ctor, model);
        }
        var sites = new LinkedHashMap<Shape, List<Site>>();
        for (var fn : module.functions()) {
            if (!fn.exceptionEdges.isEmpty()) continue;
            var counts = GenericClassStorage.useCounts(fn);
            for (var block : fn.blocks) {
                var defs = new HashMap<Integer, Mir.Instr>();
                for (var ins : block.instructions) {
                    if (ins instanceof Mir.NewObjectInstr n && n.rawNewObj() != null && holders.containsKey(n.rawNewObj().target)
                        && n.rawNewObj().genericType != null && n.arguments().size() == 1 && validInvocation(n, 1)) {
                        var ref = GenericTypes.parse(n.rawNewObj().genericType);
                        var arg = n.arguments().getFirst();
                        if (ref != null && !ref.nullable() && ref.args().size() == 1 && !ref.args().getFirst().nullable() && ref.args().getFirst().args().isEmpty()
                            && defs.get(arg.id()) instanceof Mir.ConvertInstr cast && !cast.numericCast() && cast.targetType().equals(IrType.OBJECT)
                            && counts.getOrDefault(arg.id(), 0) == 1 && counts.getOrDefault(cast.source().id(), 0) == 1
                            && defs.get(cast.source().id()) instanceof Mir.NewObjectInstr value && value.rawNewObj() != null && nominals.containsKey(value.rawNewObj().target)) {
                            var model = nominals.get(value.rawNewObj().target);
                            int size = model.fields().size();
                            if (ref.args().getFirst().name().equals(model.declaration().name()) && value.className().equals(model.declaration().name())
                                && cast.source().type().equals(value.result().type()) && !value.result().type().nullable() && validInvocation(value, size)) {
                                var args = new ArrayList<Mir.Value>();
                                boolean valid = true;
                                for (int p = 0; p < size; p++) {
                                    var actual = value.arguments().get(value.rawNewObj().invocation.argumentForParameter(p));
                                    var formal = IrType.fromSemantic(value.rawNewObj().target.parameters.get(p), null);
                                    if (!formal.isPrimitive() || !formal.equals(actual.type())) { valid = false; break; }
                                    args.add(actual);
                                }
                                for (int f = 0; valid && f < size; f++) if (!args.get(model.parameterForField().get(f)).type().equals(IrType.fromSemantic(model.fields().get(f).type, model.fields().get(f).className))) valid = false;
                                if (valid) {
                                    var shape = new Shape(holders.get(n.rawNewObj().target), model, args.stream().map(Mir.Value::type).toList());
                                    sites.computeIfAbsent(shape, k -> new ArrayList<>()).add(new Site(block, n, value, cast, List.copyOf(args)));
                                }
                            }
                        }
                    }
                    if (ins.result() != null) defs.put(ins.result().id(), ins);
                }
            }
        }
        var plans = new LinkedHashMap<String, Plan>();
        var fields = new IdentityHashMap<SemanticAnalyzer.FieldSymbol, Plan>();
        var removed = Collections.newSetFromMap(new IdentityHashMap<Mir.Instr, Boolean>());
        for (var e : sites.entrySet().stream().sorted(Comparator.<Map.Entry<Shape,List<Site>>>comparingInt(x -> x.getValue().size()).reversed().thenComparing(x -> x.getKey().nominal().declaration().internalName())).toList()) {
            var shape = e.getKey(); var holder = shape.holder().declaration(); var nominal = shape.nominal().declaration();
            if (plans.containsKey(holder.name())) continue;
            var plan = new Plan(holder, shape.holder().fields().getFirst(), nominal, shape.types(), shape.nominal().parameterForField(), shape.nominal().fields());
            plans.put(holder.name(), plan); fields.put(plan.field(), plan);
            for (var s : e.getValue()) {
                int index = s.block().instructions.indexOf(s.holder());
                s.block().instructions.set(index, new Mir.CallInstr(s.holder().line(), s.holder().result(), holder.internalName(), FACTORY, null, s.arguments(), false, null, null, null, null));
                removed.add(s.nominal()); removed.add(s.cast());
            }
        }
        if (plans.isEmpty()) return Map.of();
        for (var fn : module.functions()) {
            var counts = GenericClassStorage.useCounts(fn);
            for (var block : fn.blocks) {
                block.instructions.removeIf(removed::contains);
                for (int i = 0; i < block.instructions.size(); i++) {
                    if (!(block.instructions.get(i) instanceof Mir.FieldLoadInstr load) || load.isStatic() || load.javaField() != null || load.receiver() == null) continue;
                    var plan = fields.get(load.fieldSymbol());
                    if (plan == null && load.fieldSymbol() == null && fn.ownerClass != null) {
                        var own = plans.get(fn.ownerClass);
                        if (own != null && fn.name.equals("$property$get$" + own.field().name) && load.fieldName().equals("$irk$prop$" + own.field().name)) plan = own;
                    }
                    if (plan == null) continue;
                    if (plan.holder().name().equals(fn.ownerClass) && load.result().type().equals(IrType.OBJECT)) {
                        block.instructions.set(i, new Mir.CallInstr(load.line(), load.result(), plan.holder().internalName(), ERASED, load.receiver(), List.of(), true, null, null, null, null));
                    } else if (fn.exceptionEdges.isEmpty() && i + 1 < block.instructions.size() && counts.getOrDefault(load.result().id(), 0) == 1
                        && load.result().type().equals(IrType.ofObject(plan.nominal().name(), false))
                        && block.instructions.get(i+1) instanceof Mir.FieldLoadInstr projection && !projection.isStatic() && projection.javaField() == null
                        && load.result().equals(projection.receiver())) {
                        int component = plan.components().indexOf(projection.fieldSymbol());
                        if (component < 0 || !projection.result().type().equals(plan.types().get(plan.parameterForField().get(component)))) continue;
                        block.instructions.set(i+1, new Mir.CallInstr(projection.line(), projection.result(), plan.holder().internalName(), READ+component, load.receiver(), List.of(), true, null, null, null, null));
                        block.instructions.remove(i--);
                    }
                }
            }
            fn.summaryEffects = EffectSummary.summarize(fn, profile);
        }
        return Map.copyOf(plans);
    }
    static boolean eligibleNominal(GenericClassScalarization.Model model) {
        var cls = model.declaration(); var ctor = cls.symbol().constructors.getFirst();
        return (cls.symbol().syntax.valueType || cls.symbol().syntax.denseType) && ctor.publicAccess && cls.typeParameters().isEmpty()
            && model.fields().size() <= 8 && ctor.parameters.size() == model.fields().size() && bijection(model.parameterForField(), ctor.parameters.size())
            && model.fields().stream().allMatch(f -> f.publicAccess && f.property && IrType.fromSemantic(f.type, f.className).isPrimitive());
    }
    static boolean bijection(List<Integer> indices, int size) { return indices.size() == size && new HashSet<>(indices).size() == size && indices.stream().allMatch(i -> i >= 0 && i < size); }
    static boolean validInvocation(Mir.NewObjectInstr n, int size) {
        var p = n.rawNewObj().invocation;
        if (p == null || p.hasOmissions() || p.target() != n.rawNewObj().target || n.arguments().size() != size) return false;
        var indices = new ArrayList<Integer>(); for(int i=0;i<size;i++) indices.add(p.argumentForParameter(i));
        return bijection(indices,size);
    }
    public static String dump(Map<String,Plan> plans) {
        if(plans.isEmpty()) return "";
        var out = new StringBuilder("=== Nominal generic storage (experimental JVM layout) ===\n");
        plans.values().stream().sorted(Comparator.comparing(p -> p.holder().internalName())).forEach(p -> out.append("  ").append(p.holder().internalName()).append(" nominal=").append(p.nominal().internalName()).append(" payload=").append(p.descriptor()).append(" erased=lazy-CAS\n"));
        return out.toString();
    }
}
