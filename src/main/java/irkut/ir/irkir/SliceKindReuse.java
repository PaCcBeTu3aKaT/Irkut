package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

final class SliceKindReuse {
    private SliceKindReuse() {}
    private static final String OWNER="иркут/память/Срез";
    private record Key(int receiver,IrType type) {}
    private record Visit(int block,boolean exit) {}

    private static IrType access(Mir.CallInstr c) {
        var m=c.javaMethod();
        if(m==null || c.receiver()==null || !OWNER.equals(m.owner()) || !OWNER.equals(c.targetOwner()) ||
            !c.isVirtual() || m.isStatic() || m.isInterface() || m.expandedVarargs() || !m.name().equals(c.targetName()) ||
            c.irkutTarget()!=null || c.rawCall()!=null || c.invocationPlan()!=null ||
            c.rawMethodCall()!=null && (c.rawMethodCall().safe || c.rawMethodCall().binaryMethodPlan!=null) ||
            c.arguments().isEmpty() || !c.arguments().getFirst().type().equals(IrType.LONG)) return null;
        for(int k=1;k<=8;k++) {
            var type=PrimitiveCollectionTypes.type(k);
            String suffix=MemoryIterationPlan.suffix(type);
            if(m.name().equals("получить_"+suffix) && m.descriptor().equals("(J)"+type.descriptor()) &&
                c.arguments().size()==1 && c.result()!=null && c.result().type().equals(type)) return type;
            if(m.name().equals("установить_"+suffix) && m.descriptor().equals("(J"+type.descriptor()+")V") &&
                c.arguments().size()==2 && c.result()==null && c.arguments().getLast().type().equals(type)) return type;
        }
        return null;
    }

    static void run(Mir.Function fn) {
        if(fn.isConstructor || fn.dominatorTree==null || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return;
        var copies=new HashMap<Integer,Mir.Value>();
        for(var b:fn.blocks)for(var i:b.instructions)
            if(i instanceof Mir.CopyInstr c && c.source().type().equals(c.result().type()))copies.put(c.result().id(),c.source());
        var active=new HashSet<Key>();
        var introduced=new HashMap<Integer,List<Key>>();
        var stack=new ArrayDeque<Visit>();stack.push(new Visit(fn.entryBlockId,false));
        while(!stack.isEmpty()) {
            var v=stack.pop();
            if(v.exit()){active.removeAll(introduced.remove(v.block()));continue;}
            var local=new ArrayList<Key>();var block=fn.blocks.get(v.block());
            for(int i=0;i<block.instructions.size();i++) {
                if(!(block.instructions.get(i) instanceof Mir.CallInstr c))continue;
                var type=access(c);if(type==null)continue;
                var receiver=c.receiver();while(copies.containsKey(receiver.id()))receiver=copies.get(receiver.id());
                var key=new Key(receiver.id(),type);
                if(active.add(key))local.add(key);
                else block.instructions.set(i,new Mir.CallInstr(c.line(),c.result(),OWNER,c.targetName()+"$irk$kind",
                    c.receiver(),c.arguments(),true,null,null,null,null,null));
            }
            introduced.put(block.id,local);stack.push(new Visit(block.id,true));
            var children=fn.dominatorTree.children(block.id);
            for(int i=children.size()-1;i>=0;i--)stack.push(new Visit(children.get(i),false));
        }
    }
}
