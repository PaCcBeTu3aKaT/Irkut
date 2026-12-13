package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

final class ScalarValueNumbering {
    private ScalarValueNumbering() {}
    private record Key(String operator, IrType type, Object extra, int a, int b) {}
    private record Definition(Mir.Value value,int block) {}
    private static Mir.Value resolve(Map<Integer,Mir.Value> aliases, Mir.Value value) {
        if(value==null)return null;
        Mir.Value next;
        while((next=aliases.get(value.id()))!=null && next.id()!=value.id())value=next;
        return value;
    }
    private static boolean scalar(IrType type) { return type.equals(IrType.INT)||type.equals(IrType.LONG)||type.equals(IrType.BOOL); }
    private static Key key(Mir.Instr ins, Map<Integer,Mir.Value> aliases, TotalCalls total) {
        if (total != null && ins instanceof Mir.CallInstr c && total.cost(c) >= 0)
            return new Key("total-call", c.result().type(), List.of(c.irkutTarget(), total.arguments(c, v -> resolve(aliases, v))), -1, -1);
        if(ins.result()==null||!scalar(ins.result().type())||!ins.effects().contains(Mir.Effect.PURE))return null;
        IrType type=ins.result().type();
        if(ins instanceof Mir.ConstInstr c) {
            if (type.equals(IrType.INT) && c.literal() instanceof Number n) return new Key("const",type,n.intValue(),-1,-1);
            if (type.equals(IrType.LONG) && c.literal() instanceof Number n) return new Key("const",type,n.longValue(),-1,-1);
            if (type.equals(IrType.BOOL) && c.literal() instanceof Boolean v) return new Key("const",type,v,-1,-1);
        }
        if(ins instanceof Mir.BinaryInstr b && scalar(b.left().type())&&scalar(b.right().type())) {
            int a=resolve(aliases,b.left()).id(), c=resolve(aliases,b.right()).id();
            if(b.left().type().equals(b.right().type()) && switch(b.operator()){case "+","*","&","|","^","==","!=" -> true;default -> false;} && a>c){int tmp=a;a=c;c=tmp;}
            return new Key("binary:"+b.operator(),type,null,a,c);
        }
        if(ins instanceof Mir.UnaryInstr u && scalar(u.operand().type()))return new Key("unary:"+u.operator(),type,null,resolve(aliases,u.operand()).id(),-1);
        if(ins instanceof Mir.ConvertInstr c && scalar(c.source().type())&&c.targetType().equals(type))return new Key("convert",type,c.numericCast(),resolve(aliases,c.source()).id(),-1);
        return null;
    }
    static void run(Mir.Function fn) {
        run(fn, null);
    }
    static void run(Mir.Function fn, TotalCalls total) {
        for(int pass=0;pass<3;pass++) if(!number(fn,total))break;
    }
    private static boolean number(Mir.Function fn, TotalCalls total) {
        if(!fn.exceptionEdges.isEmpty()||fn.dominatorTree==null||fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return false;
        var aliases=new HashMap<Integer,Mir.Value>();
        var definitions=new HashMap<Integer,Integer>();
        for(var p:fn.parameters)definitions.put(p.id(),fn.entryBlockId);
        for(var b:fn.blocks) {
            for(var p:b.phis)definitions.put(p.result().id(),b.id);
            for(var i:b.instructions)if(i.result()!=null)definitions.put(i.result().id(),b.id);
        }
        var table=new HashMap<Key,List<Definition>>();
        var stack=new ArrayDeque<Integer>();stack.push(fn.entryBlockId);
        while(!stack.isEmpty()) {
            var b=fn.blocks.get(stack.pop());
            for(var p:b.phis) {
                Mir.Value common=null;boolean same=!p.incomingByBlock().isEmpty();
                for(var v:p.incomingByBlock().values()) {
                    v=resolve(aliases,v);
                    if(common==null)common=v;else if(common.id()!=v.id()){same=false;break;}
                }
                if(same&&common!=null&&common.type().equals(p.result().type())&&p.result().type().isPrimitive()&&
                    common.id()!=p.result().id()&&definitions.containsKey(common.id())&&fn.dominatorTree.strictlyDominates(definitions.get(common.id()),b.id))
                    aliases.put(p.result().id(),common);
            }
            for(var ins:b.instructions) {
                if(ins instanceof Mir.CopyInstr c&&c.result().type().isPrimitive()&&c.result().type().equals(c.source().type())) {
                    aliases.put(c.result().id(),resolve(aliases,c.source()));continue;
                }
                Key k=key(ins,aliases,total);if(k==null)continue;
                var candidates=table.computeIfAbsent(k,ignored->new ArrayList<>());
                Definition found=null;
                for(var d:candidates)if(fn.dominatorTree.dominates(d.block(),b.id)){found=d;break;}
                if(found==null)candidates.add(new Definition(ins.result(),b.id));else aliases.put(ins.result().id(),found.value());
            }
            var children=fn.dominatorTree.children(b.id);for(int i=children.size()-1;i>=0;i--)stack.push(children.get(i));
        }
        if(aliases.isEmpty())return false;
        UnaryOperator<Mir.Value> remap=v->resolve(aliases,v);
        for(var b:fn.blocks) {
            var phis=new ArrayList<Mir.Phi>();
            for(var p:b.phis)if(!aliases.containsKey(p.result().id())) {
                var incoming=new LinkedHashMap<Integer,Mir.Value>();p.incomingByBlock().forEach((id,v)->incoming.put(id,remap.apply(v)));
                phis.add(new Mir.Phi(p.result(),p.variableName(),incoming));
            }
            b.phis.clear();b.phis.addAll(phis);
            var instructions=new ArrayList<Mir.Instr>();
            for(var i:b.instructions)if(i.result()==null||!aliases.containsKey(i.result().id()))instructions.add(remap(i,remap));
            b.instructions.clear();b.instructions.addAll(instructions);
            b.terminator=ControlFlowRewrite.terminator(b.terminator,id->id,remap);
        }
        return true;
    }
    private static List<Mir.Value> list(List<Mir.Value> values,UnaryOperator<Mir.Value> r){return values.stream().map(r).toList();}
    private static Mir.Instr remap(Mir.Instr i,UnaryOperator<Mir.Value> r) {
        return switch(i) {
            case Mir.ConstInstr x -> x;
            case Mir.CopyInstr x -> new Mir.CopyInstr(x.line(),x.result(),r.apply(x.source()));
            case Mir.UnaryInstr x -> new Mir.UnaryInstr(x.line(),x.result(),x.operator(),r.apply(x.operand()));
            case Mir.BinaryInstr x -> new Mir.BinaryInstr(x.line(),x.result(),x.operator(),r.apply(x.left()),r.apply(x.right()));
            case Mir.FieldLoadInstr x -> new Mir.FieldLoadInstr(x.line(),x.result(),r.apply(x.receiver()),x.owner(),x.fieldName(),x.isStatic(),x.fieldSymbol(),x.javaField());
            case Mir.FieldStoreInstr x -> new Mir.FieldStoreInstr(x.line(),r.apply(x.receiver()),x.owner(),x.fieldName(),r.apply(x.value()),x.isStatic(),x.fieldSymbol(),x.javaField());
            case Mir.ArrayLoadInstr x -> new Mir.ArrayLoadInstr(x.line(),x.result(),r.apply(x.array()),r.apply(x.index()),x.javaComponent(),x.genericSignature());
            case Mir.ArrayStoreInstr x -> new Mir.ArrayStoreInstr(x.line(),r.apply(x.array()),r.apply(x.index()),r.apply(x.value()),x.javaComponent(),x.genericSignature());
            case Mir.CallInstr x -> new Mir.CallInstr(x.line(),x.result(),x.targetOwner(),x.targetName(),r.apply(x.receiver()),list(x.arguments(),r),x.isVirtual(),x.irkutTarget(),x.invocationPlan(),x.javaMethod(),x.rawCall(),x.rawMethodCall());
            case Mir.NativeCallInstr x -> new Mir.NativeCallInstr(x.line(),x.result(),x.spec(),list(x.arguments(),r));
            case Mir.ForwardCtorInstr x -> new Mir.ForwardCtorInstr(x.line(),r.apply(x.receiver()),x.owner(),list(x.arguments(),r),x.target(),x.javaConstructor(),x.useDefaults(),x.enumPrefix());
            case Mir.ConstructorInitInstr x -> new Mir.ConstructorInitInstr(x.line(),r.apply(x.receiver()),x.owner(),list(x.arguments(),r),x.target(),x.plan(),x.javaConstructor(),x.enumPrefix(),x.enumSuper());
            case Mir.RawStoreInstr x -> new Mir.RawStoreInstr(x.line(),r.apply(x.receiver()),x.owner(),x.name(),x.storageType(),r.apply(x.value()),x.isStatic());
            case Mir.EnumEntryInstr x -> new Mir.EnumEntryInstr(x.line(),x.owner(),x.name(),x.ordinal(),list(x.arguments(),r),x.target(),x.plan());
            case Mir.EnumValuesInstr x -> x;
            case Mir.NewObjectInstr x -> new Mir.NewObjectInstr(x.line(),x.result(),x.className(),list(x.arguments(),r),x.rawNewObj());
            case Mir.NewArrayInstr x -> new Mir.NewArrayInstr(x.line(),x.result(),x.elementType(),r.apply(x.length()),x.rawList(),x.rawNewArray());
            case Mir.CastInstr x -> new Mir.CastInstr(x.line(),x.result(),r.apply(x.source()),x.targetType(),x.jvmInternal(),x.safe());
            case Mir.InstanceOfInstr x -> new Mir.InstanceOfInstr(x.line(),x.result(),r.apply(x.source()),x.targetType(),x.jvmInternal());
            case Mir.PrintInstr x -> new Mir.PrintInstr(x.line(),r.apply(x.value()),r.apply(x.end()));
            case Mir.ConcatInstr x -> new Mir.ConcatInstr(x.line(),x.result(),list(x.parts(),r),x.strictString());
            case Mir.LambdaInstr x -> new Mir.LambdaInstr(x.line(),x.result(),x.lambdaSyntax(),list(x.captureValues(),r));
            case Mir.AnonymousClassInstr x -> new Mir.AnonymousClassInstr(x.line(),x.result(),x.anonSyntax(),list(x.superArgs(),r),list(x.captureValues(),r));
            case Mir.ConvertInstr x -> new Mir.ConvertInstr(x.line(),x.result(),r.apply(x.source()),x.targetType(),x.numericCast());
            case Mir.CheckNotNullInstr x -> new Mir.CheckNotNullInstr(x.line(),x.result(),r.apply(x.source()));
            case Mir.CatchEntryInstr x -> x;
            case Mir.DebugBindInstr x -> new Mir.DebugBindInstr(x.line(),x.local(),r.apply(x.value()));
            case Mir.DebugScopeInstr x -> x;
        };
    }
    static void eliminateDead(Mir.Function fn) { eliminateDead(fn, null); }
    private static boolean removable(Mir.Instr ins, TotalCalls total) {
        return ins.removableWhenUnused() || total != null && ins instanceof Mir.CallInstr c && total.cost(c) >= 0;
    }
    static void eliminateDead(Mir.Function fn, TotalCalls total) {
        if(!fn.exceptionEdges.isEmpty()||fn.blocks.stream().anyMatch(b->!b.exceptionalSuccessors.isEmpty()))return;
        var dependencies=new HashMap<Integer,List<Mir.Value>>();
        var work=new ArrayDeque<Mir.Value>();
        for(var b:fn.blocks) {
            for(var p:b.phis)dependencies.put(p.result().id(),List.copyOf(p.incomingByBlock().values()));
            for(var i:b.instructions) {
                var ops=IrVerifier.operandsOf(i);
                if(i.result()!=null)dependencies.put(i.result().id(),ops);
                if(i.result()==null||!removable(i,total)) {
                    if(i.result()!=null)work.add(i.result());
                    for(var v:ops)if(v!=null)work.add(v);
                }
            }
            var v=switch(b.terminator) {case Mir.BranchTerm t->t.condition();case Mir.SwitchTerm t->t.selector();case Mir.ReturnTerm t->t.value();case Mir.ThrowTerm t->t.exception();default->null;};
            if(v!=null)work.add(v);
        }
        var live=new HashSet<Integer>();
        while(!work.isEmpty()) {
            var v=work.removeFirst();if(live.add(v.id()))for(var dep:dependencies.getOrDefault(v.id(),List.of()))if(dep!=null)work.add(dep);
        }
        for(var b:fn.blocks) {
            b.phis.removeIf(p->!live.contains(p.result().id()));
            b.instructions.removeIf(i->i.result()!=null&&!live.contains(i.result().id())&&removable(i,total));
        }
    }
}
