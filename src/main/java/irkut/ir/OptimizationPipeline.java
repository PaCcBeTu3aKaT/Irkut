package irkut.ir;

import irkut.ast.Ast;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compiler-internal optimization pipeline. The stages have immutable outputs
 * and can be switched off separately in optimizer tests. Frontend semantics,
 * source AST and the public JVM ABI remain independent of this pipeline.
 */
public final class OptimizationPipeline {
    private OptimizationPipeline() {}
    public enum Stage { CFG, LOCAL_VALUES, SSA, DEAD_STORES }
    public record Result(LocalFlowIr.Result flow, SsaIr.Result ssa,
                         TypedExpressionIr expressions, Set<Ast.Stmt> deadStores,
                         ControlFlowIr.Graph cfg, Map<Stage,Long> stageNanos) {}
    public static Result analyze(List<Ast.Stmt> statements) {
        return analyze(statements,EnumSet.allOf(Stage.class));
    }
    /** Test-only stage selection, used for isolating optimizer regressions. */
    public static Result analyze(List<Ast.Stmt> statements,EnumSet<Stage> enabled) {
        if(enabled.contains(Stage.SSA) && !enabled.contains(Stage.CFG))
            throw new IllegalArgumentException("SSA requires a control-flow graph");
        EnumMap<Stage,Long> elapsed=new EnumMap<>(Stage.class);
        long start=System.nanoTime();
        ControlFlowIr.Graph cfg=enabled.contains(Stage.CFG)?ControlFlowIr.build(statements):null;
        if(cfg!=null)elapsed.put(Stage.CFG,System.nanoTime()-start);
        start=System.nanoTime();
        LocalFlowIr.Result flow=enabled.contains(Stage.LOCAL_VALUES)?LocalFlowIr.analyze(statements):
            new LocalFlowIr.Result(Map.of(),List.of(),List.of(),0,0);
        if(enabled.contains(Stage.LOCAL_VALUES))elapsed.put(Stage.LOCAL_VALUES,System.nanoTime()-start);
        start=System.nanoTime();
        SsaIr.Result ssa=enabled.contains(Stage.SSA)?SsaIr.analyze(statements):
            new SsaIr.Result(List.of(),List.of(),List.of(),0,Map.of(),Map.of());
        if(enabled.contains(Stage.SSA))elapsed.put(Stage.SSA,System.nanoTime()-start);
        // Independent analyses may establish complementary local constants.
        Map<Ast.Name,LocalFlowIr.Constant> constants=new IdentityHashMap<>(flow.values());
        constants.putAll(ssa.constants());
        TypedExpressionIr expressions=new TypedExpressionIr(constants);
        start=System.nanoTime();
        Set<Ast.Stmt> dead=enabled.contains(Stage.DEAD_STORES)?
                LocalDeadStoreIr.analyze(statements).unusedStores():Set.of();
        if(enabled.contains(Stage.DEAD_STORES))elapsed.put(Stage.DEAD_STORES,System.nanoTime()-start);
        return new Result(flow,ssa,expressions,dead,cfg,Map.copyOf(elapsed));
    }
}
