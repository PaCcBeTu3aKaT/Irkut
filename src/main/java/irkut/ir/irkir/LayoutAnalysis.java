package irkut.ir.irkir;

import irkut.interop.JavaInterop;
import java.util.*;

public final class LayoutAnalysis {
    private static final String ARENA="иркут/память/Арена";
    private static final Set<String> SLICES=Set.of("иркут/память/Буфер","иркут/память/Срез");
    private LayoutAnalysis() {}

    public static void apply(Mir.Module module) {
        for(var fn:module.functions()) {
            Map<Integer,Object> constants=new HashMap<>();
            List<Mir.CallInstr> allocations=new ArrayList<>();
            for(var block:fn.blocks)for(var ins:block.instructions){
                if(ins instanceof Mir.ConstInstr c && c.literal()!=null)constants.put(c.result().id(),c.literal());
                if(ins instanceof Mir.CallInstr c&&allocation(c))allocations.add(c);
            }
            for(var allocation:allocations){
                int profile=profile(fn,allocation,constants);
                if(profile==0)continue;
                for(var block:fn.blocks)for(int i=0;i<block.instructions.size();i++)if(block.instructions.get(i)==allocation){
                    var value=new Mir.Value(fn.nextValueId++,IrType.INT,"$layout_profile");
                    var args=new ArrayList<>(allocation.arguments());args.add(value);
                    var old=allocation.javaMethod();
                    var params=new ArrayList<>(old.parameters());params.add(JavaInterop.JavaType.INT);
                    var genericParams=new ArrayList<>(old.genericParameters());genericParams.add(new JavaInterop.BaseSig(JavaInterop.JavaType.INT));
                    String descriptor=old.descriptor().replace(")","I)");
                    var method=new JavaInterop.ResolvedMethod(ARENA,old.name()+"_профиль",descriptor,false,false,params,old.result(),genericParams,old.genericResult(),false);
                    block.instructions.set(i,new Mir.CallInstr(allocation.line(),allocation.result(),ARENA,method.name(),allocation.receiver(),args,true,null,null,method,null,null));
                    block.instructions.add(i,new Mir.ConstInstr(allocation.line(),value,profile));
                    break;
                }
            }
        }
    }

    private static boolean allocation(Mir.CallInstr c){
        var method=c.javaMethod();
        return c.result()!=null&&method!=null&&c.receiver()!=null&&method.owner().equals(ARENA)
            &&Set.of("выделить","выделить_структуры").contains(method.name())
            &&c.invocationPlan()==null&&(c.rawMethodCall()==null||c.rawMethodCall().binaryMethodPlan==null)
            &&(method.descriptor().equals("(Ljava/lang/Class;J)Lиркут/память/Буфер;")
                ||method.descriptor().equals("(Ljava/lang/Class;JLиркут/память/Раскладка;)Lиркут/память/Буфер;"))
            &&method.parameters().size()==c.arguments().size();
    }

    private static boolean alias(Mir.Instr ins,Set<Integer> aliases){
        if(ins.result()==null||!ins.result().type().isReference())return false;
        return switch(ins){
            case Mir.CopyInstr c -> aliases.contains(c.source().id());
            case Mir.CastInstr c -> aliases.contains(c.source().id());
            case Mir.ConvertInstr c -> aliases.contains(c.source().id());
            case Mir.CheckNotNullInstr c -> aliases.contains(c.source().id());
            case Mir.CallInstr c -> c.receiver()!=null&&aliases.contains(c.receiver().id())&&SLICES.contains(c.targetOwner())&&c.targetName().equals("срез");
            default -> false;
        };
    }

    private static int profile(Mir.Function fn,Mir.CallInstr allocation,Map<Integer,Object> constants){
        Set<Integer> aliases=new HashSet<>();aliases.add(allocation.result().id());
        boolean changed;
        do {
            changed=false;
            for(var block:fn.blocks){
                for(var phi:block.phis)if(phi.incomingByBlock().values().stream().anyMatch(v->v!=null&&aliases.contains(v.id())))changed|=aliases.add(phi.result().id());
                for(var ins:block.instructions)if(alias(ins,aliases))changed|=aliases.add(ins.result().id());
            }
        }while(changed);
        Set<String> hotFields=new HashSet<>();long partial=0,whole=0;
        for(var block:fn.blocks){
            int depth=fn.loopTree==null?0:fn.loopTree.loopDepthOf(block.id);
            long weight=1L<<(3*Math.min(depth,5));
            if(block.terminator instanceof Mir.ReturnTerm r&&r.value()!=null&&aliases.contains(r.value().id()))return 0;
            if(block.terminator instanceof Mir.ThrowTerm r&&aliases.contains(r.exception().id()))return 0;
            for(var ins:block.instructions){
                if(ins==allocation||ins instanceof Mir.DebugBindInstr||alias(ins,aliases))continue;
                if(IrVerifier.operandsOf(ins).stream().noneMatch(v->v!=null&&aliases.contains(v.id())))continue;
                if(ins instanceof Mir.CallInstr c&&c.receiver()!=null&&aliases.contains(c.receiver().id())&&SLICES.contains(c.targetOwner())
                    &&c.arguments().stream().noneMatch(v->aliases.contains(v.id()))){
                    String name=c.targetName();
                    if(Set.of("размер","размер_в_байтах","раскладка","синхронизировать_файл").contains(name))continue;
                    if(name.startsWith("получить_")||name.startsWith("установить_")){
                        if(c.arguments().size()>=2&&constants.get(c.arguments().get(1).id()) instanceof String field){
                            if(depth>0){hotFields.add(field);partial+=weight;}
                            else whole++;
                            continue;
                        }
                    }
                    if(Set.of("получить","установить").contains(name)){whole+=weight;continue;}
                }
                return 0;
            }
        }
        return hotFields.isEmpty()||whole>partial/4?0:hotFields.size();
    }
}
