package irkut.ir.irkir;

final class PrimitiveHashSpecialization {
    private PrimitiveHashSpecialization() {}
    private static final String MAP = "иркут/коллекции/Словарь", SET = "иркут/коллекции/Множество";

    static void run(Mir.Module module) {
        for (var fn : module.functions()) for (var block : fn.blocks) {
            for (int i = 0; i < block.instructions.size(); i++) {
                if (block.instructions.get(i) instanceof Mir.CallInstr call) {
                    var specialized = specialize(call);
                    if (specialized != null) block.instructions.set(i, specialized);
                }
            }
        }
        for (var fn : module.functions()) eliminateNullableBoxes(fn);
    }
    private static void eliminateNullableBoxes(Mir.Function fn) {
        var uses = new java.util.HashMap<Integer,Integer>();
        var nulls = new java.util.HashSet<Integer>();
        java.util.function.Consumer<Mir.Value> use = v -> { if (v != null) uses.merge(v.id(), 1, Integer::sum); };
        for (var block : fn.blocks) {
            for (var phi : block.phis) phi.incomingByBlock().values().forEach(use);
            for (var instr : block.instructions) {
                IrVerifier.operandsOf(instr).forEach(use);
                if (instr instanceof Mir.ConstInstr c && c.literal() == null) nulls.add(c.result().id());
            }
            switch (block.terminator) {
                case Mir.BranchTerm b -> use.accept(b.condition());
                case Mir.SwitchTerm s -> use.accept(s.selector());
                case Mir.ReturnTerm r -> use.accept(r.value());
                case Mir.ThrowTerm t -> use.accept(t.exception());
                default -> {}
            }
        }
        for (var block : fn.blocks) for (int i = 0; i < block.instructions.size(); i++) {
            if (!(block.instructions.get(i) instanceof Mir.CallInstr call) || call.result() == null ||
                    !MAP.equals(call.targetOwner()) || call.javaMethod() != null || call.rawMethodCall() != null ||
                    !call.result().type().nullable() ||
                    !(call.targetName().startsWith("найти_") || call.targetName().startsWith("удалить_"))) continue;
            int id = call.result().id(), count = uses.getOrDefault(id, 0), compare = -1;
            if (count > 1) continue;
            if (count == 1) {
                for (int j = i + 1; j < block.instructions.size(); j++) {
                    if (block.instructions.get(j) instanceof Mir.BinaryInstr b &&
                        (b.operator().equals("==") || b.operator().equals("!=")) && b.result().type().equals(IrType.BOOL) &&
                        ((b.left().id() == id && nulls.contains(b.right().id())) ||
                         (b.right().id() == id && nulls.contains(b.left().id())))) { compare = j; break; }
                }
                if (compare < 0) continue;
            }
            var present = new Mir.Value(fn.nextValueId++, IrType.BOOL, "$hash_present");
            block.instructions.set(i, new Mir.CallInstr(call.line(), present, MAP,
                    call.targetName() + "_присутствует", call.receiver(), call.arguments(), true, null, null, null, null, null));
            if (compare >= 0) {
                var b = (Mir.BinaryInstr)block.instructions.get(compare);
                block.instructions.set(compare, b.operator().equals("!=")
                    ? new Mir.CopyInstr(b.line(), b.result(), present)
                    : new Mir.UnaryInstr(b.line(), b.result(), "!", present));
            }
        }
    }
    private static Mir.CallInstr specialize(Mir.CallInstr call) {
        var method = call.javaMethod();
        var raw = call.rawMethodCall();
        if (method == null || raw == null || raw.safe || method.isStatic() || call.receiver() == null) return null;
        String owner = method.owner(), name = method.name(), descriptor = method.descriptor();
        var args = call.arguments();
        IrType key, result, value = null;
        String suffix;
        if (SET.equals(owner)) {
            int kind = PrimitiveCollectionTypes.kind(raw.object.genericType, "Множество");
            if (kind == 0 || !descriptor.equals("(Ljava/lang/Object;)Z") ||
                    !java.util.Set.of("добавить", "содержит", "удалить").contains(name)) return null;
            key = PrimitiveCollectionTypes.type(kind);
            suffix = MemoryIterationPlan.suffix(key);
            result = IrType.BOOL;
        } else if (MAP.equals(owner)) {
            int[] kinds = PrimitiveCollectionTypes.mapKinds(raw.object.genericType);
            if (kinds == null) return null;
            key = PrimitiveCollectionTypes.type(kinds[0]);
            IrType element = PrimitiveCollectionTypes.type(kinds[1]);
            suffix = MemoryIterationPlan.suffix(key) + "_" + MemoryIterationPlan.suffix(element);
            switch (name) {
                case "положить", "установить" -> {
                    if (!descriptor.equals("(Ljava/lang/Object;Ljava/lang/Object;)V")) return null;
                    name = "положить"; value = element; result = IrType.VOID;
                }
                case "содержит_ключ" -> {
                    if (!descriptor.equals("(Ljava/lang/Object;)Z")) return null;
                    suffix = MemoryIterationPlan.suffix(key); result = IrType.BOOL;
                }
                case "получить", "найти", "удалить" -> {
                    if (!descriptor.equals("(Ljava/lang/Object;)Ljava/lang/Object;")) return null;
                    result = name.equals("получить") ? element : element.asNullable();
                }
                default -> { return null; }
            }
        } else return null;
        if (args.size() != (value == null ? 1 : 2) || !args.getFirst().type().equals(key)
                || (value != null && !args.getLast().type().equals(value))) return null;
        if (!(call.result() == null ? IrType.VOID : call.result().type()).equals(result)) return null;
        return new Mir.CallInstr(call.line(), call.result(), owner, name + "_" + suffix,
                call.receiver(), args, true, null, null, null, null, null);
    }
}
