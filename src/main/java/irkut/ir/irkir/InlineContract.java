package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.source.DiagnosticException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;

public final class InlineContract {
    private InlineContract() {}

    public static Mir.Module apply(Ast.Program program,Mir.Module module,Path source,boolean enabled) {
        var declarations=new ArrayList<Ast.Function>();
        for(var statement:program.statements())if(statement instanceof Ast.Function f&&f.inlineRequired)declarations.add(f);
        if(declarations.isEmpty())return module;
        var primary=new IdentityHashMap<Ast.Function,Mir.Function>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.name.equals(fn.hirSource.symbol().syntax.name))
            primary.put(fn.hirSource.symbol().syntax,fn);
        for(var declaration:declarations) {
            if(!enabled)throw failure(declaration,source,"инлайнинг MIR отключён");
            var fn=primary.get(declaration);
            if(fn==null||!ScalarCfgInlining.explicitEligible(fn))
                throw failure(declaration,source,"тело, сигнатура или бюджет функции не удовлетворяют скалярному контракту");
        }
        var rewritten=ScalarCfgInlining.runExplicit(module);
        for(var fn:rewritten.functions())for(var block:fn.blocks) {
            if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(block.id))continue;
            for(var instruction:block.instructions)if(instruction instanceof Mir.CallInstr call&&call.irkutTarget()!=null&&call.irkutTarget().syntax.inlineRequired)
                throw failure(call.irkutTarget().syntax,source,"не удалось встроить прямой вызов в «"+fn.name+"» (строка "+call.line()+"): контекст или бюджет не поддерживается");
        }
        IrVerifier.verifyOrThrow(rewritten);
        return rewritten;
    }

    private static DiagnosticException failure(Ast.Function declaration,Path source,String reason) {
        var t=declaration.token;
        return new DiagnosticException("ИРК-INLINE-0001",declaration.sourceFile==null?source.toString():declaration.sourceFile,
            t.startByte(),t.endByte(),t.line(),t.column(),t.endLine(),t.endColumn(),
            "Не удалось гарантировать встраивание функции «"+declaration.name+"»: "+reason);
    }
}
