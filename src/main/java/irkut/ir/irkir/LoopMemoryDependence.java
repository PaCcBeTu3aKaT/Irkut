package irkut.ir.irkir;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

final class LoopMemoryDependence {
    private static final BigInteger ZERO=BigInteger.ZERO, ONE=BigInteger.ONE;
    private record Access(int block, int line, boolean write, AffineDependence.Linear index) {}
    private LoopMemoryDependence() {}
    private static AffineDependence.Linear constant(long value) { return new AffineDependence.Linear(BigInteger.valueOf(value),ZERO); }
    private static boolean fits(AffineDependence.Linear form,IrType type,BigInteger count) {
        return CountedLoopAnalysis.fits(type,form.offset())&&CountedLoopAnalysis.fits(type,form.at(count.signum()>0?count.subtract(ONE):ZERO));
    }
    private static Map<Integer,AffineDependence.Linear> forms(Mir.Function fn,CountedLoopAnalysis.Counted loop,Map<Integer,Long> constants) {
        var result=new HashMap<Integer,AffineDependence.Linear>();
        constants.forEach((id,value)->result.put(id,constant(value)));
        for(var iv:loop.inductions())result.put(iv.value().id(),new AffineDependence.Linear(iv.start(),iv.step()));
        for(int pass=0;pass<Math.min(64,fn.nextValueId);pass++) {
            int before=result.size();
            for(int id:loop.loop().bodyBlocks().stream().sorted().toList()) {
                if(!fn.dominatorTree.dominates(loop.continuation(),id)||fn.loopTree.loopDepthOf(id)!=loop.loop().depth())continue;
                for(var ins:fn.blocks.get(id).instructions) {
                    var out=ins.result();if(out==null||!CountedLoopAnalysis.integer(out.type())||result.containsKey(out.id()))continue;
                    AffineDependence.Linear f=null;
                    if(ins instanceof Mir.CopyInstr c&&c.source().type().equals(out.type()))f=result.get(c.source().id());
                    else if(ins instanceof Mir.ConvertInstr c&&CountedLoopAnalysis.integer(c.source().type())&&c.targetType().equals(out.type()))f=result.get(c.source().id());
                    else if(ins instanceof Mir.UnaryInstr u&&u.operator().equals("-")&&u.operand().type().equals(out.type())) {
                        var a=result.get(u.operand().id());if(a!=null)f=a.multiply(ONE.negate());
                    } else if(ins instanceof Mir.BinaryInstr b&&b.left().type().equals(out.type())) {
                        var a=result.get(b.left().id());var c=result.get(b.right().id());
                        if(a!=null&&c!=null) {
                            if(b.right().type().equals(out.type()))f=switch(b.operator()) {
                                case "+"->a.add(c);case "-"->a.subtract(c);
                                case "*"->a.constant()?c.multiply(a.offset()):c.constant()?a.multiply(c.offset()):null;
                                default->null;
                            };
                            if(b.operator().equals("<<")&&c.constant()&&CountedLoopAnalysis.integer(b.right().type())) {
                                int shift=c.offset().intValue()&(out.type().equals(IrType.INT)?31:63);f=a.multiply(ONE.shiftLeft(shift));
                            }
                        }
                    }
                    if(f!=null&&fits(f,out.type(),loop.iterations()))result.put(out.id(),f);
                }
            }
            if(result.size()==before)break;
        }
        return result;
    }
    static void append(StringBuilder out,Mir.Function fn) {
        var loops=CountedLoopAnalysis.analyze(fn);if(loops.isEmpty())return;
        var constants=LocalArrayScalarization.constants(fn);var integers=IntegerConstants.collect(fn);
        var arrays=new ArrayList<LocalArrayScalarization.Allocation>();
        for(var b:fn.blocks)for(var i:b.instructions) {
            var a=LocalArrayScalarization.allocation(i,b.id,constants,false);
            if(a!=null&&a.length()>=0&&fn.dominatorTree.isReachable(b.id))arrays.add(a);
        }
        for(var loop:loops) {
            out.append("  ; counted-loop bb").append(loop.loop().headerBlock()).append(" max-backedges=").append(loop.iterations()).append('\n');
            for(var iv:loop.inductions())out.append("  ; induction %v").append(iv.value().id()).append(" start=").append(iv.start()).append(" step=").append(iv.step()).append(" header-range=[").append(iv.low()).append(',').append(iv.high()).append("]\n");
            if(arrays.size()>16||loop.iterations().signum()==0)continue;
            var forms=forms(fn,loop,integers);
            for(var a:arrays) {
                if(loop.loop().bodyBlocks().contains(a.block())||!fn.dominatorTree.strictlyDominates(a.block(),loop.loop().headerBlock()))continue;
                var aliases=new HashSet<Integer>();aliases.add(a.instruction().result().id());
                boolean changed;
                do {changed=false;for(var b:fn.blocks)for(var i:b.instructions)if(LocalArrayScalarization.alias(i,aliases)&&aliases.add(i.result().id()))changed=true;}while(changed);
                var accesses=new ArrayList<Access>();boolean unknown=false;
                for(var b:fn.blocks) {
                    if(b.phis.stream().anyMatch(p->p.incomingByBlock().values().stream().anyMatch(v->aliases.contains(v.id())))){unknown=true;break;}
                    var term=LocalArrayScalarization.terminalUse(b.terminator);if(term!=null&&aliases.contains(term.id())){unknown=true;break;}
                    for(var ins:b.instructions) {
                        if(IrVerifier.operandsOf(ins).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                        if(ins instanceof Mir.DebugBindInstr||LocalArrayScalarization.alias(ins,aliases))continue;
                        var access=LocalArrayScalarization.access(ins,a,aliases,constants,false);
                        if(access==null){unknown=true;break;}
                        if(!loop.loop().bodyBlocks().contains(b.id)||access.index()==-1)continue;
                        if(!fn.dominatorTree.dominates(loop.continuation(),b.id)||fn.loopTree.loopDepthOf(b.id)!=loop.loop().depth()){unknown=true;break;}
                        var index=ins instanceof Mir.ArrayStoreInstr s?s.index():((Mir.CallInstr)ins).arguments().getFirst();
                        var f=forms.get(index.id());
                        if(f==null){unknown=true;break;}
                        var last=f.at(loop.iterations().subtract(ONE));
                        if(f.offset().min(last).signum()<0||f.offset().max(last).compareTo(BigInteger.valueOf(a.length()))>=0){unknown=true;break;}
                        accesses.add(new Access(b.id,ins.line(),access.stored()!=null,f));
                    }
                    if(unknown)break;
                }
                if(unknown||accesses.size()>24) {
                    out.append("  ; affine-memory bb").append(loop.loop().headerBlock()).append(" array=%v").append(a.instruction().result().id()).append(" UNKNOWN\n");continue;
                }
                for(int i=0;i<accesses.size();i++)for(int j=i;j<accesses.size();j++) {
                    var x=accesses.get(i);var y=accesses.get(j);if(!x.write()&&!y.write())continue;
                    out.append("  ; affine-memory bb").append(loop.loop().headerBlock()).append(" array=%v").append(a.instruction().result().id())
                        .append(" ").append(x.write()?"W":"R").append("@L").append(x.line()).append("#").append(i)
                        .append(" ").append(y.write()?"W":"R").append("@L").append(y.line()).append("#").append(j)
                        .append(" ").append(AffineDependence.classify(x.index(),y.index(),loop.iterations())).append('\n');
                }
            }
        }
    }
}
