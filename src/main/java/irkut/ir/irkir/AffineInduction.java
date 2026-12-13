package irkut.ir.irkir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

final class AffineInduction {
    private AffineInduction() {}
    private static boolean integer(IrType type) { return type.equals(IrType.INT) || type.equals(IrType.LONG); }
    private static Object number(IrType type,long value) {
        if(type.equals(IrType.INT))return Integer.valueOf((int)value);
        return Long.valueOf(value);
    }
    private record Scale(int induction,long factor) {}
    static void run(Mir.Function fn) {
        if(fn.isConstructor || fn.loopTree==null || fn.dominatorTree==null || !fn.exceptionEdges.isEmpty() ||
            fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return;
        var constants=IntegerConstants.collect(fn);
        var defs=new HashMap<Integer,Mir.Instr>();
        for(var block:fn.blocks)for(var ins:block.instructions)if(ins.result()!=null)defs.put(ins.result().id(),ins);
        for(var loop:fn.loopTree.loops()) {
            int head=loop.headerBlock();var body=loop.bodyBlocks();
            if(loop.backEdgeSources().size()!=1 || body.stream().anyMatch(id->!fn.dominatorTree.dominates(head,id)))continue;
            int latchId=loop.backEdgeSources().iterator().next();var header=fn.blocks.get(head);var latch=fn.blocks.get(latchId);
            var incoming=header.predecessors.stream().filter(id->!body.contains(id)).toList();
            if(incoming.size()!=1)continue;
            var pre=fn.blocks.get(incoming.getFirst());
            if(!(pre.terminator instanceof Mir.JumpTerm j) || j.targetBlockId()!=head || !fn.dominatorTree.strictlyDominates(pre.id,head))continue;
            var scales=new HashMap<Scale,Mir.Value>();
            for(var phi:new ArrayList<>(header.phis)) {
                var iv=phi.result();var type=iv.type();
                if(!integer(type)||phi.incomingByBlock().size()!=2)continue;
                var initial=phi.incomingByBlock().get(pre.id);var back=phi.incomingByBlock().get(latchId);
                if(initial==null||back==null||!initial.type().equals(type)||!(defs.get(back.id()) instanceof Mir.BinaryInstr update)||
                    !update.left().type().equals(type)||!update.right().type().equals(type))continue;
                Long stride=null;
                if(update.left().id()==iv.id()&&(update.operator().equals("+")||update.operator().equals("-"))) {
                    stride=constants.get(update.right().id());if(stride!=null&&update.operator().equals("-"))stride=-stride;
                } else if(update.right().id()==iv.id()&&update.operator().equals("+"))stride=constants.get(update.left().id());
                if(stride==null||stride==0)continue;
                for(int id:body.stream().sorted().toList()) {
                    if(fn.loopTree.loopDepthOf(id)!=loop.depth()||!fn.dominatorTree.dominates(id,latchId))continue;
                    var block=fn.blocks.get(id);
                    for(int i=0;i<block.instructions.size();i++) {
                        if(!(block.instructions.get(i) instanceof Mir.BinaryInstr mul)||!mul.operator().equals("*")||
                            !mul.result().type().equals(type)||!mul.left().type().equals(type)||!mul.right().type().equals(type))continue;
                        Long factor=mul.left().id()==iv.id()?constants.get(mul.right().id()):mul.right().id()==iv.id()?constants.get(mul.left().id()):null;
                        if(factor==null||factor==0||factor==1||factor==-1)continue;
                        var key=new Scale(iv.id(),factor);var product=scales.get(key);
                        if(product==null) {
                            if(scales.size()>=4)continue;
                            var coefficient=new Mir.Value(fn.nextValueId++,type,"$affine_factor");
                            var first=new Mir.Value(fn.nextValueId++,type,"$affine_start");
                            var delta=new Mir.Value(fn.nextValueId++,type,"$affine_delta");
                            product=new Mir.Value(fn.nextValueId++,type,"$affine_phi");
                            var next=new Mir.Value(fn.nextValueId++,type,"$affine_next");
                            pre.instructions.add(new Mir.ConstInstr(mul.line(),coefficient,number(type,factor)));
                            pre.instructions.add(new Mir.BinaryInstr(mul.line(),first,"*",initial,coefficient));
                            pre.instructions.add(new Mir.ConstInstr(mul.line(),delta,number(type,stride*factor)));
                            var values=new LinkedHashMap<Integer,Mir.Value>();values.put(pre.id,first);values.put(latchId,next);
                            header.phis.add(new Mir.Phi(product,"$affine",values));
                            latch.instructions.add(new Mir.BinaryInstr(mul.line(),next,"+",product,delta));
                            scales.put(key,product);
                        }
                        block.instructions.set(i,new Mir.CopyInstr(mul.line(),mul.result(),product));
                    }
                }
            }
        }
    }
}
