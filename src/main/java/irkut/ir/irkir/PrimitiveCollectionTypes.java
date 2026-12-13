package irkut.ir.irkir;

import irkut.semantic.GenericTypes;

final class PrimitiveCollectionTypes {
    private PrimitiveCollectionTypes() {}

    static int kind(String signature, String collection) {
        return kind(signature, collection, false);
    }

    static int kind(String signature, String collection, boolean allowNullableElement) {
        if (signature == null) return 0;
        var ref = GenericTypes.parse(signature);
        if (!ref.collection() || !collection.equals(ref.shortName()) || ref.args().size() != 1) return 0;
        return elementKind(ref.args().getFirst(), allowNullableElement);
    }

    private static int elementKind(GenericTypes.Reference element, boolean allowNullableElement) {
        if ((!allowNullableElement && element.nullable()) || !element.args().isEmpty()) return 0;
        return switch (element.name()) {
            case "целое32" -> 1;
            case "целое64" -> 2;
            case "дробное64" -> 3;
            case "логическое" -> 4;
            case "дробное32" -> 5;
            case "байт" -> 6;
            case "целое16" -> 7;
            case "символ" -> 8;
            default -> 0;
        };
    }

    static int[] mapKinds(String signature) {
        if (signature == null) return null;
        var ref = GenericTypes.parse(signature);
        if (!ref.collection() || !ref.shortName().equals("Словарь") || ref.args().size() != 2) return null;
        int key = elementKind(ref.args().getFirst(), false), value = elementKind(ref.args().getLast(), false);
        return key == 0 || key == 3 || key == 5 || value == 0 ? null : new int[]{key, value};
    }

    static IrType type(int kind) {
        return switch (kind) {
            case 1 -> IrType.INT;
            case 2 -> IrType.LONG;
            case 3 -> IrType.DOUBLE;
            case 4 -> IrType.BOOL;
            case 5 -> IrType.FLOAT;
            case 6 -> IrType.BYTE;
            case 7 -> IrType.SHORT;
            case 8 -> IrType.CHAR;
            default -> IrType.OBJECT;
        };
    }
}
