package irkut.ir.irkir;

import irkut.ast.Ast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

final class TailDefaultArguments {
    record Prepared(List<Mir.Value> values, List<Mir.Block> blocks, int exit, int next) {
        List<Mir.Instr> prefix() {return blocks.stream().flatMap(b->b.instructions.stream()).toList();}
        int cost() {return blocks.stream().mapToInt(b->b.instructions.size()+b.phis.size()+(b.id==0?0:1)).sum();}
        int extraBlocks() {return blocks.size()-1;}
    }
    private static final class Flow {
        final List<Mir.Block> blocks=new ArrayList<>();
        final boolean cfg, references;
        final java.util.Set<irkut.semantic.SemanticAnalyzer.FunctionSymbol> leaves;
        Mir.Block current;
        Flow(boolean cfg,boolean references,java.util.Set<irkut.semantic.SemanticAnalyzer.FunctionSymbol> leaves){this.cfg=cfg;this.references=references;this.leaves=leaves;current=block();}
        Mir.Block block(){var b=new Mir.Block(blocks.size(),"tail.default");blocks.add(b);return b;}
        void add(Mir.Instr i){current.instructions.add(i);}
        int cost(){return blocks.stream().mapToInt(b->b.instructions.size()+b.phis.size()+1).sum();}
    }
    static int emit(Prepared prepared,Mir.Block entry,List<Mir.Block> extra,int base,Map<Integer,Mir.Value> values,int target,int line) {
        var ids=new int[prepared.blocks().size()];ids[0]=entry.id;
        var destinations=new ArrayList<Mir.Block>();destinations.add(entry);
        var scope=new java.util.LinkedHashSet<>(entry.debugScopeAtEntry);
        for(var i:entry.instructions)if(i instanceof Mir.DebugScopeInstr d){if(d.enter())scope.add(d.local());else scope.remove(d.local());}
        for(int i=1;i<ids.length;i++){
            ids[i]=base+extra.size();var b=new Mir.Block(ids[i],"tail.default."+i);b.debugScopeAtEntry.addAll(scope);extra.add(b);destinations.add(b);
        }
        UnaryOperator<Mir.Value> map=v->values==null?v:values.get(v.id());
        for(var source:prepared.blocks()){
            var b=destinations.get(source.id);
            for(var p:source.phis){var incoming=new LinkedHashMap<Integer,Mir.Value>();p.incomingByBlock().forEach((id,v)->incoming.put(ids[id],map.apply(v)));b.phis.add(new Mir.Phi(map.apply(p.result()),p.variableName(),incoming));}
            for(var ins:source.instructions){
                if(values==null)b.instructions.add(ins);
                else if(ins instanceof Mir.CallInstr c)b.instructions.add(new Mir.CallInstr(c.line(),map.apply(c.result()),c.targetOwner(),c.targetName(),null,c.arguments().stream().map(map).toList(),c.isVirtual(),c.irkutTarget(),c.invocationPlan(),c.javaMethod(),c.rawCall(),c.rawMethodCall()));
                else b.instructions.add(ScalarInstructionCloner.remap(ins,map.apply(ins.result()),values,ins.line()));
            }
            b.terminator=source.id==prepared.exit()?new Mir.JumpTerm(line,target):ControlFlowRewrite.terminator(source.terminator,id->ids[id],map);
        }
        return ids[prepared.exit()];
    }
    private TailDefaultArguments() {}
    static java.util.Set<irkut.semantic.SemanticAnalyzer.FunctionSymbol> scalarLeaves(Mir.Module module) {
        var result=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<irkut.semantic.SemanticAnalyzer.FunctionSymbol,Boolean>());
        for(var f:module.functions()) {
            if(f.ownerClass!=null||!f.isStatic||!ControlFlowRewrite.ordinary(f)||!TailScalarCalls.bridgeMatches(f)||!f.returnType.isPrimitive()||!f.exceptionEdges.isEmpty()||f.parameters.stream().anyMatch(p->!p.type().isPrimitive()))continue;
            if(f.blocks.stream().allMatch(b->b.exceptionalSuccessors.isEmpty()&&b.phis.stream().allMatch(p->p.result().type().isPrimitive())&&b.instructions.stream().allMatch(i->i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr||ScalarInstructionCloner.scalarInstruction(i))&&(b.terminator instanceof Mir.JumpTerm||b.terminator instanceof Mir.BranchTerm||b.terminator instanceof Mir.SwitchTerm||b.terminator instanceof Mir.ReturnTerm)))result.add(f.hirSource.symbol());
        }
        return result;
    }

    static Prepared prepare(Mir.CallInstr call, Mir.Function fn, Mir.Function caller, int offset, boolean extended, boolean defaults, boolean computed, boolean rich, boolean cfg, boolean references, java.util.Set<irkut.semantic.SemanticAnalyzer.FunctionSymbol> leaves, int next) {
        var ordinary=TailRecursion.arguments(call,fn,caller,offset,extended);
        if(ordinary!=null)return new Prepared(ordinary,List.of(new Mir.Block(0,"tail.default")),0,next);
        if(!extended||!defaults||call.invocationPlan()==null||(!call.invocationPlan().hasOmissions()&&!references)||call.invocationPlan().target()!=fn.hirSource.symbol())return null;
        var syntax=fn.hirSource.symbol().syntax;
        if(!syntax.typeParameters.isEmpty())return null;
        var args=new ArrayList<Mir.Value>();var flow=new Flow(cfg,references,leaves);var used=new HashSet<Integer>();
        for(int p=offset;p<fn.parameters.size();p++) {
            var formal=fn.parameters.get(p);int slot=p-offset;
            int a=call.invocationPlan().argumentForParameter(slot);
            if(a>=0) {
                if(a>=call.arguments().size()||!used.add(a))return null;
                var actual=TailRecursion.exactArgument(caller,call.arguments().get(a),formal.type());
                if(actual==null&&references) {
                    int[] cursor={next};
                    actual=coerce(call.arguments().get(a),formal.type(),flow,cursor,call.line());
                    next=cursor[0];
                }
                if(actual==null)return null;
                args.add(actual);continue;
            }
            var expr=syntax.parameters.get(slot).defaultValue;
            if(expr==null||expr.implicitPlatformCheck||expr.platformNullable)return null;
            var type=IrType.fromSemantic(expr.type,expr.className);
            if(expr instanceof Ast.Name n && n.symbol!=null && n.field==null) {
                int earlier=-1;
                for(int k=0;k<slot;k++)if(syntax.parameters.get(k).symbol==n.symbol){earlier=k;break;}
                if(earlier<0||!args.get(earlier).type().equals(type))return null;
                int[] cursor={next};var value=coerce(args.get(earlier),formal.type(),flow,cursor,expr.token.line());
                if(value==null)return null;next=cursor[0];args.add(value);continue;
            }
            if(!(expr instanceof Ast.Literal literal)) {
                if(!computed)return null;
                int[] cursor={next};
                var value=compute(expr,syntax,slot,args,flow,cursor,0,rich);
                if(value==null||(value=coerce(value,formal.type(),flow,cursor,expr.token.line()))==null)return null;
                next=cursor[0];args.add(value);continue;
            }
            Object value=literal.value;
            if(value==null) {if(!formal.type().nullable()||!formal.type().isReference()||!type.equals(IrType.NULL))return null;}
            else if(!(type.isPrimitive()||type.equals(IrType.STRING))||!type.equals(formal.type())&&(!references||!type.asNullable().equals(formal.type())))return null;
            if(value!=null && !(value instanceof Number||value instanceof Boolean||value instanceof Character||value instanceof String))return null;
            var result=new Mir.Value(next++,value==null?formal.type():type,"$tail_default");
            flow.add(new Mir.ConstInstr(expr.token.line(),result,value));
            int[] cursor={next};var converted=coerce(result,formal.type(),flow,cursor,expr.token.line());
            if(converted==null)return null;next=cursor[0];args.add(converted);
        }
        if(used.size()!=call.arguments().size())return null;
        if(flow.blocks.size()>1&&(flow.cost()>96||flow.blocks.size()>25))return null;
        return new Prepared(List.copyOf(args),List.copyOf(flow.blocks),flow.current.id,next);
    }
    private static Mir.Value coerce(Mir.Value value,IrType type,Flow flow,int[] next,int line) {
        if(value.type().equals(type))return value;
        if(!flow.references||!type.nullable()||!type.isReference())return null;
        if(!value.type().equals(IrType.NULL)&&!value.type().asNullable().equals(type))return null;
        var result=new Mir.Value(next[0]++,type,"$tail_default_nullable");
        if(value.type().equals(IrType.NULL))flow.add(new Mir.ConstInstr(line,result,null));
        else flow.add(new Mir.ConvertInstr(line,result,value,type,false));
        return result;
    }
    static boolean referenceComparison(IrType left,IrType right,String op) {
        if(!left.isReference()||!right.isReference())return false;
        if(java.util.Set.of("===","!==").contains(op))return true;
        if(!java.util.Set.of("==","!=").contains(op))return false;
        return left.equals(IrType.NULL)||right.equals(IrType.NULL)&&safeEqualityReceiver(left)||safeEqualityReceiver(left)&&safeEqualityReceiver(right);
    }
    private static boolean safeEqualityReceiver(IrType type) {
        return java.util.Set.of("Ljava/lang/String;","Ljava/lang/Integer;","Ljava/lang/Long;","Ljava/lang/Boolean;","Ljava/lang/Float;","Ljava/lang/Double;","Ljava/lang/Byte;","Ljava/lang/Short;","Ljava/lang/Character;").contains(type.descriptor());
    }
    private static boolean validBinary(IrType type,IrType left,IrType right,String op) {
        if(!left.isPrimitive()||!right.isPrimitive()||!type.isPrimitive())return false;
        boolean numeric=!left.equals(IrType.BOOL)&&!right.equals(IrType.BOOL);
        if(java.util.Set.of("==","!=","<","<=",">",">=").contains(op))return type.equals(IrType.BOOL)&&left.equals(right)&&(numeric||op.equals("==")||op.equals("!="));
        if(java.util.Set.of("<<",">>",">>>").contains(op))return type.isIntegral()&&type.equals(left)&&right.isIntegral();
        if(!left.equals(type)||!right.equals(type))return false;
        if(java.util.Set.of("&","|","^").contains(op))return type.isIntegral()||type.equals(IrType.BOOL);
        if(op.equals("//")||op.equals("%"))return type.isIntegral();
        if(op.equals("/"))return type.isFloatingPoint();
        return numeric&&java.util.Set.of("+","-","*").contains(op);
    }
    private static Mir.Value compute(Ast.Expr expr,Ast.Function syntax,int slot,List<Mir.Value> args,Flow flow,int[] next,int depth,boolean rich) {
        if(depth>12||(flow.blocks.size()==1?flow.current.instructions.size()>=64:flow.cost()>=96)||flow.blocks.size()>25||expr.implicitPlatformCheck||expr.platformNullable)return null;
        var type=IrType.fromSemantic(expr.type,expr.className);
        if(!type.equals(IrType.INT)&&!type.equals(IrType.LONG)&&!(rich&&(type.equals(IrType.BOOL)||type.isFloatingPoint()||flow.references&&type.isReference())))return null;
        if(expr instanceof Ast.Name n && n.symbol!=null && n.field==null) {
            for(int k=0;k<slot;k++)if(syntax.parameters.get(k).symbol==n.symbol&&args.get(k).type().equals(type))return args.get(k);
            return null;
        }
        if(rich&&flow.cfg&&flow.references&&expr instanceof Ast.Binary b&&b.operator.equals("??")) {
            var left=compute(b.left,syntax,slot,args,flow,next,depth+1,rich);
            if(left==null||!left.type().nullable()||!left.type().isReference()||left.type().equals(IrType.NULL)
                ||!left.type().equals(type)&&!left.type().equals(type.asNullable()))return null;
            int line=expr.token.line();var absent=new Mir.Value(next[0]++,IrType.NULL,"$tail_default_null");
            var condition=new Mir.Value(next[0]++,IrType.BOOL,"$tail_default_present");
            flow.add(new Mir.ConstInstr(line,absent,null));flow.add(new Mir.BinaryInstr(line,condition,"!==",left,absent));
            var branch=flow.current;var present=flow.block();var missing=flow.block();
            branch.terminator=new Mir.BranchTerm(line,condition,present.id,missing.id);
            flow.current=present;var yes=left;
            if(!left.type().equals(type)) {
                yes=new Mir.Value(next[0]++,type,"$tail_default_unwrap");
                flow.add(new Mir.ConvertInstr(line,yes,left,type,false));
            }
            flow.current=missing;var no=compute(b.right,syntax,slot,args,flow,next,depth+1,rich);
            if(no==null||(no=coerce(no,type,flow,next,line))==null)return null;
            var missingEnd=flow.current;var merge=flow.block();
            present.terminator=new Mir.JumpTerm(line,merge.id);missingEnd.terminator=new Mir.JumpTerm(line,merge.id);
            var result=new Mir.Value(next[0]++,type,"$tail_default_coalesce");var incoming=new LinkedHashMap<Integer,Mir.Value>();
            incoming.put(present.id,yes);incoming.put(missingEnd.id,no);
            merge.phis.add(new Mir.Phi(result,"$tail_default_coalesce",incoming));flow.current=merge;return result;
        }
        if(rich&&flow.cfg&&expr instanceof Ast.Binary b&&java.util.Set.of("&&","и","||","или").contains(b.operator)) {
            if(!type.equals(IrType.BOOL))return null;
            var left=compute(b.left,syntax,slot,args,flow,next,depth+1,rich);
            if(left==null||!left.type().equals(IrType.BOOL))return null;
            boolean and=b.operator.equals("&&")||b.operator.equals("и");int line=expr.token.line();
            var branch=flow.current;var rhs=flow.block();var skip=flow.block();
            branch.terminator=new Mir.BranchTerm(line,left,and?rhs.id:skip.id,and?skip.id:rhs.id);
            flow.current=rhs;var right=compute(b.right,syntax,slot,args,flow,next,depth+1,rich);
            if(right==null||!right.type().equals(IrType.BOOL))return null;
            var rhsEnd=flow.current;var merge=flow.block();
            rhsEnd.terminator=new Mir.JumpTerm(line,merge.id);skip.terminator=new Mir.JumpTerm(line,merge.id);
            var result=new Mir.Value(next[0]++,IrType.BOOL,"$tail_default_logic");
            var incoming=new LinkedHashMap<Integer,Mir.Value>();incoming.put(rhsEnd.id,right);incoming.put(skip.id,left);
            merge.phis.add(new Mir.Phi(result,"$tail_default_logic",incoming));flow.current=merge;return result;
        }
        if(rich&&flow.cfg&&expr instanceof Ast.WhenExpr w) {
            if(w.cases.size()<2||w.cases.size()>6||!w.cases.getLast().isElse)return null;
            Mir.Value subject=null;
            if(w.subject!=null) {
                subject=compute(w.subject,syntax,slot,args,flow,next,depth+1,rich);
                if(subject==null||!java.util.Set.of(IrType.INT,IrType.LONG,IrType.BOOL).contains(subject.type())&&!(flow.references&&subject.type().equals(IrType.STRING)))return null;
            }
            var incoming=new LinkedHashMap<Integer,Mir.Value>();var ends=new ArrayList<Mir.Block>();
            for(var arm:w.cases) {
                if(arm.exprBody==null||arm.blockBody!=null&&!arm.blockBody.statements().isEmpty()||arm.patterns.size()>4)return null;
                var check=flow.current;var body=flow.block();int line=arm.token.line();
                if(arm.isElse)check.terminator=new Mir.JumpTerm(line,body.id);
                else {
                    if(arm.patterns.isEmpty())return null;
                    for(var pattern:arm.patterns) {
                        if(pattern.typeCheck||pattern.value==null)return null;
                        flow.current=check;
                        var value=compute(pattern.value,syntax,slot,args,flow,next,depth+1,rich);
                        if(value==null)return null;
                        var test=value;
                        if(subject!=null) {
                            if(!value.type().equals(subject.type()))return null;
                            test=new Mir.Value(next[0]++,IrType.BOOL,"$tail_default_match");
                            flow.add(new Mir.BinaryInstr(line,test,"==",subject,value));
                        } else if(!test.type().equals(IrType.BOOL))return null;
                        check=flow.block();flow.current.terminator=new Mir.BranchTerm(line,test,body.id,check.id);
                    }
                }
                flow.current=body;var value=compute(arm.exprBody,syntax,slot,args,flow,next,depth+1,rich);
                if(value==null||(value=coerce(value,type,flow,next,line))==null)return null;
                var end=flow.current;ends.add(end);incoming.put(end.id,value);flow.current=check;
            }
            var merge=flow.block();for(var end:ends)end.terminator=new Mir.JumpTerm(expr.token.line(),merge.id);
            var result=new Mir.Value(next[0]++,type,"$tail_default_when");
            merge.phis.add(new Mir.Phi(result,"$tail_default_when",incoming));flow.current=merge;return result;
        }
        Mir.Instr instruction;
        if(expr instanceof Ast.Literal literal && (literal.value instanceof Number||rich&&literal.value instanceof Boolean||rich&&flow.references&&(literal.value==null&&type.equals(IrType.NULL)||literal.value instanceof String&&type.equals(IrType.STRING)))) {
            var result=new Mir.Value(next[0]++,type,"$tail_default_expr");instruction=new Mir.ConstInstr(expr.token.line(),result,literal.value);
        } else if(expr instanceof Ast.Unary u && (u.operator.equals("-")||rich&&type.equals(IrType.BOOL)&&java.util.Set.of("!","не").contains(u.operator))) {
            var value=compute(u.value,syntax,slot,args,flow,next,depth+1,rich);
            if(value==null||!type.isPrimitive()||!value.type().equals(type))return null;
            var result=new Mir.Value(next[0]++,type,"$tail_default_expr");instruction=new Mir.UnaryInstr(expr.token.line(),result,u.operator,value);
        } else if(expr instanceof Ast.Binary b && (java.util.Set.of("+","-","*","//","%").contains(b.operator)||rich&&java.util.Set.of("/","<","<=",">",">=","==","!=","===","!==","&","|","^","<<",">>",">>>").contains(b.operator))) {
            var left=compute(b.left,syntax,slot,args,flow,next,depth+1,rich);var right=compute(b.right,syntax,slot,args,flow,next,depth+1,rich);
            if(left==null||right==null)return null;
            if(!rich) {
                if(!left.type().equals(type)||!right.type().equals(type))return null;
            } else if(!validBinary(type,left.type(),right.type(),b.operator)&&!(flow.references&&type.equals(IrType.BOOL)&&referenceComparison(left.type(),right.type(),b.operator)))return null;
            var result=new Mir.Value(next[0]++,type,"$tail_default_expr");instruction=new Mir.BinaryInstr(expr.token.line(),result,b.operator,left,right);
        } else if(rich&&expr instanceof Ast.Call c&&c.builtinNumericCast!=null&&c.arguments.size()==1) {
            var value=compute(c.arguments.getFirst().value(),syntax,slot,args,flow,next,depth+1,rich);
            if(value==null||!value.type().isPrimitive()||!type.isPrimitive()||value.type().equals(IrType.BOOL)||type.equals(IrType.BOOL))return null;
            var result=new Mir.Value(next[0]++,type,"$tail_default_cast");instruction=new Mir.ConvertInstr(expr.token.line(),result,value,type,true);
        } else if(rich&&expr instanceof Ast.Call c&&c.target!=null&&flow.leaves.contains(c.target)&&c.callee==null&&c.invocation!=null&&c.invocation.target()==c.target&&!c.invocation.hasOmissions()&&(type.isPrimitive()||flow.references&&type.isReference())&&type.equals(IrType.fromSemantic(c.target.returnType,c.target.returnClass))) {
            var actuals=new ArrayList<Mir.Value>();
            for(var a:c.arguments){var v=compute(a.value(),syntax,slot,args,flow,next,depth+1,rich);if(v==null||!v.type().isPrimitive()&&!(flow.references&&v.type().isReference()))return null;actuals.add(v);}
            if(actuals.size()!=c.target.syntax.parameters.size())return null;
            var used=new HashSet<Integer>();
            for(int i=0;i<actuals.size();i++) {
                int a=c.invocation.argumentForParameter(i);var formal=c.target.syntax.parameters.get(i).symbol;
                if(a<0||a>=actuals.size()||!used.add(a)||formal==null||!actuals.get(a).type().equals(IrType.fromSemantic(formal.type,formal.className)))return null;
            }
            var result=new Mir.Value(next[0]++,type,"$tail_default_local");
            instruction=new Mir.CallInstr(expr.token.line(),result,"<module>",c.name,null,List.copyOf(actuals),false,c.target,c.invocation,null,c,null);
        } else if(rich&&expr instanceof Ast.MethodCall c&&c.javaMethod!=null&&c.javaMethod.isStatic()&&!c.safe&&c.target==null&&c.binaryMethodPlan==null&&c.invocation==null&&!c.javaMethod.expandedVarargs()&&c.arguments.size()==c.javaMethod.parameters().size()&&type.isPrimitive()&&type.equals(IrType.fromJavaType(c.javaMethod.result()))) {
            var actuals=new ArrayList<Mir.Value>();
            for(int i=0;i<c.arguments.size();i++) {
                var v=compute(c.arguments.get(i).value(),syntax,slot,args,flow,next,depth+1,rich);
                if(v==null||!v.type().isPrimitive()||!v.type().equals(IrType.fromJavaType(c.javaMethod.parameters().get(i))))return null;
                actuals.add(v);
            }
            var result=new Mir.Value(next[0]++,type,"$tail_default_call");
            instruction=new Mir.CallInstr(expr.token.line(),result,c.javaMethod.owner(),c.name,null,List.copyOf(actuals),false,null,null,c.javaMethod,null,c);
        } else return null;
        flow.add(instruction);return instruction.result();
    }
}
