package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.source.DiagnosticException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;

public final class TailContract {
    private TailContract() {}
    public static void verify(Ast.Program program,Mir.Module module,Path source) {
        var declarations=new ArrayList<Ast.Function>();
        for(var s:program.statements()) {
            if(s instanceof Ast.Function f&&f.tailRequired)declarations.add(f);
            if(s instanceof Ast.Klass k)for(var f:k.methods)if(f.tailRequired)declarations.add(f);
        }
        if(declarations.isEmpty())return;
        var primary=new IdentityHashMap<Ast.Function,Mir.Function>();
        for(var fn:module.functions())if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.name.equals(fn.hirSource.symbol().syntax.name))
            primary.put(fn.hirSource.symbol().syntax,fn);
        var helpers=new java.util.HashMap<String,Mir.Function>();
        var bridges=new IdentityHashMap<Ast.Function,Mir.Function>();
        for(var fn:module.functions()) {
            if(fn.hirSource==null&&fn.isStatic&&fn.name.startsWith("$irk$tail$"))helpers.put(fn.name,fn);
            else if(fn.hirSource!=null&&fn.hirSource.symbol()!=null&&fn.name.equals(fn.hirSource.symbol().defaultName()))bridges.put(fn.hirSource.symbol().syntax,fn);
        }
        for(var declaration:declarations) {
            var fn=primary.get(declaration);
            if(fn!=null&&fn.blocks.stream().anyMatch(b->b.label.equals("tail.preheader")||b.label.equals("mutual.preheader"))&&!recursive(fn,primary,bridges,helpers))continue;
            var t=declaration.token;
            throw new DiagnosticException("ИРК-TCO-0001",declaration.sourceFile==null?source.toString():declaration.sourceFile,
                t.startByte(),t.endByte(),t.line(),t.column(),t.endLine(),t.endColumn(),
                "Не удалось гарантировать хвостовую оптимизацию функции «"+declaration.name+"»: рекурсия отсутствует, не является хвостовой, не поддерживается или TCO отключена");
        }
    }
    private static boolean validDefaultBridge(Mir.Function target,Mir.Function bridge,int masks) {
        if(bridge==null||bridge.isStatic!=target.isStatic||!java.util.Objects.equals(bridge.ownerClass,target.ownerClass)
            ||!bridge.returnType.equals(target.returnType)||bridge.parameters.size()!=target.parameters.size()+masks)return false;
        for(int i=0;i<target.parameters.size();i++)if(!bridge.parameters.get(i).type().equals(target.parameters.get(i).type()))return false;
        for(int i=target.parameters.size();i<bridge.parameters.size();i++)if(!bridge.parameters.get(i).type().equals(IrType.INT))return false;
        return true;
    }
    private static boolean recursive(Mir.Function root,IdentityHashMap<Ast.Function,Mir.Function> primary,IdentityHashMap<Ast.Function,Mir.Function> bridges,java.util.Map<String,Mir.Function> helpers) {
        var seen=new HashSet<Mir.Function>();var queue=new ArrayDeque<Mir.Function>();queue.add(root);
        while(!queue.isEmpty()) {
            var fn=queue.removeFirst();if(!seen.add(fn))continue;
            for(var b:fn.blocks) {
                if(fn.dominatorTree!=null&&!fn.dominatorTree.isReachable(b.id))continue;
                for(var i:b.instructions)if(i instanceof Mir.CallInstr c) {
                    Mir.Function target=null;
                    if(c.irkutTarget()!=null) {
                        var syntax=c.irkutTarget().syntax;
                        target=primary.get(syntax);
                        if(c.invocationPlan()!=null&&c.invocationPlan().hasOmissions()) {
                            var bridge=bridges.get(syntax);
                            if(target!=null&&!validDefaultBridge(target,bridge,c.irkutTarget().maskCount()))return true;
                            if(bridge!=null)queue.add(bridge);
                        }
                    } else if(c.receiver()==null&&!c.isVirtual()&&c.targetName().startsWith("$irk$tail$")) {
                        target=helpers.get(c.targetName());
                        if(target==null||!target.parameters.stream().map(v->v.type()).toList().equals(c.arguments().stream().map(v->v.type()).toList())||!target.returnType.equals(c.result()==null?IrType.VOID:c.result().type()))return true;
                    }
                    if(target==root)return true;if(target!=null)queue.add(target);
                }
            }
        }
        return false;
    }
}
