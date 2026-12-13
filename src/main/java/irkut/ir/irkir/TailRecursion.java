package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

public final class TailRecursion {
    private TailRecursion() {}
    private record Tail(int index,List<Mir.Value> arguments,TailDefaultArguments.Prepared prepared) {}

    public static Mir.Module run(Mir.Module module,Hir.Module hir,boolean extended,boolean defaults,boolean computed,boolean rich,boolean genericOwners,boolean cfg,boolean protectedBody,boolean referenceDefaults,boolean localCalls,boolean transitiveCalls,boolean referenceCalls,boolean arrayWrites) {
        var leaves=localCalls?TailScalarCalls.analyze(module,transitiveCalls,referenceCalls&&referenceDefaults,arrayWrites):java.util.Set.<irkut.semantic.SemanticAnalyzer.FunctionSymbol>of();
        var owners=new java.util.IdentityHashMap<irkut.semantic.SemanticAnalyzer.FunctionSymbol,Hir.ClassDecl>();
        for(var cls:hir.classes())for(var method:cls.methods())if(method.symbol()!=null)owners.put(method.symbol(),cls);
        return new Mir.Module(module.moduleName(),module.sourceFile(),module.entryInternalName(),module.functions().stream().map(fn->rewrite(fn,owners.get(fn.hirSource==null?null:fn.hirSource.symbol()),extended,defaults,computed,rich,genericOwners,cfg,protectedBody,referenceDefaults,leaves)).toList());
    }

    static boolean ordinary(Mir.Function fn,boolean extended,boolean generic) {
        if(!extended)return ControlFlowRewrite.ordinary(fn);
        if(fn.hirSource==null||fn.hirSource.symbol()==null||fn.isConstructor)return false;
        var syntax=fn.hirSource.symbol().syntax;
        return fn.name.equals(syntax.name)&&syntax.nativeSpec==null&&syntax.annotations.isEmpty()
            &&(syntax.typeParameters.isEmpty()||generic&&fn.ownerClass==null&&syntax.typeBounds.isEmpty());
    }

    static boolean eligible(Mir.Function fn,Hir.ClassDecl owner,boolean extended,boolean genericOwners) {
        return eligible(fn,owner,extended,genericOwners,false);
    }

