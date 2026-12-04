package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.List;
import java.util.Set;

/**
 * A conservative effect lattice for JVM expressions. This is deliberately
 * stricter than source-level "purity": only TOTAL scalar operations may be
 * removed, reordered or duplicated by the optimizer. Unknown Java calls,
 * user methods, object identity, overflow-sensitive conversions and heap
 * accesses are never assumed total.
 *
 * Value: TOTAL < MAY_THROW < OBSERVABLE.
 */
public final class EffectIr {
    private EffectIr() {}
    public enum Effect { TOTAL, MAY_THROW, OBSERVABLE;
        public Effect join(Effect other) {return ordinal() >= other.ordinal() ? this : other;}
    }
    private static boolean scalar(Type type) {
        return type==Type.BYTE||type==Type.SHORT||type==Type.CHAR||
               type==Type.INT||type==Type.LONG||type==Type.FLOAT||type==Type.DOUBLE||type==Type.BOOL;
    }
    private static boolean local(Ast.Name name,Set<Symbol> only) {
        return name.field==null && name.symbol!=null && scalar(name.type) && name.type==name.symbol.type &&
            !name.symbol.mutableCapture && !name.symbol.narrowedFromNullable &&
            name.symbol.flowSource==null && (only==null || only.contains(name.symbol));
    }
    /** A total expression may be folded or inlined without observable side effects. */
    public static Effect classify(Ast.Expr e) {return classify(e,null);}
    public static Effect classify(Ast.Expr e,Set<Symbol> permittedLocals) {
        if(e==null)return Effect.TOTAL;
        if(e instanceof Ast.Literal lit)return scalar(e.type) && lit.value!=null?Effect.TOTAL:Effect.OBSERVABLE;
        if(e instanceof Ast.Name name)return local(name,permittedLocals)?Effect.TOTAL:Effect.OBSERVABLE;
        if(e instanceof Ast.Unary unary) {
            Effect child=classify(unary.value,permittedLocals);
            if(!scalar(e.type)||!List.of("+","-","!","не","~").contains(unary.operator))return Effect.OBSERVABLE;
            return child;
        }
        if(e instanceof Ast.Binary binary) {
            Effect a=classify(binary.left,permittedLocals);
            Effect b=classify(binary.right,permittedLocals);
            if(!scalar(e.type)||!scalar(binary.left.type)||!scalar(binary.right.type))return Effect.OBSERVABLE;
            // JVM integral division and remainder can throw; also avoid folding
            // arithmetic of uncertain language-specific coercion rules.
            if(binary.operator.equals("//")||binary.operator.equals("%"))
                return a.join(b).join(Effect.MAY_THROW);
            if(binary.operator.equals("/"))
                return (e.type==Type.FLOAT||e.type==Type.DOUBLE)?a.join(b):a.join(b).join(Effect.MAY_THROW);
            if(!List.of("+","-","*","|","&","^","<<",">>",">>>","<","<=",">",">=","==","!=","и","или","&&","||")
                    .contains(binary.operator))return Effect.OBSERVABLE;
            return a.join(b);
        }
        // Calls, allocations, Java interop, property access, strings and lambdas
        // require their own proof of safety: do not infer it from their arguments.
        return Effect.OBSERVABLE;
    }
    public static boolean total(Ast.Expr expr) {return classify(expr)==Effect.TOTAL;}
    public static boolean total(Ast.Expr expr,Set<Symbol> locals) {
        return classify(expr,locals)==Effect.TOTAL;
    }
}
