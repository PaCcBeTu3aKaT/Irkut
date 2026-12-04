package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.FunctionSymbol;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Closed-world constant evaluation of a tiny, *proven pure* subset of source functions.
 * The emitted Java-call ABI does not change. A call is folded only when all actual
 * arguments and the callee's expression can be evaluated without side effects,
 * exceptions, heap identity, or observable initialization.
 *
 * Conservatively excludes methods, recursive calls, generic/default arguments,
 * reference types, captured globals, and functions with multiple statements.
 */
public final class InterproceduralIr {
    private InterproceduralIr() {}
    public record Constant(Type type, Object value) {}
    private static boolean scalar(Type t) {
        return t==Type.BYTE || t==Type.SHORT || t==Type.CHAR ||
               t==Type.INT || t==Type.LONG || t==Type.FLOAT || t==Type.DOUBLE || t==Type.BOOL;
    }
    private static Ast.Expr returnExpression(FunctionSymbol symbol) {
        Ast.Function fn=symbol.syntax;
        if(fn.expressionBody!=null)return fn.expressionBody;
        if(fn.body!=null && fn.body.statements().size()==1 && fn.body.statements().getFirst() instanceof Ast.Return r)
            return r.value();
        return null;
    }
    private static boolean parameterOnly(Ast.Expr expr, Set<Symbol> parameters) {
        if(expr instanceof Ast.Literal)return true;
        if(expr instanceof Ast.Name n)return n.field==null && n.symbol!=null && parameters.contains(n.symbol)
                && n.symbol.type==n.type && scalar(n.type) && !n.symbol.mutableCapture;
        if(expr instanceof Ast.Unary u)return parameterOnly(u.value,parameters);
        if(expr instanceof Ast.Binary b)return parameterOnly(b.left,parameters)&&parameterOnly(b.right,parameters);
        return false;
    }
    private static void bind(Ast.Expr expr,Map<Symbol,LocalFlowIr.Constant> args,
                             IdentityHashMap<Ast.Name,LocalFlowIr.Constant> names) {
        if(expr instanceof Ast.Name name){
            LocalFlowIr.Constant c=args.get(name.symbol);
            if(c!=null)names.put(name,c);
        }else if(expr instanceof Ast.Unary u)bind(u.value,args,names);
        else if(expr instanceof Ast.Binary b){bind(b.left,args,names);bind(b.right,args,names);}
        else if(expr instanceof Ast.Call c){
            for(Ast.Argument a:c.arguments)bind(a.value(),args,names);
        }
    }
    /**
     * A strictly total primitive expression may be inlined at a direct call
     * site without changing evaluation order, exception behavior or identity.
     * Arguments are always evaluated once by the regular invocation plan.
     */
    private static boolean total(Ast.Expr expr,Set<Symbol> parameters) {
        return EffectIr.total(expr,parameters);
    }
    /**
     * Expand a bounded straight-line pure scalar body into an expression DAG.
     * This enables inlining when arguments are dynamic, not merely constants.
     * Only primitive locals and assignments are substituted; no heap state,
     * exceptions, method calls or source syntax are rewritten.
     */
    private static int nodes(Ast.Expr expr,int remaining) {
        if(expr==null || remaining<0)return 1000;
        if(expr instanceof Ast.Binary b)
            return 1+nodes(b.left,remaining-1)+nodes(b.right,remaining-1);
        if(expr instanceof Ast.Unary u)return 1+nodes(u.value,remaining-1);
        return 1;
    }
    private static Ast.Expr expand(Ast.Function source,Set<Symbol> parameters) {
        if(source.body==null || source.body.statements().size()>12)return null;
        IdentityHashMap<Symbol,Ast.Expr> replacements=new IdentityHashMap<>();
        // Existing parameter expressions must be preserved as original names;
        // they are only substituted if the source function writes to them.
        for(Ast.Stmt statement:source.body.statements()) {
            if(statement instanceof Ast.Var var) {
                if(var.symbol==null || !scalar(var.symbol.type) || var.symbol.mutableCapture ||
                        !EffectIr.total(var.init))return null;
                Ast.Expr expanded=cloneExpression(var.init,replacements,parameters,0);
                if(expanded==null || nodes(expanded,96)>96)return null;
                replacements.put(var.symbol,expanded);
            }else if(statement instanceof Ast.Assign assign) {
                if(assign.symbol==null || assign.field!=null || !assign.operator.equals("=") ||
                        !scalar(assign.symbol.type) || !EffectIr.total(assign.value))return null;
                Ast.Expr expanded=cloneExpression(assign.value,replacements,parameters,0);
                if(expanded==null || nodes(expanded,96)>96)return null;
                replacements.put(assign.symbol,expanded);
            }else if(statement instanceof Ast.Return r) {
                if(!EffectIr.total(r.value()))return null;
                Ast.Expr expanded=cloneExpression(r.value(),replacements,parameters,0);
                if(expanded==null || nodes(expanded,96)>96 ||
                        !EffectIr.total(expanded,parameters))return null;
                return expanded;
            }else return null;
        }
        return null;
    }
    private static Ast.Expr cloneExpression(Ast.Expr expr,Map<Symbol,Ast.Expr> replacements,
                                            Set<Symbol> parameters,int depth) {
        if(expr==null || depth>24)return null;
        if(expr instanceof Ast.Name name) {
            if(name.field!=null || name.symbol==null)return null;
            Ast.Expr defined=replacements.get(name.symbol);
            if(defined!=null)return defined;
            return parameters.contains(name.symbol)?name:null;
        }
        if(expr instanceof Ast.Literal)return expr;
        if(expr instanceof Ast.Unary unary) {
            Ast.Expr val=cloneExpression(unary.value,replacements,parameters,depth+1);
            if(val==null)return null;
            Ast.Unary clone=new Ast.Unary(unary.token,unary.operator,val);
            clone.type=unary.type;clone.className=unary.className;
            return clone;
        }
        if(expr instanceof Ast.Binary binary) {
            Ast.Expr left=cloneExpression(binary.left,replacements,parameters,depth+1);
            Ast.Expr right=cloneExpression(binary.right,replacements,parameters,depth+1);
            if(left==null || right==null)return null;
            Ast.Binary clone=new Ast.Binary(binary.token,left,binary.operator,right);
            clone.type=binary.type;clone.className=binary.className;
            return clone;
        }
        return null;
    }
    public static Ast.Expr inlinable(Ast.Call call) {
        FunctionSymbol fn=call.target;
        if(fn==null || fn.ownerClass!=null || call.callee!=null || fn.hasDefaults() ||
                fn.syntax.parameters.size()>6 || !fn.syntax.typeParameters.isEmpty() ||
                !scalar(fn.returnType) || call.invocation==null || call.invocation.hasOmissions() ||
                fn.syntax.parameters.size()!=call.invocation.supplied().size())return null;
        Set<Symbol> params=java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for(Ast.Parameter p:fn.syntax.parameters) {
            if(p.symbol==null || !scalar(p.symbol.type) || p.defaultValue!=null)return null;
            params.add(p.symbol);
        }
        Ast.Expr body=returnExpression(fn);
        if(body!=null && body.type==fn.returnType && total(body,params))return body;
        Ast.Expr expanded=expand(fn.syntax,params);
        return expanded!=null && expanded.type==fn.returnType?expanded:null;
    }
    /**
     * Collect pure, statically evaluated calls anywhere in a primitive
     * expression. A failed nested call rejects folding of the whole outer
     * expression. This is deliberately not runtime inlining: it never removes
     * argument effects or rewrites invocation order.
     */
    private static boolean collectNested(Ast.Expr expr,
                                         IdentityHashMap<Ast.Name,LocalFlowIr.Constant> names,
                                         IdentityHashMap<Ast.Expr,TypedExpressionIr.Node> folded,
                                         Set<FunctionSymbol> active,int depth) {
        if(expr instanceof Ast.Call call) {
            for(Ast.Argument arg:call.arguments)
                if(!collectNested(arg.value(),names,folded,active,depth))return false;
            Constant evaluated=evaluate(call,new TypedExpressionIr(names,folded),active,depth);
            if(evaluated==null)return false;
            folded.put(call,new TypedExpressionIr.Node(evaluated.type(),"pure-call",TypedExpressionIr.Effect.PURE,
                    true,evaluated.value(),List.of()));
            return true;
        }
        if(expr instanceof Ast.Unary u)
            return collectNested(u.value,names,folded,active,depth);
        if(expr instanceof Ast.Binary b)
            return collectNested(b.left,names,folded,active,depth)
                    && collectNested(b.right,names,folded,active,depth);
        // Names not bound to constants are left unknown by TypedExpressionIr;
        // member reads, heap operations and user-visible Java calls are never
        // folded by this pass.
        return expr instanceof Ast.Literal || expr instanceof Ast.Name;
    }
    /**
     * Evaluate a closed, acyclic graph of primitive expression-bodied source
     * functions. Binary expressions may contain additional pure source calls;
     * all arguments must be side-effect-free compile-time constants.
     */
    /** Closed-world interpreter for straight-line, total local scalar code.
     * Never executes a user/Java method at compile time; nested source calls
     * go through the same purity, depth and recursion checks as the caller.
     */
    private record Execution(boolean returned, Constant value, boolean valid) {}
    private static Constant scalarValue(Ast.Expr expr,Map<Symbol,LocalFlowIr.Constant> env,
                                        Set<FunctionSymbol> active,int depth) {
        if(expr==null || !scalar(expr.type) || depth>8)return null;
        IdentityHashMap<Ast.Name,LocalFlowIr.Constant> names=new IdentityHashMap<>();
        bind(expr,env,names);
        IdentityHashMap<Ast.Expr,TypedExpressionIr.Node> folded=new IdentityHashMap<>();
        if(!collectNested(expr,names,folded,active,depth))return null;
        TypedExpressionIr.Node node=new TypedExpressionIr(names,folded).node(expr);
        if(!node.constant() || node.effect()!=TypedExpressionIr.Effect.PURE ||
                node.value()==null || node.type()!=expr.type)return null;
        return new Constant(node.type(),node.value());
    }
    private static Execution execute(List<Ast.Stmt> statements,
                                     IdentityHashMap<Symbol,LocalFlowIr.Constant> env,
                                     Set<FunctionSymbol> active,int depth,int[] budget) {
        for(Ast.Stmt statement:statements) {
            if(--budget[0]<0)return new Execution(false,null,false);
            if(statement instanceof Ast.Var variable) {
                if(variable.symbol==null || variable.init==null || !scalar(variable.symbol.type))
                    return new Execution(false,null,false);
                Constant value=scalarValue(variable.init,env,active,depth);
                if(value==null || value.type()!=variable.symbol.type)return new Execution(false,null,false);
                env.put(variable.symbol,new LocalFlowIr.Constant(value.type(),value.value()));
            } else if(statement instanceof Ast.Assign assign) {
                if(assign.symbol==null || assign.field!=null || !assign.operator.equals("=") ||
                        !scalar(assign.symbol.type))return new Execution(false,null,false);
                Constant value=scalarValue(assign.value,env,active,depth);
                if(value==null || value.type()!=assign.symbol.type)return new Execution(false,null,false);
                env.put(assign.symbol,new LocalFlowIr.Constant(value.type(),value.value()));
            } else if(statement instanceof Ast.Return returned) {
                Constant value=scalarValue(returned.value(),env,active,depth);
                return new Execution(true,value,value!=null);
            } else if(statement instanceof Ast.If conditional) {
                Constant test=scalarValue(conditional.condition(),env,active,depth);
                if(test==null || test.type()!=Type.BOOL || !(test.value() instanceof Boolean known))
                    return new Execution(false,null,false);
                Ast.Block chosen=known?conditional.thenBlock():conditional.elseBlock();
                if(chosen!=null) {
                    Execution branch=execute(chosen.statements(),env,active,depth,budget);
                    if(!branch.valid() || branch.returned())return branch;
                }
            } else if(statement instanceof Ast.Block nested) {
                Execution branch=execute(nested.statements(),env,active,depth,budget);
                if(!branch.valid() || branch.returned())return branch;
            } else return new Execution(false,null,false);
        }
        return new Execution(false,null,true);
    }
    public static Constant evaluate(Ast.Call call,TypedExpressionIr caller) {
        return evaluate(call,caller,java.util.Collections.newSetFromMap(new IdentityHashMap<>()),0);
    }
    private static Constant evaluate(Ast.Call call,TypedExpressionIr caller,
                                     Set<FunctionSymbol> active,int depth) {
        FunctionSymbol fn=call.target;
        if(fn==null || depth>=8 || !active.add(fn))return null;
        try {
            if(fn.ownerClass!=null || call.callee!=null || fn.hasDefaults()
                    || !fn.syntax.typeParameters.isEmpty() || !scalar(fn.returnType)
                    || fn.syntax.parameters.size()!=call.arguments.size() || call.invocation==null
                    || call.invocation.hasOmissions())return null;
            Ast.Expr body=returnExpression(fn);
            if(body==null && fn.syntax.body==null)return null;
            if(body!=null && (body.type!=fn.returnType || !scalar(body.type)))return null;
            IdentityHashMap<Symbol,LocalFlowIr.Constant> bindings=new IdentityHashMap<>();
            for(int index=0;index<fn.syntax.parameters.size();index++) {
                Ast.Parameter parameter=fn.syntax.parameters.get(index);
                if(parameter.symbol==null || !scalar(parameter.symbol.type) || parameter.defaultValue!=null)return null;
                int actual=call.invocation.argumentForParameter(index);
                if(actual<0 || actual>=call.invocation.supplied().size())return null;
                Ast.Expr argument=call.invocation.supplied().get(actual).expression();
                TypedExpressionIr.Node evaluated=caller.node(argument);
                if(!evaluated.constant() || evaluated.effect()!=TypedExpressionIr.Effect.PURE ||
                        evaluated.value()==null || argument.type!=fn.parameters.get(index))return null;
                bindings.put(parameter.symbol,new LocalFlowIr.Constant(argument.type,evaluated.value()));
            }
            if(body==null) {
                Execution executed=execute(fn.syntax.body.statements(),bindings,active,depth+1,new int[]{128});
                return executed.valid() && executed.returned() && executed.value()!=null &&
                    executed.value().type()==fn.returnType ? executed.value():null;
            }
            Constant result=scalarValue(body,bindings,active,depth+1);
            return result!=null && result.type()==fn.returnType?result:null;
        } finally {
            active.remove(fn);
        }
    }
}