    static boolean eligible(Mir.Function fn,Hir.ClassDecl owner,boolean extended,boolean genericOwners,boolean protectedBody) {
        if(!ordinary(fn,extended,true)||(!protectedBody||!extended)&&!fn.exceptionEdges.isEmpty()||fn.entryBlockId!=0||fn.dominatorTree==null
            ||(!protectedBody||!extended)&&fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty())||fn.blocks.size()>256||fn.nextValueId>8192
            ||fn.parameters.isEmpty()||!fn.blocks.getFirst().phis.isEmpty()||!fn.blocks.getFirst().predecessors.isEmpty())return false;
        if(!extended)return fn.isStatic&&fn.ownerClass==null&&fn.parameters.stream().allMatch(p->p.type().isPrimitive())
            &&(fn.returnType.isPrimitive()||fn.returnType.equals(IrType.VOID));
        if(fn.ownerClass==null)return fn.isStatic;
        if(owner==null||owner.isInterface()||owner.isEnum()||owner.symbol().syntax.anonymousType||(!owner.typeParameters().isEmpty()&&(!genericOwners||!owner.isFinal()||fn.isStatic||!owner.symbol().syntax.typeBounds.isEmpty())))return false;
        return fn.isStatic||owner.isFinal()||fn.hirSource.symbol().syntax.finalMethod;
    }

    static List<Mir.Value> arguments(Mir.CallInstr call,Mir.Function fn,Mir.Function caller,int offset,boolean extended) {
        if(!extended)return ControlFlowRewrite.arguments(call,fn,offset);
        var syntax=fn.hirSource.symbol().syntax;
        if(!syntax.typeParameters.isEmpty()) {
            if(call.rawCall()==null||caller.hirSource==null||caller.hirSource.symbol()==null)return null;
            var source=caller.hirSource.symbol().syntax;
            if(source.typeParameters.size()!=syntax.typeParameters.size()||!source.typeBounds.isEmpty()||!syntax.typeBounds.isEmpty())return null;
            for(int i=0;i<syntax.typeParameters.size();i++)
                if(!source.typeParameters.get(i).equals(call.rawCall().typeBindings.get(syntax.typeParameters.get(i))))return null;
        }
        if(call.invocationPlan()==null||call.invocationPlan().target()!=fn.hirSource.symbol()||call.invocationPlan().hasOmissions()
            ||call.arguments().size()+offset!=fn.parameters.size())return null;
        var result=new ArrayList<Mir.Value>();var seen=new HashSet<Integer>();
        for(int i=offset;i<fn.parameters.size();i++) {
            int a=call.invocationPlan().argumentForParameter(i-offset);
            if(a<0||a>=call.arguments().size()||!seen.add(a))return null;
            var formal=fn.parameters.get(i);var actual=exactArgument(caller,call.arguments().get(a),formal.type());
            if(actual==null||!formal.type().equals(actual.type())||formal.type().equals(IrType.VOID)||formal.type().equals(IrType.NULL))return null;
            result.add(actual);
        }
        return result;
    }

    static boolean identityWidening(Mir.ConvertInstr c) {
        return !c.numericCast()&&c.targetType().equals(IrType.OBJECT)&&c.result().type().equals(IrType.OBJECT)
            &&c.source().type().isReference()&&!c.source().type().nullable()&&!c.source().type().equals(IrType.NULL);
    }

    static Mir.Value exactArgument(Mir.Function caller,Mir.Value actual,IrType expected) {
        if(actual.type().equals(expected))return actual;
        if(!actual.type().equals(IrType.OBJECT)||!expected.isReference()||expected.nullable())return null;
        for(var block:caller.blocks)for(var i:block.instructions)
            if(i instanceof Mir.ConvertInstr c&&c.result().id()==actual.id()&&identityWidening(c)&&c.source().type().equals(expected))return c.source();
        return null;
    }

    private static boolean selfCall(Mir.CallInstr c,Mir.Function fn) {
        if(c.irkutTarget()!=fn.hirSource.symbol()||c.javaMethod()!=null||!fn.name.equals(c.targetName())
            ||!fn.returnType.equals(c.result()==null?IrType.VOID:c.result().type()))return false;
        if(fn.ownerClass==null)return c.receiver()==null&&!c.isVirtual()&&c.rawCall()!=null;
        if(c.rawMethodCall()==null||c.rawMethodCall().safe||c.rawMethodCall().binaryMethodPlan!=null)return false;
        if(fn.isStatic)return c.receiver()==null&&!c.isVirtual();
        if(!c.isVirtual()||c.receiver()==null)return false;
        return sameReceiver(c,fn);
    }

    static boolean sameReceiver(Mir.CallInstr c,Mir.Function fn) {
        if(c.receiver()==null||fn.parameters.isEmpty())return false;
        var copies=new HashMap<Integer,Mir.Value>();
        for(var block:fn.blocks)for(var i:block.instructions)if(i instanceof Mir.CopyInstr copy&&copy.result().type().equals(copy.source().type()))copies.put(copy.result().id(),copy.source());
        var receiver=c.receiver();var seen=new HashSet<Integer>();
        while(copies.containsKey(receiver.id())&&seen.add(receiver.id()))receiver=copies.get(receiver.id());
        return receiver.id()==fn.parameters.getFirst().id();
    }

    private static boolean transparent(Mir.Instr i,HashSet<Integer> values) {
        if(i instanceof Mir.DebugScopeInstr||i instanceof Mir.DebugBindInstr)return true;
        if(i instanceof Mir.CopyInstr c&&c.source().type().equals(c.result().type())&&values.contains(c.source().id())) {
            values.add(c.result().id());return true;
        }
        return false;
    }

    static boolean returnsCall(Mir.Function fn,Mir.Block block,int index,Mir.CallInstr call,boolean extended) {
        if(!extended) {
            if(!(block.terminator instanceof Mir.ReturnTerm ret))return false;
            for(int j=index+1;j<block.instructions.size();j++)if(!(block.instructions.get(j) instanceof Mir.DebugScopeInstr))return false;
            return ret.value()==null?call.result()==null:call.result()!=null&&ret.value().id()==call.result().id();
        }
        var values=new HashSet<Integer>();if(call.result()!=null)values.add(call.result().id());
        for(int j=index+1;j<block.instructions.size();j++)if(!transparent(block.instructions.get(j),values))return false;
        var visited=new HashSet<Integer>();visited.add(block.id);
        for(int budget=0;budget<32;budget++) {
            if(block.terminator instanceof Mir.ReturnTerm ret)return ret.value()==null?call.result()==null:
                call.result()!=null&&ret.value().type().equals(fn.returnType)&&values.contains(ret.value().id());
            if(!(block.terminator instanceof Mir.JumpTerm jump)||!visited.add(jump.targetBlockId()))return false;
            int pred=block.id;block=fn.blocks.get(jump.targetBlockId());
            var forwarded=new ArrayList<Integer>();
            for(var p:block.phis) {
                var v=p.incomingByBlock().get(pred);
                if(v!=null&&v.type().equals(p.result().type())&&values.contains(v.id()))forwarded.add(p.result().id());
            }
            for(var p:block.phis)values.remove(p.result().id());values.addAll(forwarded);
            for(var i:block.instructions)if(!transparent(i,values))return false;
        }
        return false;
    }

    private static Mir.Function rewrite(Mir.Function fn,Hir.ClassDecl owner,boolean extended,boolean defaults,boolean computed,boolean rich,boolean genericOwners,boolean cfg,boolean protectedBody,boolean referenceDefaults,java.util.Set<irkut.semantic.SemanticAnalyzer.FunctionSymbol> leaves) {
        if(!eligible(fn,owner,extended,genericOwners,protectedBody))return fn;
        if(fn.exceptionEdges.stream().anyMatch(e->e.startBlockId()!=e.endBlockId()))return fn;
        int offset=fn.isStatic?0:1;
        var tails=new LinkedHashMap<Integer,Tail>();
        int next=fn.nextValueId;
        for(var block:fn.blocks) {
            if(!fn.dominatorTree.isReachable(block.id)||!block.exceptionalSuccessors.isEmpty())continue;
            for(int index=block.instructions.size()-1;index>=0;index--) {
                var ins=block.instructions.get(index);
                if(ins instanceof Mir.DebugScopeInstr||extended&&(ins instanceof Mir.DebugBindInstr||ins instanceof Mir.CopyInstr))continue;
                if(ins instanceof Mir.CallInstr call&&selfCall(call,fn)&&returnsCall(fn,block,index,call,extended)) {
                    var prepared=TailDefaultArguments.prepare(call,fn,fn,offset,extended,defaults,computed,rich,cfg,referenceDefaults,leaves,next);
                    if(prepared!=null){next=prepared.next();tails.put(block.id,new Tail(index,prepared.values(),prepared));}
                }
                break;
            }
        }
        if(tails.isEmpty())return fn;
        var params=new ArrayList<Mir.Value>();
        var pre=new Mir.Block(0,"tail.preheader");pre.terminator=new Mir.JumpTerm(fn.blocks.getFirst().terminator.line(),1);
        var blocks=new ArrayList<Mir.Block>();blocks.add(pre);
        for(var old:fn.blocks)blocks.add(ControlFlowRewrite.copy(old,id->id+1));
        var header=blocks.get(1);
        var extra=new ArrayList<Mir.Block>();var exits=new HashMap<Integer,Integer>();
        int addedBlocks=tails.values().stream().mapToInt(t->t.prepared().extraBlocks()).sum();
        if(addedBlocks>0&&(blocks.size()+addedBlocks>384||next>12288))return fn;
        for(var e:tails.entrySet()) {
            var b=blocks.get(e.getKey()+1);int line=b.terminator.line();
            b.instructions.subList(e.getValue().index(),b.instructions.size()).clear();
            exits.put(e.getKey(),TailDefaultArguments.emit(e.getValue().prepared(),b,extra,blocks.size(),null,1,line));
        }
        blocks.addAll(extra);
        if(offset==1)params.add(fn.parameters.getFirst());
        for(int p=offset;p<fn.parameters.size();p++) {
            var old=fn.parameters.get(p);var param=new Mir.Value(next++,old.type(),old.debugName());params.add(param);
            var inputs=new LinkedHashMap<Integer,Mir.Value>();inputs.put(0,param);
            for(var e:tails.entrySet())inputs.put(exits.get(e.getKey()),e.getValue().arguments().get(p-offset));
            header.phis.add(new Mir.Phi(old,"$tail_"+old.debugName(),inputs));
        }
        var reachable=new boolean[blocks.size()];var queue=new ArrayDeque<Integer>();queue.add(0);
        while(!queue.isEmpty()) {int id=queue.removeFirst();if(reachable[id])continue;reachable[id]=true;queue.addAll(blocks.get(id).allSuccessorIds());}
        var ids=new int[blocks.size()];Arrays.fill(ids,-1);int size=0;for(int i=0;i<ids.length;i++)if(reachable[i])ids[i]=size++;
        var live=new ArrayList<Mir.Block>();
        for(var b:blocks)if(reachable[b.id]) {
            for(int k=0;k<b.phis.size();k++) {
                var phi=b.phis.get(k);var incoming=new LinkedHashMap<Integer,Mir.Value>();
                phi.incomingByBlock().forEach((p,v)->{if(reachable[p]&&blocks.get(p).allSuccessorIds().contains(b.id))incoming.put(p,v);});
                b.phis.set(k,new Mir.Phi(phi.result(),phi.variableName(),incoming));
            }
            live.add(ControlFlowRewrite.copy(b,id->ids[id]));
        }
        var edges=new ArrayList<Mir.ExceptionEdge>();
        for(var e:fn.exceptionEdges) {
            int start=ids[e.startBlockId()+1],handler=ids[e.handlerBlockId()+1];
            if(start<0)continue;
            if(handler<0)return fn;
            edges.add(new Mir.ExceptionEdge(start,start,handler,e.catchJvmInternal(),e.catchVarName()));
        }
        var result=ControlFlowRewrite.rebuild(fn,params,live,0,next,edges);
        return IrVerifier.verifyFunction(result).isEmpty()?result:fn;
    }
}
