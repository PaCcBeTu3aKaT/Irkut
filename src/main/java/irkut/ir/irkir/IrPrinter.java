package irkut.ir.irkir;

import java.util.stream.Collectors;

/**
 * Текстовый форматировщик уровней ИРК-IR для CLI-флага --dump-ir=hir|mir|lir.
 */
public final class IrPrinter {
    private IrPrinter() {}

    public static String dumpHir(Hir.Module module) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== ИРК-IR: HIR (module=").append(module.moduleName().isEmpty() ? "<default>" : module.moduleName())
          .append(", source=").append(module.sourceFile()).append(") ===\n");
        for (Hir.ClassDecl cls : module.classes()) {
            sb.append("class ").append(cls.name()).append(" (layout=").append(cls.layoutHint()).append(") {\n");
            for (Hir.FieldDecl f : cls.fields()) {
                sb.append("  field ").append(f.name()).append(": ").append(f.type()).append("\n");
            }
            for (Hir.Function m : cls.methods()) {
                dumpHirFunction(sb, m, "  ");
            }
            sb.append("}\n");
        }
        for (Hir.Function fn : module.topLevelFunctions()) {
            dumpHirFunction(sb, fn, "");
        }
        if (!module.topLevelStatements().isEmpty()) {
            sb.append("fn <entry>() -> void {\n");
            for (Hir.Stmt s : module.topLevelStatements()) {
                dumpHirStmt(sb, s, "  ");
            }
            sb.append("}\n");
        }
        return sb.toString();
    }

    private static void dumpHirFunction(StringBuilder sb, Hir.Function fn, String indent) {
        String params = fn.parameters().stream()
            .map(p -> p.name() + ": " + p.type())
            .collect(Collectors.joining(", "));
        sb.append(indent).append("fn ").append(fn.name()).append("(").append(params).append(") -> ").append(fn.returnType())
          .append(" [@exec=").append(fn.executionHint()).append(", @layout=").append(fn.layoutHint()).append("] {\n");
        if(fn.symbol()!=null&&fn.symbol().syntax.nativeSpec!=null){
            sb.append(indent).append("  native ").append(fn.symbol().syntax.nativeSpec).append("\n");
        }else if (fn.expressionBody() != null) {
            sb.append(indent).append("  return ").append(fn.expressionBody()).append("\n");
        } else {
            for (Hir.Stmt s : fn.body()) {
                dumpHirStmt(sb, s, indent + "  ");
            }
        }
        sb.append(indent).append("}\n");
    }

    private static void dumpHirStmt(StringBuilder sb, Hir.Stmt s, String indent) {
        sb.append(indent).append("[L").append(s.line()).append("] ").append(s).append("\n");
    }

    public static String dumpMir(Mir.Module module) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== ИРК-IR: MIR (SSA, module=").append(module.moduleName().isEmpty() ? "<default>" : module.moduleName())
          .append(", source=").append(module.sourceFile()).append(") ===\n");
        for (Mir.Function fn : module.functions()) {
            String params = fn.parameters.stream().map(Mir.Value::toString).collect(Collectors.joining(", "));
            sb.append("fn ").append(fn.ownerClass != null ? fn.ownerClass + "." : "").append(fn.name)
              .append("(").append(params).append(") -> ").append(fn.returnType)
              .append(" effects=").append(fn.summaryEffects).append(" {\n");
            if(fn.regionAnalysis!=null){
                sb.append("  ; region-summary ").append(fn.regionAnalysis.summary()).append("\n");
                if(!fn.regionAnalysis.escape().isEmpty())sb.append("  ; escape-before-opt ").append(new java.util.TreeMap<>(fn.regionAnalysis.escape())).append("\n");
            }
            LoopMemoryDependence.append(sb,fn);
            for (Mir.Block b : fn.blocks) {
                int idom = fn.dominatorTree != null ? fn.dominatorTree.immediateDominator(b.id) : -1;
                int depth = fn.loopTree != null ? fn.loopTree.loopDepthOf(b.id) : 0;
                sb.append("  bb").append(b.id).append(" (").append(b.label)
                  .append(", preds=").append(b.predecessors)
                  .append(", idom=bb").append(idom)
                  .append(", loopDepth=").append(depth).append("):\n");
                for (Mir.Phi phi : b.phis) {
                    sb.append("    ").append(phi.result()).append(" = phi ").append(phi.variableName())
                      .append(" ").append(phi.incomingByBlock()).append("\n");
                }
                for (Mir.Instr instr : b.instructions) {
                    sb.append("    [L").append(instr.line()).append("] ");
                    if (instr.result() != null) sb.append(instr.result()).append(" = ");
                    sb.append(instr).append("\n");
                }
                if (b.terminator != null) {
                    sb.append("    [L").append(b.terminator.line()).append("] term ").append(b.terminator).append("\n");
                }
            }
            sb.append("}\n");
        }
        return sb.toString();
    }

    public static String dumpLir(JvmLir.Module module) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== ИРК-IR: JVM-LIR (LinearScan Slots, source=").append(module.sourceFile()).append(") ===\n");
        for (JvmLir.Function fn : module.functions()) {
            sb.append("fn ").append(fn.ownerClass() != null ? fn.ownerClass() + "." : "").append(fn.name())
              .append(fn.descriptor()).append(" -> ").append(fn.returnType()).append(" (maxLocals=").append(fn.maxLocals()).append(") {\n");
            for (JvmLir.LiveInterval iv : fn.intervals()) {
                sb.append("  ; interval %v").append(iv.valueId()).append(":").append(iv.type())
                  .append(" [").append(iv.startPos()).append("..").append(iv.endPos()).append("] -> slot ")
                  .append(iv.assignedSlot()).append("\n");
            }
            for (JvmLir.LirInstr instr : fn.instructions()) {
                if (instr instanceof JvmLir.LabelMark lm) {
                    sb.append("  ").append(lm.label()).append(":\n");
                } else {
                    sb.append("    ").append(instr).append("\n");
                }
            }
            sb.append("}\n");
        }
        return sb.toString();
    }
}
