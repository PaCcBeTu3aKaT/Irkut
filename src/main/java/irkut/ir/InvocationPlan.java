package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class InvocationPlan {
    public record BoundArgument(Ast.Expr expression, int parameterIndex,
                                SemanticAnalyzer.Symbol temporary) {}

    private final SemanticAnalyzer.FunctionSymbol target;
    private final List<BoundArgument> supplied;
    private final int[] sourceForParameter;
    private final int[] omissionMasks;
    private final boolean hasOmissions;

    public InvocationPlan(SemanticAnalyzer.FunctionSymbol target, List<Ast.Argument> arguments,
                          int[] parameterForArgument, List<SemanticAnalyzer.Symbol> temporaries) {
        this.target = target;
        if (arguments.size() != parameterForArgument.length || arguments.size() != temporaries.size())
            throw new IllegalArgumentException("Несогласованный план вызова");
        sourceForParameter = new int[target.parameters.size()];
        Arrays.fill(sourceForParameter, -1);
        List<BoundArgument> actual = new ArrayList<>();
        for (int i = 0; i < arguments.size(); i++) {
            int parameter = parameterForArgument[i];
            if (sourceForParameter[parameter] >= 0) throw new IllegalArgumentException("Повторный параметр");
            sourceForParameter[parameter] = i;
            actual.add(new BoundArgument(arguments.get(i).value(), parameter, temporaries.get(i)));
        }
        supplied = List.copyOf(actual);
        omissionMasks = new int[target.maskCount()];
        boolean omitted = false;
        for (int i = 0; i < sourceForParameter.length; i++) {
            if (sourceForParameter[i] == -1) {
                omissionMasks[i / 32] |= 1 << (i % 32);
                omitted = true;
            }
        }
        hasOmissions = omitted;
    }

    public SemanticAnalyzer.FunctionSymbol target() { return target; }
    public List<BoundArgument> supplied() { return supplied; }
    public int argumentForParameter(int parameterIndex) { return sourceForParameter[parameterIndex]; }
    public boolean hasOmissions() { return hasOmissions; }
    public int[] masks() { return omissionMasks.clone(); }
}
