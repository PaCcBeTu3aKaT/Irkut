package irkut.ir.irkir;

final class PrimitiveListSpecialization {
    private PrimitiveListSpecialization() {}
    private static final String OWNER = "иркут/коллекции/Список";

    static void run(Mir.Module module) {
        for (var fn : module.functions()) for (var block : fn.blocks) {
            for (int i = 0; i < block.instructions.size(); i++) {
                if (block.instructions.get(i) instanceof Mir.CallInstr call) {
                    var specialized = specialize(call);
                    if (specialized != null) block.instructions.set(i, specialized);
                }
            }
        }
    }

    private static Mir.CallInstr specialize(Mir.CallInstr call) {
        var method = call.javaMethod();
        var raw = call.rawMethodCall();
        if (method == null || raw == null || raw.safe || method.isStatic() || !OWNER.equals(method.owner()) || call.receiver() == null)
            return null;
        int kind = PrimitiveCollectionTypes.kind(raw.object.genericType, "Список");
        if (kind == 0) return null;
        var type = PrimitiveCollectionTypes.type(kind);
        String name = method.name(), descriptor = method.descriptor();
        var arguments = call.arguments();
        int index = -1, value = -1;
        IrType result;
        switch (name) {
            case "добавить" -> { if (!descriptor.equals("(Ljava/lang/Object;)V")) return null; value = 0; result = IrType.VOID; }
            case "содержит" -> { if (!descriptor.equals("(Ljava/lang/Object;)Z")) return null; value = 0; result = IrType.BOOL; }
            case "установить" -> { if (!descriptor.equals("(ILjava/lang/Object;)V")) return null; index = 0; value = 1; result = IrType.VOID; }
            case "получить", "удалить", "удалить_по_индексу" -> { if (!descriptor.equals("(I)Ljava/lang/Object;")) return null; index = 0; result = type; }
            default -> { return null; }
        }
        if (arguments.size() != (index >= 0 ? 1 : 0) + (value >= 0 ? 1 : 0)) return null;
        if (index >= 0 && !arguments.get(index).type().equals(IrType.INT)) return null;
        if (value >= 0 && !arguments.get(value).type().equals(type)) return null;
        if (!(call.result() == null ? IrType.VOID : call.result().type()).equals(result)) return null;
        if (name.equals("удалить_по_индексу")) name = "удалить";
        return new Mir.CallInstr(call.line(), call.result(), OWNER, name + "_" + MemoryIterationPlan.suffix(type),
            call.receiver(), arguments, true, null, null, null, null, null);
    }
}
